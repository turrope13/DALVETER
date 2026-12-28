#!/usr/bin/env python3
"""Exact shard4 diagnostic only; no causal or regression acceptance."""
import argparse, json, re, sys, xml.etree.ElementTree as ET
from pathlib import Path
from shard_receipts import rows, xml, read_json, bucket, SINGLES, SKIP
p=argparse.ArgumentParser();p.add_argument('--xml',required=True);p.add_argument('--receipt',required=True);p.add_argument('--rc',type=int,required=True);a=p.parse_args()
try:
    r=rows(a.xml);receipt=read_json(a.receipt)
    assert receipt['index']==4 and receipt['rc']==a.rc and receipt['rows']==r
    assert len(r)==695 and len({tuple(x[:2]) for x in r})==695
    assert all(bucket(x[0])==4 and tuple(x[:2]) not in SINGLES for x in r)
    assert all(tuple(x[:2])==SKIP for x in r if x[2]=='skipped')
    bad=[x for x in r if x[2] in ('failure','error')]
    assert (a.rc==0 and not bad) or (a.rc==1 and bool(bad))
    print('SHARD4_DIAG_COMPLETE exact=695 classes='+str(len({x[0] for x in r}))+' pass='+str(sum(x[2]=='pass' for x in r))+' skipped='+str(sum(x[2]=='skipped' for x in r))+' failures='+str(len(bad))+' rc='+str(a.rc)+' no_full_acceptance=1',flush=True)
    if len(bad)>8:
        print('SHARD4_DIAG_NO_FRAME failure_cap=1',flush=True);raise SystemExit(1)
    emitted=[]
    for f in sorted(Path(a.xml).glob('TEST-*.xml')):
        root=xml(f)
        for t in root.iter('testcase'):
            cl,n=t.get('classname'),t.get('name')
            for k in ('failure','error'):
                x=t.find(k)
                if x is None:continue
                rawtype=x.get('type','');typ=rawtype if re.fullmatch(r'[A-Za-z0-9_.$]{1,160}',rawtype) else 'other'
                # Restrict names in publicly printed diagnostics to static identifier forms.
                method=json.dumps(n,ensure_ascii=True)
                assert re.fullmatch(r'[A-Za-z0-9_.$]{1,200}',cl)
                print(f'SHARD4_DIAG_FAIL class={cl} method={method} type={typ} state={k}',flush=True)
                text=x.text or '';assert len(text)<=16_000_000
                frame=re.compile(r'(?m)^\s*at ((?:ru\.dikora\.app|androidx\.compose|androidx\.test|org\.robolectric)\.[A-Za-z0-9_.$<>]{1,200})\(([A-Za-z0-9_.$]{1,160}\.(?:kt|java)):([0-9]{1,6})\)\s*$')
                matches=frame.findall(text)
                first=matches[:8];app=[m for m in matches if m[0].startswith('ru.dikora.app.')][:8]
                frames=list(dict.fromkeys(first+app))
                for i,(owner,file,line) in enumerate(frames):print(f'SHARD4_DIAG_FRAME index={i} owner={owner} file={file} line={line}',flush=True)
                print('SHARD4_DIAG_FRAMES emitted='+str(len(frames)),flush=True)
                emitted.append([cl,n,k])
    assert sorted(emitted)==sorted(bad)
    if not bad:print('SHARD4_DIAG_FRESH_PASS prior_failure_identity_unknown=1 no_causal_claim=1',flush=True)
    else:print('SHARD4_DIAG_OBSERVED_FAILURE prior_failure_identity_unknown=1 no_causal_claim=1',flush=True)
except (AssertionError,OSError,ValueError,TypeError,KeyError,ET.ParseError):
    print('SHARD4_DIAG_HELD incomplete_or_mismatched=1',flush=True);raise SystemExit(1)
