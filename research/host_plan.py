#!/usr/bin/env python3
"""Validate a deliberately small, model-independent host command plan."""
import argparse
import json
import subprocess
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
COMMANDS={
    "provenance":["python3","research/audit_upstream.py"],
    "registry":["python3","research/audit_source_registry.py"],
    "research-tests":["python3","-m","unittest","discover","-s","research","-p","test_*.py"],
    "navigation":["bash","scripts/local/check-navigation.sh"],
    "astronomy":["bash","scripts/local/check-astronomy.sh"],
    "field-budget":["bash","scripts/local/check-field-budget.sh"],
    "read-gate":["bash","scripts/local/check-read-gate.sh"],
}
def validate(plan):
    if not isinstance(plan,dict) or set(plan)!={"checks"}:
        raise ValueError("Plan must contain only checks")
    checks=plan["checks"]
    if not isinstance(checks,list) or not 1<=len(checks)<=5:
        raise ValueError("Expected 1–5 named checks")
    if any(not isinstance(name,str) or name not in COMMANDS for name in checks):
        raise ValueError("Unknown check: arbitrary shell commands are forbidden")
    if len(set(checks))!=len(checks):
        raise ValueError("Duplicate checks")
    return checks

def execute(plan):
    result=[]
    for name in validate(plan):
        try:
            p=subprocess.run(COMMANDS[name],cwd=ROOT,capture_output=True,text=True,errors="replace",timeout=120)
            result.append({"check":name,"status":"PASS" if p.returncode==0 else "FAIL",
                           "exit_code":p.returncode,"tail":(p.stdout+p.stderr)[-1500:]})
        except (OSError,subprocess.TimeoutExpired) as exc:
            result.append({"check":name,"status":"BLOCKED","reason":type(exc).__name__})
    return result

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("plan",type=Path)
    a=parser.parse_args()
    result=execute(json.loads(a.plan.read_text()))
    print(json.dumps(result,ensure_ascii=False,indent=2))
    return int(any(item["status"]!="PASS" for item in result))
if __name__=="__main__":
    raise SystemExit(main())
