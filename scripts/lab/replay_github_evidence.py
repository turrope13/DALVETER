#!/usr/bin/env python3
"""Reproduce selector diagnosis from historical FINAL_01 GitHub artifacts (not a device run)."""
import argparse
import json
from pathlib import Path
import zipfile
from evidence_selectors import select, scroll_candidates

CASES=[
 ('DALVETER_FULL_04-retest-api35.zip','ai-question-missing.xml',(1080,1920),{'literal':'Как ловить щуку на спиннинг?'},{'pattern':'Как ловить щуку на спиннинг?'},'VISIBLE','NOT_VISIBLE'),
 ('DALVETER_FULL_07-api35.zip','weather-places-missing.xml',(1080,1920),{'literal':'Места'},{'literal':'Дневник'},'NOT_VISIBLE','VISIBLE'),
 ('DALVETER_FULL_07-api35.zip','safety-plan-persistence-failure.xml',(1080,1920),{'literal':'Название поездки *'},{'pattern':r'Название(?: \*)?'},'VISIBLE','NOT_VISIBLE'),
 ('DALVETER_FULL_11-api30.zip','guest-onboarding-failure.xml',(640,1280),{'literal':'Продолжить как гость'},{'literal':'DALVETER'},'NOT_VISIBLE','VISIBLE'),
]

def replay(directory):
    report=[]
    for file,name,size,new,old,expected,old_expected in CASES:
        with zipfile.ZipFile(directory/file) as z:
            if z.getinfo(name).file_size>4_000_000: raise ValueError('Evidence exceeds size limit')
            x=z.read(name).decode('utf-8')
        a,b=select(x,size=size,**new),select(x,size=size,**old)
        report.append({'archive':file,'file':name,'new_selector':new,'new':a,'comparison_selector':old,'comparison':b,'scroll':scroll_candidates(x,size),'diagnosis_reproduced':a['status']==expected and b['status']==old_expected})
    return report

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('directory',type=Path);a=p.parse_args();r=replay(a.directory)
    print(json.dumps(r,ensure_ascii=False,indent=2));raise SystemExit(0 if all(x['diagnosis_reproduced'] for x in r) else 1)
