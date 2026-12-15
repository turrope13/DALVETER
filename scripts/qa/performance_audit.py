#!/usr/bin/env python3
"""Offline Android source performance/reliability triage, not a runtime benchmark."""
import argparse
import collections
import hashlib
import json
import re
import struct
import sys
import zipfile
from pathlib import Path, PurePosixPath
from dalveter_qa import scan_zip, sha256, issue
from android_audit import strip_comments, MAX_TEXT, MAX_READ

MIB=1024**2
DEFAULT_BUDGETS={'asset_bytes':32*MIB,'resource_bytes':32*MIB,'single_asset_bytes':8*MIB,'single_resource_bytes':4*MIB,'image_pixels':12_000_000,'source_lines':1500}
RULES={
 'BLOCKING_SLEEP':(r'\bThread\s*\.\s*sleep\s*\(', 'Review thread context; sleeping can block UI or workers.'),
 'RUN_BLOCKING':(r'\brunBlocking\s*(?:\(|\{)', 'Verify coroutine bridge is not invoked on the main thread.'),
 'ALLOW_MAIN_THREAD_DB':(r'\ballowMainThreadQueries\s*\(', 'Room main-thread queries explicitly enabled; review.'),
 'STRICTMODE_PERMIT':(r'\b(?:permitAll|permitDiskReads|permitDiskWrites|permitNetwork)\s*\(', 'StrictMode relaxation; review release code.'),
 'BLOCKING_WAIT':(r'\b(?:awaitTermination|CountDownLatch|Thread\s*\.\s*join|Tasks\s*\.\s*await)\b', 'Potential blocking wait; verify timeout and dispatcher.'),
 'SYNC_HTTP':(r'\b(?:newCall\s*\([^;\n]*\)\s*\.\s*execute|executeBlocking)\s*\(', 'Possible synchronous network call; inspect dispatcher.'),
 'UNBOUNDED_LOOP':(r'\bwhile\s*\(\s*true\s*\)|\bfor\s*\(\s*;\s*;\s*\)', 'Review cancellation, suspension, exit and CPU use.'),
 'GLOBAL_SCOPE':(r'\bGlobalScope\s*\.', 'Unstructured coroutine lifetime; review cancellation.'),
 'HANDLER_REPEAT':(r'\bpostDelayed\s*\(', 'Review callback lifetime and cancellation.'),
 'WAKE_LOCK':(r'\b(?:newWakeLock|WakeLock)\b', 'Review timeout, ownership and balanced release.'),
 'SCREEN_ON':(r'\b(?:FLAG_KEEP_SCREEN_ON|keepScreenOn\s*=\s*true)\b', 'Review energy impact and lifecycle.'),
 'HIGH_ACCURACY':(r'\b(?:PRIORITY_HIGH_ACCURACY|GPS_PROVIDER)\b', 'Review tracking accuracy, sampling and stop conditions.'),
 'LOCATION_UPDATES':(r'\b(?:requestLocationUpdates|requestSingleUpdate)\s*\(', 'Review lifecycle, permissions, batching and removal.'),
 'SENSOR_LISTENER':(r'\bregisterListener\s*\(', 'Review listener ownership and unregister.'),
 'RECEIVER_REGISTER':(r'\bregisterReceiver\s*\(', 'Review receiver lifetime and unregister.'),
 'OBSERVE_FOREVER':(r'\bobserveForever\s*\(', 'Review matching removal and owner lifetime.'),
 'STATIC_CONTEXT':(r'\bstatic\s+(?:final\s+)?(?:Activity|Context|View)\b', 'Static Android object may retain UI context; inspect.'),
 'FULL_BITMAP':(r'\bBitmapFactory\s*\.\s*decode(?:File|Stream|ByteArray|Resource)\s*\(', 'Check decode bounds, sampling and cache.'),
 'FULL_FILE_READ':(r'\.\s*(?:readBytes|readText|readAllBytes)\s*\(', 'Check input size bounds and worker dispatcher.'),
 'UNBOUNDED_CACHE':(r'\b(?:HashMap|mutableMapOf|ConcurrentHashMap)\b', 'Review boundedness if used as a long-lived cache.'),
 'ALARM_EXACT':(r'\b(?:setExactAndAllowWhileIdle|setAndAllowWhileIdle|setRepeating)\s*\(', 'Review wakeups, batching and necessity.'),
 'FOREGROUND_SERVICE':(r'\b(?:startForegroundService|startForeground)\s*\(', 'Review task lifetime and stop behavior.'),
 'SQL_SELECT_ALL':(r'\bSELECT\s+\*\s+FROM\b', 'Review paging, projection and result size.'),
 'FORCE_UNWRAP':(r'!!\s*(?:[.\[;,)]|$)', 'Kotlin non-null assertion; review failure handling.'),
 'EMPTY_CATCH':(r'\bcatch\s*\([^)]*\)\s*\{\s*\}', 'Empty catch may hide failures; review recovery.'),
}
RULES={k:(re.compile(p,re.I if k=='SQL_SELECT_ALL' else 0),d) for k,(p,d) in RULES.items()}
SIGNALS={
 'local_storage':r'\b(?:RoomDatabase|Room\.databaseBuilder|SQLiteOpenHelper|DataStore|getSharedPreferences)\b',
 'network':r'\b(?:OkHttpClient|Retrofit|HttpURLConnection|HttpClient)\b',
 'network_state':r'\b(?:ConnectivityManager|NetworkCapabilities|registerNetworkCallback)\b',
 'background_work':r'\b(?:WorkManager|CoroutineWorker|WorkerParameters)\b',
 'retry_policy':r'\b(?:setBackoffCriteria|Result\.retry|retryWhen)\b',
 'lifecycle':r'\b(?:repeatOnLifecycle|viewModelScope|lifecycleScope)\b',
 'cancellation':r'\b(?:ensureActive|isActive|cancelAndJoin|CancellationException)\b',
 'paging':r'\b(?:PagingSource|Pager|LazyColumn|LazyRow)\b',
 'offline_marker':r'\b(?:offline|Offline|OFFLINE)\b',
 'location_cleanup':r'\b(?:removeLocationUpdates|unregisterListener)\s*\(',
 'baseline_profile':r'\b(?:BaselineProfile|baselineProfile)\b',
}
SIGNALS={k:re.compile(v) for k,v in SIGNALS.items()}

def audit(path,strip_root=False,budgets=None):
    path=Path(path); limits=dict(DEFAULT_BUDGETS); findings=[]; skipped=[]; coverage=collections.Counter(); sizes=collections.Counter(); signals=collections.Counter(); largest=[]; duplicates=collections.defaultdict(list); total=0; meta={}
    def add(level,code,name,detail,line=None):
        f=issue(level,code,name,detail)
        if line is not None: f['line']=line
        findings.append(f)
    def finish():
        c=collections.Counter(f['level'] for f in findings)
        return {'schema':1,'result':'BLOCKED' if c['error'] else 'REVIEW' if c['warning'] or skipped else 'STATIC_CHECKS_PASS','archive':path.name,'sha256':meta.get('sha256'),'counts':{k:c[k] for k in ('error','warning','info')},'budgets':limits,'coverage':dict(coverage),'size_bytes':dict(sizes),'signals':{k:signals[k] for k in SIGNALS},'largest_files':sorted(largest,key=lambda x:(-x['bytes'],x['path']))[:20],'skipped':skipped,'findings':findings,'not_verified':['startup, frame latency and ANR on device','heap, allocation, CPU, battery and network measurements','actual offline behavior and data recovery','merged release resources and APK/AAB size','dispatcher, call graph and lifecycle correctness','physical GPS and Bluetooth behavior']}
    if budgets is not None:
        if not isinstance(budgets,dict) or any(k not in limits or type(v) is not int or v<=0 for k,v in budgets.items()):
            add('error','INVALID_BUDGET',path.name,'Budget overrides must be known positive integer limits.'); return finish()
        limits.update(budgets)
    try:
        meta,pre,entries=scan_zip(path); findings.extend(pre)
        if any(f['level']=='error' for f in pre): return finish()
        if not entries: add('error','EMPTY_PROJECT',path.name,'No files in archive'); return finish()
        root=''
        if strip_root:
            roots={n.split('/')[0] for n in entries}
            if len(roots)!=1 or any('/' not in n for n in entries):
                add('error','ROOT_AMBIGUOUS',path.name,'Expected exactly one enclosing directory'); return finish()
            root=next(iter(roots))+'/'
        with zipfile.ZipFile(path) as z:
            for raw in sorted(entries):
                name=raw[len(root):]; p=PurePosixPath(name); parts=p.parts; ext=p.suffix.lower(); i=z.getinfo(raw)
                if any(x in ('.git','.gradle','build','node_modules') for x in parts[:-1]): coverage['excluded_generated']+=1; continue
                if any(x in ('test','androidTest','testFixtures') for x in parts[:-1]): coverage['excluded_test']+=1; continue
                coverage['files']+=1; sizes['all_inspected_files']+=i.file_size
                largest.append({'path':name,'bytes':i.file_size})
                if p.name=='AndroidManifest.xml': coverage['manifests']+=1
                if p.name in ('baseline-prof.txt','startup-prof.txt'): coverage['profile_files']+=1
                category=None
                if 'src' in parts and 'assets' in parts[:-1]: category='asset'
                elif 'src' in parts and 'res' in parts[:-1]: category='resource'
                if category:
                    coverage[category+'_files']+=1; sizes[category+'_bytes']+=i.file_size
                    if i.file_size>limits['single_'+category+'_bytes']: add('warning','LARGE_'+category.upper(),name,'File exceeds configured source-size review threshold.')
                    if i.file_size>=4096: duplicates[entries[raw]].append((name,i.file_size))
                    if ext=='.png':
                        with z.open(i) as f: header=f.read(24)
                        if len(header)!=24 or header[:16]!=b'\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR': add('warning','PNG_HEADER_REVIEW',name,'PNG header not recognized; dimensions not checked.')
                        else:
                            w,h=struct.unpack('>II',header[16:24]); coverage['png_dimensions_checked']+=1
                            if not w or not h or w>2**31-1 or h>2**31-1: add('warning','PNG_HEADER_REVIEW',name,'Invalid PNG dimension.')
                            elif w*h>limits['image_pixels']: add('warning','LARGE_PNG_DIMENSIONS',name,f'{w}x{h}; potential decoded bitmap memory pressure.')
                if ext not in ('.kt','.java','.kts','.gradle'): continue
                if i.file_size>MAX_TEXT or total+i.file_size>MAX_READ: skipped.append(name); add('warning','SOURCE_LIMIT',name,'Text inspection size limit reached.'); continue
                data=z.read(i); total+=len(data)
                if hashlib.sha256(data).hexdigest()!=entries[raw]: add('error','INPUT_CHANGED',name,'Content changed during audit.'); return finish()
                try: txt=strip_comments(data.decode('utf-8-sig'))
                except UnicodeError: skipped.append(name); add('warning','TEXT_ENCODING',name,'Text not UTF-8.'); continue
                coverage['source_files']+=1; lines=txt.splitlines(); coverage['source_lines']+=len(lines)
                if len(lines)>limits['source_lines']: add('info','LARGE_SOURCE_FILE',name,'Source length above review threshold; not a runtime metric.')
                for n,line in enumerate(lines,1):
                    if len(line)>65536: skipped.append(f'{name}:{n}'); add('warning','LINE_LIMIT',name,'Long line skipped.',n); continue
                    for code,(pattern,detail) in RULES.items():
                        if pattern.search(line): add('info' if code in ('UNBOUNDED_CACHE','SQL_SELECT_ALL') else 'warning',code,name,detail,n)
                    for key,pattern in SIGNALS.items():
                        if pattern.search(line): signals[key]+=1
        for cat in ('asset','resource'):
            if sizes[cat+'_bytes']>limits[cat+'_bytes']: add('warning','TOTAL_'+cat.upper()+'_BUDGET',path.name,'Aggregate source size exceeds configured review threshold.')
        for group in duplicates.values():
            if len(group)>1:
                sizes['duplicate_candidate_bytes']+=(len(group)-1)*group[0][1]
                add('info','IDENTICAL_RESOURCE_CONTENT',group[0][0],f'{len(group)} files with identical bytes; qualifiers may require duplicates.')
        if signals['network'] and not signals['network_state']: add('info','OFFLINE_STATE_REVIEW',path.name,'Network API markers without connectivity-state markers; test offline scenarios.')
        if signals['network'] and not signals['local_storage']: add('info','OFFLINE_STORAGE_REVIEW',path.name,'Network API markers without recognized local persistence markers; verify offline requirements.')
        if not coverage['source_files']: add('warning','NO_SOURCE_INSPECTED',path.name,'No supported production source files inspected.')
        if not coverage['manifests']: add('warning','MANIFEST_NOT_FOUND',path.name,'No Android manifest found.')
        if sha256(path)!=meta['sha256']: add('error','INPUT_CHANGED',path.name,'Archive changed during inspection.')
    except (OSError,ValueError,RuntimeError,zipfile.BadZipFile,NotImplementedError,EOFError) as e: add('error','AUDIT_FAILURE',path.name,'Unable to complete scan: '+type(e).__name__)
    return finish()

def main():
    ap=argparse.ArgumentParser(description=__doc__); ap.add_argument('archive',type=Path); ap.add_argument('--strip-root',action='store_true'); ap.add_argument('--strict',action='store_true'); ap.add_argument('--json',type=Path); ap.add_argument('--budgets',type=Path,help='JSON overrides of positive integer source review thresholds'); a=ap.parse_args()
    try:
        if a.budgets and a.budgets.stat().st_size>65536: raise ValueError('Budget file exceeds limit')
        b=json.loads(a.budgets.read_text(encoding='utf-8')) if a.budgets else None
        if a.budgets and not isinstance(b,dict): raise ValueError('Budget file must contain an object')
        r=audit(a.archive,a.strip_root,b); out=json.dumps(r,ensure_ascii=True,indent=2)
        if a.json:
            with a.json.open('x',encoding='utf-8') as f: f.write(out+'\n')
        print(out); return 2 if r['result']=='BLOCKED' else 1 if a.strict and r['result']=='REVIEW' else 0
    except (OSError,ValueError) as e: print(str(e),file=sys.stderr); return 2
if __name__=='__main__': sys.exit(main())
