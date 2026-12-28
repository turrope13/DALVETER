#!/usr/bin/env python3
import json,re,hashlib,sys
from collections import Counter
from pathlib import Path
trace,receipt=map(Path,sys.argv[1:]);assert trace.is_file() and not trace.is_symlink() and 0<trace.stat().st_size<=4_000_000
assert receipt.is_file() and not receipt.is_symlink() and 0<receipt.stat().st_size<=2_000_000
r=json.loads(receipt.read_bytes())
assert r['index']==5 and r['source']=='1e4feac08bb63e5515a0d6d63623c1870d2cc754' and r['tree']=='9c4f18faf2c430eb97b44e5178ec59f734e3429e' and len(r['rows'])==523
keys={tuple(x[:2]):x[2] for x in r['rows']}
assert len(keys)==523 and hashlib.sha256(json.dumps(sorted(keys),separators=(',',':'),ensure_ascii=False).encode()).hexdigest()=='41556042b042d6c7fe6a4241a1eb095a5cba426cb280ab07980a6b79c9c8a95b'
inventory=r['inventory'];assert inventory['classDigest']=='32037e0232f27f9568930768ee327d4832e3e5fe12b9a06c7c07ca77dbf0c603' and inventory['selectedDigest']=='be7bf9f074d2afb1d3a02e6afec65b28c65d646f9020db82c59419a63241de84'
starts={};ends={};suites=Counter();groups=Counter();order=[];total=0
for total,line in enumerate(trace.read_text(encoding='utf-8').splitlines(),1):
    e=json.loads(line);assert set(e)=={'schema','seq','event','chain','result'} and e['schema']==1 and e['seq']==total
    chain=e['chain'];assert isinstance(chain,list) and 1<=len(chain)<=12
    for p in chain:
        assert set(p)=={'name','className'} and isinstance(p['name'],str) and 0<len(p['name'])<=400 and (p['className'] is None or isinstance(p['className'],str) and len(p['className'])<=400)
    identity=tuple((p['name'],p['className']) for p in chain)
    worker=next((p['name'] for p in chain if re.fullmatch(r'Gradle Test Executor [0-9]{1,6}',p['name'])),'unknown')
    if e['event']=='suiteStart':assert e['result'] is None;suites[identity]+=1
    elif e['event']=='suiteEnd':assert e['result'] in ('SUCCESS','FAILURE','SKIPPED');suites[identity]-=1;assert suites[identity]==0
    elif e['event']=='testStart':
        c,n=chain[0]['className'],chain[0]['name'];key=(c,n);assert key in keys and key not in starts and e['result'] is None
        starts[key]=(total,worker);order.append((total,worker,c,n));groups[worker]+=1
    elif e['event']=='testEnd':
        c,n=chain[0]['className'],chain[0]['name'];key=(c,n);assert key in starts and key not in ends
        state={'SUCCESS':'pass','FAILURE':'failure','SKIPPED':'skipped'}[e['result']]
        assert state==keys[key] and starts[key][1]==worker;ends[key]=state
    else:raise AssertionError('event')
assert total>0 and not any(suites.values()) and set(starts)==set(ends)==set(keys)
print('SHARD5_TRACE_VERIFIED tests=523 events='+str(total)+' workerGroups='+str(len(groups))+' unknown='+str(groups.get('unknown',0))+' failures='+str(sum(x=='failure' for x in ends.values()))+' exactOrder1 noCausalClaim1')
watch={'AppearanceV3RestorationUiTest','BackupExportInterruptedUiTest','BackupPreviewPickerUiTest','GearComparisonIssuesUiTest','GearKitDraftRetentionUiTest','MetCityConsentCommitBoundaryTest'}
for i,(seq,worker,c,n) in enumerate(order):
    if c.rsplit('.',1)[-1] in watch:
        before=order[i-1][2] if i>0 else None;after=order[i+1][2] if i+1<len(order) else None
        print('SHARD5_TRACE_CONTEXT',json.dumps({'seq':seq,'worker':worker,'class':c,'method':n,'state':ends[(c,n)],'prev':before,'next':after},separators=(',',':')))
