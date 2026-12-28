#!/usr/bin/env python3
import argparse, hashlib, json, os, re, sys, xml.etree.ElementTree as ET
from pathlib import Path
from collections import Counter
SOURCE='f0a09b3541bd97165bc117a2caa0d0ec6d89205f'
TREE='ff14b9474d141f4d2b76cbfc039ab7f90ee6831a'
BASE='6f7aa26ba8195a5a370ff00effe966f2d249b38f6fd172c6ee5ec70fb200312a'
DELTA='cee25e3aa856c30959e8b8e04a480a397b0f24d44eb0d43329dd757753174623'
SINGLES=[('ru.dikora.app.data.weather.WeatherUncertainWriteTest','failedCommitCannotAuthorizePhotoDeletionOrAnotherWriter'),('ru.dikora.app.data.backup.BackupArchiveTest','remainingRestoreReceiptMatrixDoesNotCountUnconfirmedCommits'),('ru.dikora.app.ui.WeatherHeadlessScreenMatrixTest','freshDark200'),('ru.dikora.app.ui.screens.WeatherSwissOfflineSixHourExpiryUiTest','mountedDefaultOfflineSixHourCacheExpiresWithoutInventingLiveWeather')]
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
def rows(d):
    files=sorted(Path(d).glob('TEST-*.xml'));assert files
    out=[];suites=set()
    for p in files:
        r=xml(p);c=r.get('name','');assert r.tag=='testsuite' and CLASS.fullmatch(c) and c not in suites;suites.add(c)
        seen=[];counts=Counter()
        for t in r.iter('testcase'):
            cl,n=t.get('classname',''),t.get('name','');assert cl==c and CLASS.fullmatch(cl) and METHOD.fullmatch(n)
            tags=[k for k in ('failure','error','skipped') if t.find(k) is not None];assert len(tags)<=1
            state=tags[0] if tags else 'pass';seen.append([cl,n,state]);counts[state]+=1
        assert int(r.get('tests','-1'))==len(seen)>0
        assert all(int(r.get(k+'s' if k!='skipped' else k,'-1'))==counts[k] for k in ('failure','error','skipped'))
        out.extend(seen)
    assert len(out)==len({tuple(x[:2]) for x in out})
    return sorted(out)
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
def make_main(a):
    inv=read_json(a.inventory);assert set(inv)=={'schema','index','shards','classes','classDigest','selectedClasses','selectedDigest'}
    assert inv['schema']==1 and inv['index']==a.index and inv['shards']==6 and 0<inv['selectedClasses']<=inv['classes']<=100000
    assert HEX.fullmatch(inv['classDigest']) and HEX.fullmatch(inv['selectedDigest'])
    r=rows(a.xml);assert all(bucket(x[0])==a.index and tuple(x[:2]) not in SINGLES for x in r)
    v=metadata('main');v.update(index=a.index,inventory=inv,rc=a.rc,rows=r);save(a.output,v)
    print('SHARD_RECEIPT index=%d tests=%d failures=%d rc=%d'%(a.index,len(r),sum(x[2] in ('failure','error') for x in r),a.rc))
    assert a.rc==0 and all(x[2] in ('pass','skipped') for x in r)
def make_isolated(a):
    assert len(a.xml)==len(a.rc)==4
    out=[]
    for d,key,rc in zip(a.xml,SINGLES,a.rc):
        r=rows(d);assert len(r)==1 and tuple(r[0][:2])==key;out+=r
    l=lint(a.lint);v=metadata('isolated');v.update(rc=a.rc,rows=out,lint=l,lintRc=a.lint_rc);save(a.output,v)
    print('ISOLATED_RECEIPT exact=4 lint_errors=%d'%(l.get('error',0)+l.get('fatal',0)))
    assert a.rc==[0]*4 and a.lint_rc==0 and all(x[2]=='pass' for x in out) and not l.get('error') and not l.get('fatal')
def aggregate(a):
    delta={tuple(x) for x in read_json(a.delta)};assert len(delta)==251 and len({x[0] for x in delta})==50 and dig(delta)==DELTA
    paths=list(Path(a.manifests).rglob('receipt.json'));assert len(paths)==7
    ms=[read_json(p) for p in paths];common=metadata('main');common.pop('mode')
    assert all(all(m.get(k)==v for k,v in common.items()) for m in ms)
    mains=[m for m in ms if m['mode']=='main'];iso=[m for m in ms if m['mode']=='isolated'];assert len(mains)==6 and len(iso)==1
    assert {m['index'] for m in mains}==set(range(6))
    assert len({(m['inventory']['classes'],m['inventory']['classDigest']) for m in mains})==1
    assert sum(m['inventory']['selectedClasses'] for m in mains)==mains[0]['inventory']['classes']
    assert len({m['inventory']['selectedDigest'] for m in mains})==6
    main=[]
    for m in mains:
        assert m['rc']==0 and all(bucket(x[0])==m['index'] for x in m['rows']);main+=m['rows']
    i=iso[0];assert i['rc']==[0]*4 and i['lintRc']==0 and not i['lint'].get('error') and not i['lint'].get('fatal')
    assert [tuple(x[:2]) for x in i['rows']]==SINGLES and all(x[2]=='pass' for x in i['rows'])
    keys=[tuple(x[:2]) for x in main];assert len(keys)==len(set(keys))==3212 and len({k[0] for k in keys})==608 and not set(keys).intersection(SINGLES)
    full=main+i['rows'];ks=[tuple(x[:2]) for x in full];seen=set(ks);assert len(ks)==len(seen)==3216 and len({k[0] for k in seen})==610
    assert delta<=seen and len(seen-delta)==2965 and len({k[0] for k in seen-delta})==560 and dig(seen-delta)==BASE
    assert all(x[2]=='pass' for x in full if tuple(x[:2])!=SKIP) and [tuple(x[:2]) for x in full if x[2]=='skipped']==[SKIP]
    assert Counter(x[2] for x in full)=={'pass':3215,'skipped':1}
    print('SHARDED_TECHNICAL_ACCEPTED exact=3216 classes=610 pass=3215 known_skip=1 main=3212 isolated=4 shards=6 lint_errors=0 digest='+dig(seen)+' prior='+BASE+' new='+DELTA+' no_causal_claim=1 no_visual_acceptance=1')
def main():
    p=argparse.ArgumentParser();sub=p.add_subparsers(dest='mode',required=True)
    m=sub.add_parser('main');m.add_argument('--index',type=int,required=True);m.add_argument('--inventory',required=True);m.add_argument('--xml',required=True);m.add_argument('--rc',type=int,required=True);m.add_argument('--output',required=True)
    i=sub.add_parser('isolated');i.add_argument('--xml',nargs=4,required=True);i.add_argument('--rc',nargs=4,type=int,required=True);i.add_argument('--lint',required=True);i.add_argument('--lint-rc',type=int,required=True);i.add_argument('--output',required=True)
    a=sub.add_parser('aggregate');a.add_argument('--manifests',required=True);a.add_argument('--delta',required=True)
    a=p.parse_args();{'main':make_main,'isolated':make_isolated,'aggregate':aggregate}[a.mode](a)
if __name__=='__main__':
    try: main()
    except (AssertionError,OSError,ET.ParseError,ValueError,TypeError,KeyError):
        print('SHARDED_EVIDENCE_HELD incomplete_or_mismatched=1');sys.exit(1)
