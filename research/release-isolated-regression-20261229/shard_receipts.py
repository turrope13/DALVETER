#!/usr/bin/env python3
import argparse, hashlib, json, os, re, sys, xml.etree.ElementTree as ET
from pathlib import Path
from collections import Counter
SOURCE='1e4feac08bb63e5515a0d6d63623c1870d2cc754'
TREE='9c4f18faf2c430eb97b44e5178ec59f734e3429e'
BASE='6f7aa26ba8195a5a370ff00effe966f2d249b38f6fd172c6ee5ec70fb200312a'
DELTA='cee25e3aa856c30959e8b8e04a480a397b0f24d44eb0d43329dd757753174623'
FINAL_DELTA='4329ec469b548d18ce1778871aadd0bc84ebfcd0b6aec658cfd01586dea9dd6d'
SINGLES=[('ru.dikora.app.data.weather.WeatherUncertainWriteTest','failedCommitCannotAuthorizePhotoDeletionOrAnotherWriter'),('ru.dikora.app.data.backup.BackupArchiveTest','remainingRestoreReceiptMatrixDoesNotCountUnconfirmedCommits'),('ru.dikora.app.ui.WeatherHeadlessScreenMatrixTest','freshDark200'),('ru.dikora.app.ui.screens.WeatherSwissOfflineSixHourExpiryUiTest','mountedDefaultOfflineSixHourCacheExpiresWithoutInventingLiveWeather')]
NEWEST={('ru.dikora.app.ui.MoreDirectAssistantRootUiTest',m) for m in ('assistantDirectNormal','assistantDirectLarge')}
INTEGRATION={('ru.dikora.app.data.weather.MetCityConsentCommitBoundaryTest',m) for m in ('noRevocationCommitsValidSyntheticMet','revokeBeforeTransformCannotPersist','revokeAfterTransformCannotPersist')} | {('ru.dikora.app.data.ai.PcServerReleaseAdmissionTest',m) for m in ('independentlyPinnedOwnerAndExactReleasePackageRequired','versionValidityAndRollbackRejected','signedUnsafeRouteAndWrongSignatureStillRejected','noWiringOrOwnerPinIsImplicit','canonicalPathDnsKeyAndProofBoundaries','ttlExactBoundaryAndOverflowSafe')} | {('ru.dikora.app.data.community.CommunityPublicationAdmissionTest',m) for m in ('preparedTextOnlyEmitsExactExplicitPayload','privateStaleRevokedAndChangedTextCannotSubmit','photosSensitiveTextAndOversizeFailClosed','onlyExactSignedApprovedReceiptCanClaimPublic','wrongKeyPrincipalDigestRequestStateAndExpiryNeverPublic','revokedOrEditedAfterDispatchCannotCommitReceipt')} | {('ru.dikora.app.ui.BackupPortableUserJourneyUiTest','journalArchiveSubsetUsesExplicitIndependentRoomDatabases')}
SKIP=('ru.dikora.app.data.ai.RealQwenInferenceTest','testRealQwenInferenceExecutionOrBlocked')
HEX=re.compile(r'[a-f0-9]{64}')
CLASS=re.compile(r'[A-Za-z0-9_.$]{1,200}')
METHOD=re.compile(r'[A-Za-z0-9_.$\[\](), :+\-]{1,200}')
def dig(v): return hashlib.sha256(json.dumps(sorted(v),separators=(',',':'),ensure_ascii=False).encode()).hexdigest()
def bucket(c): return int(hashlib.sha256(c.split('$',1)[0].replace('.','/').encode()).hexdigest()[:8],16)%6
def read_json(p,limit=2_000_000):
    p=Path(p); assert p.is_file() and not p.is_symlink() and 0<p.stat().st_size<=limit
    def no_dup(pairs):
        d={}
        for k,v in pairs:
            assert k not in d;d[k]=v
        return d
    return json.loads(p.read_bytes(),object_pairs_hook=no_dup)
def xml(p,limit=16_000_000):
    assert p.is_file() and not p.is_symlink() and 0<p.stat().st_size<=limit
    b=p.read_bytes();assert b'<!DOCTYPE' not in b.upper() and b'<!ENTITY' not in b.upper()
    return ET.fromstring(b)
def rows(d,index=None):
    files=sorted(Path(d).glob('TEST-*.xml'));assert files
    out=[];suites=set()
    for p in files:
        r=xml(p);c=r.get('name','');assert r.tag=='testsuite' and CLASS.fullmatch(c) and c not in suites;suites.add(c)
        seen=[];counts=Counter()
        for t in r.iter('testcase'):
            cl,n=t.get('classname',''),t.get('name','');assert cl==c and CLASS.fullmatch(cl) and METHOD.fullmatch(n)
            tags=[k for k in ('failure','error','skipped') if t.find(k) is not None];assert len(tags)<=1
            state=tags[0] if tags else 'pass';seen.append([cl,n,state]);counts[state]+=1
        assert int(r.get('tests','-1'))==len(seen)
        assert all(int(r.get(k+'s' if k!='skipped' else k,'-1'))==counts[k] for k in ('failure','error','skipped'))
        if not seen:
            assert index==4 and c==SINGLES[3][0] and bucket(c)==4
            assert p.name=='TEST-'+c+'.xml' and all(v==0 for v in counts.values())
            assert all(r.get(k)=='0' for k in ('tests','failures','errors','skipped'))
            print('SHARD_EXPECTED_EMPTY_ISOLATED_SUITE index=4 class='+c+' isolatedMethodRequired=1')
        out.extend(seen)
    assert len(out)==len({tuple(x[:2]) for x in out})
    return sorted(out)
def failure_details(dirs):
    details=[];total=0
    frame=re.compile(r'(?m)^\s*at ((?:ru\.dikora\.app|androidx\.compose|androidx\.test|org\.robolectric)\.[A-Za-z0-9_.$<>]{1,200})\(([A-Za-z0-9_.$]{1,160}\.(?:kt|java)):([0-9]{1,6})\)\s*$')
    for d in dirs:
        for p in sorted(Path(d).glob('TEST-*.xml')):
            r=xml(p)
            for t in r.iter('testcase'):
                c,n=t.get('classname',''),t.get('name','')
                assert CLASS.fullmatch(c) and METHOD.fullmatch(n)
                for state in ('failure','error'):
                    e=t.find(state)
                    if e is None:continue
                    total+=1
                    if len(details)>=64:continue
                    typ=e.get('type','');typ=typ if re.fullmatch(r'[A-Za-z0-9_.$]{1,160}',typ) else 'other'
                    fs=frame.findall(e.text or '')
                    selected=list(dict.fromkeys(fs[:4]+[f for f in fs if f[0].startswith('ru.dikora.app.')][:4]))
                    dct=dict(cls=c,method=n,state=state,type=typ,frames=selected)
                    details.append(dct);print('FINAL_SHARD_FAILURE',json.dumps(dct,separators=(',',':'),ensure_ascii=True))
    return dict(total=total,capped=int(total>64),details=details)
def metadata(mode):
    run=os.environ['GITHUB_RUN_ID'];assert re.fullmatch(r'[0-9]{1,20}',run) and os.environ['GITHUB_RUN_ATTEMPT']=='1'
    return dict(schema=1,source=SOURCE,tree=TREE,run=run,attempt=1,mode=mode)
def save(path,v):
    Path(path).write_text(json.dumps(v,sort_keys=True,separators=(',',':'))+'\n')
def lint(path):
    r=xml(Path(path),32_000_000);assert r.tag=='issues'
    c=Counter()
    for i in r.findall('issue'):
        severity=i.get('severity','').lower();assert severity in ('fatal','error','warning','information','ignore')
        c[severity]+=1
    return dict(c)
def isolated_class_witness(path, r):
    p=Path(path);assert p.is_file() and not p.is_symlink() and 0<p.stat().st_size<=2_000_000
    rows={tuple(x[:2]):x[2] for x in r};assert len(rows)==523
    assert dig(rows)=='41556042b042d6c7fe6a4241a1eb095a5cba426cb280ab07980a6b79c9c8a95b'
    seen={};workers={};classes={}
    for line in p.read_text(encoding='utf-8').splitlines():
        c,n,w,result=json.loads(line);key=(c,n)
        assert key in rows and key not in seen and re.fullmatch(r'Gradle Test Executor [0-9]{1,6}',w)
        state={'SUCCESS':'pass','FAILURE':'failure','SKIPPED':'skipped'}[result]
        assert state==rows[key] or state=='failure' and rows[key]=='error'
        seen[key]=state;workers.setdefault(w,set()).add(c);classes.setdefault(c,set()).add(w)
    assert seen.keys()==rows.keys() and len(workers)==len(classes)==100
    assert all(len(s)==1 for s in workers.values()) and all(len(s)==1 for s in classes.values())
    print('SHARD5_CLASS_ISOLATION_WITNESS exact=523 classes=100 workers=100 oneClassEach=1 noCausalClaim=1')
    return dict(exact=523,classes=100,workers=100,oneClassEach=1,sha256=hashlib.sha256(p.read_bytes()).hexdigest())

def make_main(a):
    inv=read_json(a.inventory);assert set(inv)=={'schema','index','shards','classes','classDigest','selectedClasses','selectedDigest'}
    assert inv['schema']==1 and inv['index']==a.index and inv['shards']==6 and 0<inv['selectedClasses']<=inv['classes']<=100000
    assert HEX.fullmatch(inv['classDigest']) and HEX.fullmatch(inv['selectedDigest'])
    r=rows(a.xml,a.index);assert all(bucket(x[0])==a.index and tuple(x[:2]) not in SINGLES for x in r)
    v=metadata('main');v.update(index=a.index,inventory=inv,rc=a.rc,rows=r,failures=failure_details([a.xml]))
    if a.index==5:v['isolation']=isolated_class_witness(a.inventory+'.workers.jsonl',r)
    else:assert not Path(a.inventory+'.workers.jsonl').exists()
    save(a.output,v)
    print('SHARD_RECEIPT index=%d tests=%d failures=%d rc=%d'%(a.index,len(r),sum(x[2] in ('failure','error') for x in r),a.rc))
    assert a.rc==0 and all(x[2] in ('pass','skipped') for x in r)
def make_isolated(a):
    assert len(a.xml)==len(a.rc)==4
    out=[]
    for d,key,rc in zip(a.xml,SINGLES,a.rc):
        r=rows(d);assert len(r)==1 and tuple(r[0][:2])==key;out+=r
    l=lint(a.lint);v=metadata('isolated');v.update(rc=a.rc,rows=out,lint=l,lintRc=a.lint_rc,failures=failure_details(a.xml));save(a.output,v)
    print('ISOLATED_RECEIPT exact=4 lint_errors=%d'%(l.get('error',0)+l.get('fatal',0)))
    assert a.rc==[0]*4 and a.lint_rc==0 and all(x[2]=='pass' for x in out) and not l.get('error') and not l.get('fatal')
def aggregate(a):
    delta={tuple(x) for x in read_json(a.delta)};assert len(delta)==251 and len({x[0] for x in delta})==50 and dig(delta)==DELTA
    new={tuple(x) for x in read_json(a.final_delta)};assert len(new)==52 and len({x[0] for x in new})==15 and dig(new)==FINAL_DELTA and not delta&new
    paths=list(Path(a.manifests).rglob('receipt.json'));assert len(paths)==7
    ms=[read_json(p) for p in paths];common=metadata('main');common.pop('mode')
    assert all(all(m.get(k)==v for k,v in common.items()) for m in ms)
    mains=[m for m in ms if m['mode']=='main'];iso=[m for m in ms if m['mode']=='isolated'];assert len(mains)==6 and len(iso)==1
    assert {m['index'] for m in mains}==set(range(6))
    for m in mains:
        if m['index']==5:
            w=m['isolation'];assert set(w)=={'exact','classes','workers','oneClassEach','sha256'}
            assert (w['exact'],w['classes'],w['workers'],w['oneClassEach'])==(523,100,100,1) and HEX.fullmatch(w['sha256'])
            assert dig([x[:2] for x in m['rows']])=='41556042b042d6c7fe6a4241a1eb095a5cba426cb280ab07980a6b79c9c8a95b'
            paths=list(Path(a.manifests).rglob('compiled-inventory.json.workers.jsonl'))
            assert len(paths)==1 and isolated_class_witness(paths[0],m['rows'])==w
        else:assert 'isolation' not in m
    assert len({(m['inventory']['classes'],m['inventory']['classDigest']) for m in mains})==1
    assert sum(m['inventory']['selectedClasses'] for m in mains)==mains[0]['inventory']['classes']
    assert len({m['inventory']['selectedDigest'] for m in mains})==6
    main=[]
    for m in mains:
        assert m['rc'] in (0,1) and all(bucket(x[0])==m['index'] for x in m['rows']);main+=m['rows']
    i=iso[0];assert len(i['rc'])==4 and all(rc in (0,1) for rc in i['rc']) and i['lintRc'] in (0,1)
    assert [tuple(x[:2]) for x in i['rows']]==SINGLES
    keys=[tuple(x[:2]) for x in main];assert len(keys)==len(set(keys))==3282 and len({k[0] for k in keys})==627 and not set(keys).intersection(SINGLES)
    full=main+i['rows'];ks=[tuple(x[:2]) for x in full];seen=set(ks);assert len(ks)==len(seen)==3286 and len({k[0] for k in seen})==629
    assert dig(seen)=='0df92e5f41a3f48c5c1796e653a290353ca28a3d9bff60cdfc64131dc74072fe'
    assert len(NEWEST)==2 and len({k[0] for k in NEWEST})==1 and NEWEST<=seen
    assert not NEWEST&(new|delta|set(SINGLES)) and all(k[0]!=SKIP[0] for k in NEWEST)
    baseline=seen-INTEGRATION
    assert len(INTEGRATION)==16 and INTEGRATION<=seen and not INTEGRATION&(delta|new|NEWEST|set(SINGLES))
    assert Counter(bucket(k[0]) for k in INTEGRATION)=={0:12,3:1,5:3}
    assert len(baseline)==3270 and dig(baseline)=='b108aa6ecb8775fbebd4f4c459374a73aa42a7345c020f543ca78dcf81676baf'
    old=baseline-NEWEST;assert len(old)==3268 and len({k[0] for k in old})==625
    assert new<=old and delta<=old and len(old-new)==3216 and len({k[0] for k in old-new})==610
    assert not {k[0] for k in NEWEST}&{k[0] for k in old}
    prior=old-new-delta;assert len(prior)==2965 and len({k[0] for k in prior})==560 and dig(prior)==BASE
    counts=Counter(x[2] for x in full);assert set(counts)<=set(('pass','failure','error','skipped')) and sum(counts.values())==3286
    for m in ms:
        bad=[x for x in m['rows'] if x[2] in ('failure','error')];detail=m['failures']
        assert detail['total']==len(bad) and detail['capped']==int(len(bad)>64)
        detailed=[(d['cls'],d['method'],d['state']) for d in detail['details']]
        assert len(detailed)==len(set(detailed))==min(64,len(bad)) and set(detailed)<={tuple(x) for x in bad}
    lint=i['lint'];assert set(lint)<=set(('fatal','error','warning','information','ignore')) and all(type(v)==int and v>=0 for v in lint.values())
    print('FINAL_SHARDED_OBSERVED exact=3286 classes=629 pass='+str(counts['pass'])+' fail='+str(counts['failure'])+' errors='+str(counts['error'])+' skip='+str(counts['skipped'])+' main=3282 isolated=4 shards=6 digest='+dig(seen)+' prior='+BASE+' delta='+DELTA+' finalDelta='+FINAL_DELTA+' lintErrors='+str(lint.get('error',0)+lint.get('fatal',0))+' lintWarnings='+str(lint.get('warning',0))+' lintInformation='+str(lint.get('information',0))+' no_causal_claim=1 no_visual_acceptance=1')
    bad=[x for x in full if x[2] in ('failure','error','skipped')]
    for x in sorted(bad)[:128]:print('FINAL_SHARDED_NONPASS',json.dumps(x,ensure_ascii=True,separators=(',',':')))
    if len(bad)>128:print('FINAL_SHARDED_NONPASS_LIST_CAPPED fullIdentitiesInReceipts=1 total='+str(len(bad)))
    strict=all(m['rc']==0 for m in mains) and i['rc']==[0]*4 and i['lintRc']==0 and not lint.get('error') and not lint.get('fatal')
    strict=strict and counts=={'pass':3285,'skipped':1} and [tuple(x[:2]) for x in full if x[2]=='skipped']==[SKIP] and all(x[2]=='pass' for x in full if tuple(x[:2])!=SKIP)
    if strict:print('FINAL_SHARDED_TECHNICAL_ACCEPTED exact=3286 pass=3285 known_skip=1 lint_errors=0 shard5_class_isolation_witness=1 no_causal_claim=1 no_visual_acceptance=1')
    else:print('FINAL_SHARDED_TECHNICAL_HELD failures_or_nonzero_or_skip_or_lint=1')
    assert strict
def main():
    p=argparse.ArgumentParser();sub=p.add_subparsers(dest='mode',required=True)
    m=sub.add_parser('main');m.add_argument('--index',type=int,required=True);m.add_argument('--inventory',required=True);m.add_argument('--xml',required=True);m.add_argument('--rc',type=int,required=True);m.add_argument('--output',required=True)
    i=sub.add_parser('isolated');i.add_argument('--xml',nargs=4,required=True);i.add_argument('--rc',nargs=4,type=int,required=True);i.add_argument('--lint',required=True);i.add_argument('--lint-rc',type=int,required=True);i.add_argument('--output',required=True)
    a=sub.add_parser('aggregate');a.add_argument('--manifests',required=True);a.add_argument('--delta',required=True);a.add_argument('--final-delta',required=True)
    a=p.parse_args();{'main':make_main,'isolated':make_isolated,'aggregate':aggregate}[a.mode](a)
if __name__=='__main__':
    try: main()
    except (AssertionError,OSError,ET.ParseError,ValueError,TypeError,KeyError):
        print('SHARDED_EVIDENCE_HELD incomplete_or_mismatched=1');sys.exit(1)
