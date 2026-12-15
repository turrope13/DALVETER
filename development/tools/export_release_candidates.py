#!/usr/bin/env python3
import json,hashlib,pathlib,os,re,datetime
P=pathlib.Path
B=P("/sdcard/Download/DALVETER_DEV_LAB/DALVETER_LIVE_CENTER")
I=P.home()/"dalveter-release-engine-v1"
A=P("/sdcard/Download/DALVETER_DEV_LAB/DALVETER_INTEGRATION/DALVETER_MASTER_VALIDATED.tar.gz")
EXPECTED="23ecd2a0bcc1ef17f1626d9e067e694f72091b3a9374057546164850e05d8649"
def sha(p):
 h=hashlib.sha256()
 with p.open("rb") as f:
  for c in iter(lambda:f.read(1048576),b""):h.update(c)
 return h.hexdigest()
def checked(p,root,limit=200000):
 if p.is_symlink() or not p.is_file() or not p.resolve().is_relative_to(root.resolve()) or p.stat().st_size>limit:raise RuntimeError("unsafe evidence path "+p.name)
 return p
def read_json(p,root):return json.loads(checked(p,root).read_text(encoding="utf8"))
def slot(n):
 p=B/n
 if p.is_symlink() or not p.is_file():raise RuntimeError("missing shared slot "+n)
 return p
def main():
 if os.environ.get("PREFIX")!="/data/data/com.termux/files/usr":raise RuntimeError("Termux required")
 if (I/"lock").exists():raise RuntimeError("release worker still active")
 if sha(A)!=EXPECTED:raise RuntimeError("validated parent hash mismatch")
 runs=[]
 for p in I.glob("run_*"):
  if p.is_dir() and not p.is_symlink():
   j=[d for d in p.glob("dv_*") if d.is_dir() and not d.is_symlink() and (d/"independent_review.json").is_file()]
   if len(j)==13:runs.append((p,j))
 if len(runs)!=1:raise RuntimeError("expected one completed 13-job run, found "+str(len(runs)))
 run,jobs=runs[0];tree=run/"parent"
 mf=checked(tree/"SHA256SUMS.txt",tree,2000000)
 hashes={}
 for line in mf.read_text().splitlines():
  h,r=line.split("  ",1);q=pathlib.PurePosixPath(r)
  if not re.fullmatch("[0-9a-f]{64}",h) or q.is_absolute() or ".." in q.parts or r in hashes:raise RuntimeError("manifest invalid")
  hashes[r]=h
 if len(hashes)!=2970:raise RuntimeError("unexpected parent manifest")
 out=[]
 for j in sorted(jobs):
  d=read_json(j/"develop.json",j);v=read_json(j/"independent_review.json",j)
  files=[];paths=set()
  for path in sorted((j/"candidate").rglob("*.kt")):
   checked(path,j,100000)
   rel=path.relative_to(j/"candidate").as_posix()
   if not re.fullmatch(r"APPLICATION/app/src/(main|test)/java/ru/dikora/app/[A-Za-z0-9_/]+\.kt",rel):raise RuntimeError("unexpected Kotlin path")
   if re.search(r"auth|secret|credential|password|keystore|token",rel,re.I):raise RuntimeError("sensitive source path")
   s=path.read_text(encoding="utf8")
   if re.search(r'(?i)(?:api[_-]?key|password|access[_-]?token)\s*=\s*"[A-Za-z0-9_-]{20,}"',s):raise RuntimeError("possible credential in candidate")
   parent=None
   if rel in hashes:
    old=checked(tree/rel,tree,100000)
    if sha(old)!=hashes[rel]:raise RuntimeError("parent changed "+rel)
    parent=old.read_text(encoding="utf8")
    if re.search(r'(?i)(?:api[_-]?key|password|access[_-]?token)\s*=\s*"[A-Za-z0-9_-]{20,}"',parent):raise RuntimeError("possible credential in parent")
   files.append({"path":rel,"sha256":sha(path),"parent_sha256":hashes.get(rel),"parent":parent,"candidate":s});paths.add(rel)
  expected={e["path"] for e in d.get("edits",[])}|{e["path"] for e in d.get("creates",[])}
  if paths!=expected:raise RuntimeError("candidate set mismatch "+j.name)
  out.append({"job":j.name,"verdict":v.get("verdict"),"findings":v.get("findings"),"required_tests":v.get("required_tests"),"summary":d.get("summary"),"scenario":d.get("user_scenario"),"regression":d.get("regression"),"blockers":d.get("blockers"),"files":files,"patch_sha256":sha(checked(j/"candidate.patch",j))})
 report={"parent":EXPECTED,"run":run.name,"jobs":out,"source_files":sum(len(x["files"]) for x in out),"android":"NOT_RUN","status":"EXPORTED_FOR_INDEPENDENT_VALIDATION"}
 p=slot("release-candidates-export.json")
 if p.stat().st_size:raise RuntimeError("existing export preserved")
 with p.open("w",encoding="utf8") as f:json.dump(report,f,ensure_ascii=False,indent=2)
 msg="Candidate evidence exported: "+str(len(out))+" jobs, "+str(report["source_files"])+" files | sha256="+sha(p)
 print(msg,flush=True)
 with slot("center.log").open("a",encoding="utf8") as f:f.write(datetime.datetime.now().astimezone().isoformat(timespec="seconds")+" [SAVE] "+msg+"\n")
 slot("release-export.done").write_text("0\n")
if __name__=="__main__":
 try:main()
 except Exception as e:
  print("EXPORT_BLOCKED "+str(e)[:350],flush=True)
  raise
