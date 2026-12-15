#!/usr/bin/env python3
import os,sys,pathlib,hashlib,json,tarfile,shutil,subprocess,re,datetime,uuid,traceback
P=pathlib.Path
ROOT=P("/sdcard/Download/DALVETER_DEV_LAB")
B=ROOT/"DALVETER_INTEGRATION"
L=ROOT/"DALVETER_LIVE_CENTER"
H=P.home()
BASE=H/"dalveter-full-development/source"
A=ROOT/"OPENCODE_MASTER_019_PRIVACY/DALVETER_MASTER_20261215_19.tar.gz"
PARENT="a4887f6074c3ab1306f289234fb22633ac94c0f73f3fdbdd435340f365e797f2"
PATCH="ef2c2987fc0dc8556b1bdc1372d66437141b135027b9c7fa6163f60fac2955e2"
INDEX="84e218d8b9cb2b89f7dbaa3d86a3a764e368e579d79d2736ccbe7e65c169bfc6"
HARNESS="d9bbe71c13d6149e9c4cf82c7b8d905ae1c3f706e297711e1bb47ea36259cb63"
MAIN="APPLICATION/app/src/main/java/ru/dikora/app/"
SELECT={
 "map":"data/map/OfflineGeodesy.kt",
 "field":"data/core/FieldCalculations.kt",
 "planner":"data/planner/ExpeditionResources.kt",
 "safety":"data/safety/SafetyDeadlineStatus.kt",
 "routes":"data/map/RouteSketch.kt",
 "privacy_search":"data/core/SensitiveTextPolicy.kt"
}
TESTS=["check-map-layer-policy","check-navigation","check-weather-cache","check-field-budget","check-fuel-range","check-gear-review","check-gear-group","check-gear-care","check-planner-resources","check-trip-history","check-journal-calendar","check-knowledge-typo-distance","check-privacy-search"]
SOURCES=list(SELECT.values())+["data/PlaceCoordinates.kt","data/map/RouteGeometry.kt","data/safety/SafetyModels.kt"]
DEFER={
 "weather":"Meaning of forecast flag at exact timestamp needs caller contract review.",
 "gear":"Extreme BigDecimal formatting needs additional bounds and caller analysis.",
 "gear_groups":"Rejecting an entire pack for one invalid weight may regress recovery.",
 "gear_care":"Search expansion needs search semantics and UI review.",
 "calendar":"Out-of-range year handling needs public contract review.",
 "knowledge":"Cache immutability needs consumer and catalog mutation tests.",
 "home_ui":"Traccar malformed UTF-8 and error propagation need Android/JSON tests.",
 "storage_export":"Strict JSON parsing needs Android JSON and export lifecycle tests.",
 "performance":"Allocation optimization needs equivalence and measured benefit.",
 "release":"Preference adapter requires Android JSON and FavoriteIdStore data-loss tests."
}
def hashfile(p):
 h=hashlib.sha256()
 with p.open("rb") as f:
  for c in iter(lambda:f.read(1048576),b""):h.update(c)
 return h.hexdigest()
def check(p,h):
 if not p.is_file() or p.is_symlink() or hashfile(p)!=h:raise RuntimeError("hash mismatch: "+str(p))
def slot(n):
 p=B/n
 if not p.is_file() or p.is_symlink():raise RuntimeError("missing safe slot "+n)
 return p
def event(kind,msg):
 print("["+kind+"] "+msg,flush=True)
 # Mirror selected real events in LIVE CENTER without changing the completed AI queue.
 obj={"at":datetime.datetime.now().astimezone().isoformat(timespec="seconds"),"kind":kind,"message":msg}
 for n,s in [("events.jsonl",json.dumps(obj,ensure_ascii=False)+"\n"),("center.log",obj["at"]+" ["+kind+"] "+msg+"\n")]:
  f=L/n
  if f.is_file() and not f.is_symlink():
   with f.open("a",encoding="utf8") as o:o.write(s)
def state(s,**extra):
 slot("status.json").write_text(json.dumps({"status":s,"updated":datetime.datetime.now().astimezone().isoformat(),**extra},ensure_ascii=False)+"\n")
def manifest(raw):
 out={}
 for line in raw.decode("utf8").splitlines():
  h,r=line.split("  ",1);q=pathlib.PurePosixPath(r)
  if not re.fullmatch("[0-9a-f]{64}",h) or q.is_absolute() or ".." in q.parts or r in out or r=="SHA256SUMS.txt":raise RuntimeError("invalid manifest")
  out[r]=h
 return out
def snapshot(dest):
 check(A,PARENT)
 with tarfile.open(A,"r:gz") as t:
  m=t.getmember("DALVETER_MASTER/SHA256SUMS.txt")
  if not m.isfile() or m.size>1000000:raise RuntimeError("invalid archived manifest")
  raw=t.extractfile(m).read()
 expected=manifest(raw)
 if len(expected)!=2965 or (BASE/"SHA256SUMS.txt").read_bytes()!=raw:raise RuntimeError("base manifest mismatch")
 dest.mkdir()
 for r,h in expected.items():
  f=BASE/r
  if not f.resolve().is_relative_to(BASE.resolve()):raise RuntimeError("source escapes root")
  check(f,h)
  dst=dest/r;dst.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(f,dst)
  check(dst,h)
 (dest/"SHA256SUMS.txt").write_bytes(raw)
 event("BASE","MASTER019 verified and copied: 2965/2965 files")
 return expected
def getpatches():
 check(L/"candidate.patch",PATCH);check(L/"candidates.tsv",INDEX)
 rows=[x.split("\t") for x in (L/"candidates.tsv").read_text().splitlines()]
 if len(rows)!=19 or any(len(x)!=5 for x in rows):raise RuntimeError("candidate index mismatch")
 jobs={}
 raw=(L/"candidate.patch").read_text()
 for m in re.finditer(r"(?m)^# JOB ([A-Za-z0-9_]+) \| UNTESTED\n",raw):
  end=raw.find("\n# JOB ",m.end())
  part=raw[m.end():end if end>=0 else len(raw)]
  if not part.endswith("\n"):raise RuntimeError("invalid patch end")
  jobs[m.group(1)]=part
 if len(jobs)!=19:raise RuntimeError("job count mismatch")
 for j,mod,path,h,status in rows:
  if status!="REVIEW_REQUIRED" or hashlib.sha256(jobs[j].encode()).hexdigest()!=h:raise RuntimeError("job hash mismatch "+j)
 return rows,jobs
def apply_exact(original,patch,path):
 lines=patch.splitlines(keepends=True);src=original.splitlines(keepends=True)
 if lines[:2]!=["--- MASTER019/"+path+"\n","+++ CANDIDATE/"+path+"\n"]:raise RuntimeError("patch path mismatch")
 out=[];pos=0;i=2
 while i<len(lines):
  m=re.match(r"^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@",lines[i])
  if not m:raise RuntimeError("invalid hunk")
  start=int(m[1])-1;oldn=int(m[2] or "1");newn=int(m[4] or "1")
  if start<pos:raise RuntimeError("overlap")
  out.extend(src[pos:start]);pos=start;i+=1;oldcount=newcount=0
  while i<len(lines) and not lines[i].startswith("@@ "):
   x=lines[i];i+=1
   if not x or x[0] not in " +-":raise RuntimeError("invalid patch line")
   if x[0] in " -":
    if pos>=len(src) or src[pos]!=x[1:]:raise RuntimeError("exact context mismatch")
    oldcount+=1;pos+=1
   if x[0] in " +":out.append(x[1:]);newcount+=1
  if (oldcount,newcount)!=(oldn,newn):raise RuntimeError("hunk length mismatch")
 out.extend(src[pos:])
 return "".join(out)
def run(cmd,log,env,cwd,timeout):
 with log.open("w",encoding="utf8") as f:
  try:
   r=subprocess.run(cmd,cwd=cwd,env=env,stdout=f,stderr=subprocess.STDOUT,timeout=timeout)
   rc=r.returncode
  except subprocess.TimeoutExpired:rc=124
 return rc
def regression(tree,work,env,label):
 path=work/("regression-"+label+".jar")
 log=work/("regression-"+label+".log")
 cmd=["kotlinc","-jvm-target","17"]+[str(tree/MAIN/f) for f in SOURCES]+[str(work/"CandidateRegression.kt"),"-include-runtime","-d",str(path)]
 rc=run(cmd,work/("compile-"+label+".log"),env,tree,150)
 if rc:raise RuntimeError("regression compile failed "+label+" rc="+str(rc))
 rc=run(["java","-Xmx256m","-jar",str(path)],log,env,tree,60)
 if rc:raise RuntimeError("regression run failed "+label+" rc="+str(rc))
 result={}
 for line in log.read_text().splitlines():
  if line.startswith("RESULT\t"):
   _,g,p,t=line.split("\t");result[g]=(int(p),int(t))
 if set(result)!=set(SELECT) or any(not 0<=p<=t or t<=0 for p,t in result.values()):raise RuntimeError("incomplete regression evidence")
 for g,(p,t) in result.items():event("TEST",label+" "+g+" "+str(p)+"/"+str(t))
 return result
def review_report(rows,accepted,baseline,after):
 with slot("review.tsv").open("w",encoding="utf8") as f:
  f.write("module\tstatus\treason\n")
  for j,m,path,h,s in rows:
   if m in accepted:
    reason="BEFORE %d/%d; AFTER %d/%d"%(baseline[m]+after[m])
    st="TARGETED_PASS_PENDING_FULL_REGRESSION"
   elif m in ("navigation","offline_data"):
    st="DUPLICATE";reason="identical map patch"
   elif m=="diary":
    st="ALTERNATIVE";reason="same scale guard as planner; no duplicate integration"
   elif m in SELECT:
    st="NOT_ACCEPTED";reason="baseline defect not reproduced or candidate regression failed"
   else:
    st="DEFERRED";reason=DEFER.get(m,"independent review required")
   f.write(m+"\t"+st+"\t"+reason+"\n")
def archive(tree,work,expected,accepted,baseline,after):
 report=tree/"CHECKPOINT_VALIDATED_CANDIDATES.md"
 if report.exists():raise RuntimeError("unexpected existing checkpoint report")
 report.write_text("# DALVETER — проверенная интеграция кандидатов\n\nParent MASTER019 SHA256: "+PARENT+"\n\nAstra Fast initial review: 21 directions, 19 candidates; only independently reproduced and tested fixes accepted.\n\n"+"\n".join(f"- {g}: {baseline[g][0]}/{baseline[g][1]} before; {after[g][0]}/{after[g][1]} after." for g in accepted)+"\n\n13/13 existing host Kotlin/JVM groups passed on this integrated copy. Android build, device tests, APK/AAB and full JUnit project NOT_RUN. Remaining candidates deferred; see integration evidence. No quota-based stop. This checkpoint supersedes older status text for these specific fixes only.\n",encoding="utf8")
 for n,source in [("VALIDATED_CANDIDATE_REVIEW.tsv",slot("review.tsv")),("VALIDATED_HOST_TESTS.tsv",slot("tests.tsv"))]:
  if (tree/n).exists():raise RuntimeError("checkpoint metadata collision")
  shutil.copy2(source,tree/n)
 # Persist the independent test as source plus executable instructions.
 h=tree/"APPLICATION/scripts/local/CandidateRegression.kt"
 if h.exists():raise RuntimeError("regression test already exists")
 shutil.copy2(work/"CandidateRegression.kt",h)
 sh=tree/"APPLICATION/scripts/local/check-validated-candidates.sh"
 if sh.exists():raise RuntimeError("regression script collision")
 script='#!/usr/bin/env bash\nset -euo pipefail\nroot=$(cd "$(dirname "$0")/../.." && pwd)\nsrc="$root/app/src/main/java/ru/dikora/app"\nscratch=$(mktemp -d)\ntrap \'rm -rf -- "$scratch"\' EXIT\nkotlinc -jvm-target 17 '+ " ".join('"$src/'+r+'"' for r in SOURCES)+' "$root/scripts/local/CandidateRegression.kt" -include-runtime -d "$scratch/checks.jar"\njava -jar "$scratch/checks.jar" | tee "$scratch/results.tsv"\nawk -F \'\\t\' \'$1=="RESULT"{n++;if($3!=$4)bad=1}END{exit !(n==6&&!bad)}\' "$scratch/results.tsv"\n'
 sh.write_text(script);sh.chmod(0o755)
 files={}
 for p in sorted(tree.rglob("*")):
  if p.is_symlink():raise RuntimeError("symlink in archive tree")
  if p.is_file():
   r=p.relative_to(tree).as_posix()
   if r!="SHA256SUMS.txt":files[r]=hashfile(p)
 changed={r for r in expected if files.get(r)!=expected[r]}
 want={MAIN+SELECT[g] for g in accepted}
 if changed!=want or any(r not in files for r in expected):raise RuntimeError("unexpected baseline changes")
 if len(set(files)-set(expected))!=5:raise RuntimeError("unexpected added files")
 (tree/"SHA256SUMS.txt").write_text("".join(h+"  "+r+"\n" for r,h in sorted(files.items())))
 out=work/"DALVETER_MASTER_VALIDATED.tar.gz"
 with tarfile.open(out,"x:gz",compresslevel=3) as t:t.add(tree,arcname="DALVETER_MASTER")
 # Independently hash every member of newly created archive.
 actual={};raw=None
 with tarfile.open(out,"r|gz") as t:
  for m in t:
   if m.isdir():continue
   if not m.isfile() or not m.name.startswith("DALVETER_MASTER/"):raise RuntimeError("unexpected archive member")
   r=m.name.removeprefix("DALVETER_MASTER/")
   f=t.extractfile(m)
   if r=="SHA256SUMS.txt":
    if raw is not None:raise RuntimeError("duplicate manifest")
    raw=f.read()
   else:
    if r in actual:raise RuntimeError("duplicate archive member")
    digest=hashlib.sha256()
    for chunk in iter(lambda:f.read(1048576),b""):digest.update(chunk)
    actual[r]=digest.hexdigest()
 if raw is None or manifest(raw)!=actual or actual!=files:raise RuntimeError("archive verification failed")
 check(A,PARENT)
 shared=slot("DALVETER_MASTER_VALIDATED.tar.gz")
 if shared.stat().st_size:raise RuntimeError("existing shared archive preserved")
 with out.open("rb") as src,shared.open("wb") as dst:shutil.copyfileobj(src,dst,1048576)
 digest=hashfile(out);check(shared,digest)
 slot("master.sha256").write_text(digest+"  "+shared.name+"\n")
 slot("report.md").write_text(report.read_text()+"\nVerified archive members: "+str(len(files))+" plus manifest.\nSHA256: "+digest+"\nShared archive: "+str(shared)+"\n")
 event("SAVE","Verified archive "+str(len(files))+" files + manifest | "+digest)
 state("VALIDATED_CHECKPOINT",accepted=len(accepted),host_tests="13/13",sha256=digest,android="NOT_RUN",path=str(shared))
def main():
 if slot("integration.done").stat().st_size or slot("DALVETER_MASTER_VALIDATED.tar.gz").stat().st_size:raise RuntimeError("existing integration preserved")
 if json.loads((L/"state.json").read_text()).get("status")!="REVIEW_REQUIRED":raise RuntimeError("AI queue not complete")
 parent=H/"dalveter-integration"
 parent.mkdir(exist_ok=True,mode=0o700)
 lock=parent/"lock";lock.mkdir()
 try:
  work=parent/("run_"+uuid.uuid4().hex[:12]);work.mkdir()
  tree=work/"DALVETER_MASTER"
  state("VERIFYING")
  expected=snapshot(tree);rows,jobs=getpatches()
  check(B/"CandidateRegression.kt",HARNESS)
  # Avoid enormous scale allocation on the old implementation. The MIN_VALUE
  # case provokes scale-overflow before exponentiation; ordinary +/-1000 tests
  # still reproduce the missing guard.
  harness=(B/"CandidateRegression.kt").read_text().replace("Int.MIN_VALUE,Int.MAX_VALUE","Int.MIN_VALUE")
  # Do not emit thousands of redundant failure lines from the before harness.
  harness=harness.replace('else println("FAIL $group $label "','else if (count[0] <= 60) println("FAIL $group $label "')
  (work/"CandidateRegression.kt").write_text(harness)
  repair=H/"dalveter-kotlin-repair"
  if not (repair/"bin/kotlinc").is_file():raise RuntimeError("corrected Kotlin compiler unavailable")
  env=dict(os.environ,DV_KOTLIN_HOME=str(repair),PATH=str(repair/"bin")+":"+os.environ["PATH"])
  state("BASELINE_REGRESSION")
  before=regression(tree,work,env,"BEFORE")
  originals={}
  for j,g,r,h,s in rows:
   if g not in SELECT:continue
   if r!=MAIN+SELECT[g]:raise RuntimeError("unreviewed path")
   p=tree/r
   originals[g]=p.read_text()
   p.write_text(apply_exact(originals[g],jobs[j],r))
   event("EDIT","isolated candidate "+r)
  if set(originals)!=set(SELECT):raise RuntimeError("missing reviewed candidate")
  state("CANDIDATE_REGRESSION")
  after=regression(tree,work,env,"AFTER")
  accepted=[g for g in SELECT if before[g][0]<before[g][1] and after[g][0]==after[g][1]]
  for g in SELECT:
   if g not in accepted:
    (tree/MAIN/SELECT[g]).write_text(originals[g]);event("RESULT","reverted "+g+"; targeted acceptance failed")
  review_report(rows,accepted,before,after)
  if not accepted:raise RuntimeError("no independently proven fixes")
  if len(accepted)!=len(SELECT):raise RuntimeError("Some targeted candidates failed; review.tsv saved, no incomplete regression checkpoint published")
  # Confirm integrated copy after any reversions. Nonaccepted groups are allowed
  # to retain their known baseline defects; accepted groups must all pass.
  if len(accepted)!=len(SELECT):
   final=regression(tree,work,env,"INTEGRATED")
   if any(final[g][0]!=final[g][1] for g in accepted):raise RuntimeError("integrated regression failed")
  slot("tests.tsv").write_text("test\tstatus\texit_code\n")
  passed=0
  for name in TESTS:
   state("HOST_REGRESSION",test=name,passed=passed,total=len(TESTS),accepted=len(accepted))
   event("TEST","START "+name)
   rc=run(["bash",str(tree/"APPLICATION/scripts/local"/(name+".sh"))],work/(name+".log"),env,tree/"APPLICATION",180)
   status="PASS" if rc==0 else "FAIL_OR_ENVIRONMENT"
   with slot("tests.tsv").open("a") as f:f.write(name+"\t"+status+"\t"+str(rc)+"\n")
   event("TEST",name+" "+status+" "+str(rc))
   if rc:
    for line in (work/(name+".log")).read_text(errors="replace").splitlines()[-8:]:print(line[:500],flush=True)
   passed+=int(rc==0)
  if passed!=len(TESTS):raise RuntimeError("host suite "+str(passed)+"/13; no new master published")
  # Keep durable independent evidence inside the private run and report export.
  txt=slot("review.tsv").read_text().replace("TARGETED_PASS_PENDING_FULL_REGRESSION","ACCEPTED_HOST_PASS")
  slot("review.tsv").write_text(txt)
  state("PACKAGING_VALIDATED_SOURCE",accepted=len(accepted),passed=passed)
  archive(tree,work,expected,accepted,before,after)
 finally:lock.rmdir()
if __name__=="__main__":
 try:main()
 except BaseException as e:
  state("BLOCKED",reason=str(e)[:600])
  event("ERROR",str(e)[:600])
  traceback.print_exc();sys.exit(1)
