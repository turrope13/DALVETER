#!/usr/bin/env python3
"""DALVETER LOCAL LAB: explicit offline checks; no Gradle or network invocation."""
import argparse, datetime, hashlib, json, os, re, shutil, subprocess, sys, tempfile, time
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--out',type=Path,default=ROOT/'lab-results')
    args=p.parse_args(); out=args.out.resolve(); out.mkdir(parents=True,exist_ok=True)
    env={**os.environ,'PYTHONDONTWRITEBYTECODE':'1'}
    results=[]
    def run(name, command, requires=(), kind='executed', timeout=180):
        missing=[x for x in requires if not shutil.which(x)]
        log=out/(name+'.log'); start=time.monotonic(); rc=None
        if missing: status='BLOCKED'; output='Missing tools: '+', '.join(missing)
        else:
            try:
                proc=subprocess.run(command,cwd=ROOT,env=env,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',timeout=timeout)
                rc=proc.returncode; output=proc.stdout; status='PASS' if rc==0 else 'FAIL'
            except (OSError,subprocess.TimeoutExpired) as e:
                status='FAIL'; output=str(e)
        log.write_text(output,encoding='utf-8'); result={'name':name,'status':status,'kind':kind,'exit_code':rc,'seconds':round(time.monotonic()-start,2),'log':log.name}
        results.append(result); print(f'{status:7} {name}',flush=True)
    run('regression_comparator_tests',[sys.executable,'-m','unittest','discover','-s','scripts/lab','-p','test_*.py'])
    run('project_sqlite',[sys.executable,'scripts/lab/audit_project.py'],kind='static checks and real host SQLite')
    run('photo_licenses',[sys.executable,'scripts/knowledge/check_licenses.py'],kind='bundled photo license deeds')
    run('knowledge_tests',[sys.executable,'-m','unittest','discover','-s','scripts/knowledge','-p','test_*.py'])
    run('knowledge_catalog',[sys.executable,'scripts/knowledge/audit_catalog.py','--report',str(out/'catalog.json')],kind='catalog integrity, not factual verification')
    run('native_script_tests',['bash','scripts/ci/test-native-verification.sh'],('bash',),kind='mock native tools')
    run('cache_script_tests',['bash','scripts/ci/test-cache-robolectric-sdks.sh'],('bash',),kind='mock network')
    compiler=next((x for x in ('clang++','g++','c++') if shutil.which(x)),'clang++')
    with tempfile.TemporaryDirectory(prefix='dalveter-lab-') as tmp:
        exe=str(Path(tmp)/'native-policy')
        run('native_policy_compile',[compiler,'-std=c++17','-Wall','-Wextra','-Werror','-UNDEBUG','-Iapp/src/main/cpp','app/src/test/cpp/inference_policy_test.cpp','-o',exe],(compiler,),kind='host C++ compilation')
        if results[-1]['status']=='PASS': run('native_policy_run',[exe],kind='host C++ assertions, not Android JNI')
        else: results.append({'name':'native_policy_run','status':'BLOCKED','kind':'host C++ assertions','reason':'Compile did not pass'})
    run('kotlin_jvm',['bash','scripts/local/check-jvm.sh'],('bash','kotlinc','java'),kind='production Kotlin compiled on host',timeout=240)
    run('map_wrap_contract',[sys.executable,'scripts/local/test_map_wrap_contract.py'],kind='static wrapping header and Mapsforge tile-index contract')
    run('super_lab_contract',[sys.executable,'scripts/local/test_super_lab_contract.py'],kind='static Super Lab log and packaging contract')
    run('kotlin_test_val_names',[sys.executable,'scripts/local/test_kotlin_test_val_names.py'],kind='static Conflicting declarations guard for test vals')
    run('map_field_jvm',['bash','scripts/local/check-map-field.sh'],('bash','kotlinc','java'),kind='production map, GPS policy, GPX and field Kotlin compiled on host',timeout=180)
    run('navigation_jvm',['bash','scripts/local/check-navigation.sh'],('bash','kotlinc','java'),kind='production GPX import and navigation geometry on JVM',timeout=180)
    run('trip_map_jvm',['bash','scripts/local/check-trip-map.sh'],('bash','kotlinc','java'),kind='map header, bounds and plan comparison on JVM',timeout=180)
    run('gear_review_jvm',['bash','scripts/local/check-gear-review.sh'],('bash','kotlinc','java'),kind='production inventory valuation, kit comparison and packing details on JVM',timeout=180)
    run('gear_care_jvm',['bash','scripts/local/check-gear-care.sh'],('bash','kotlinc','java'),kind='production persistent gear properties, packing defaults and date policy on JVM',timeout=180)
    run('planner_resource_jvm',['bash','scripts/local/check-planner-resources.sh'],('bash','kotlinc','java'),kind='production trip resource profile and budget on JVM',timeout=180)
    run('trip_history_jvm',['bash','scripts/local/check-trip-history.sh'],('bash','kotlinc','java'),kind='production checklist and trip history comparison on JVM',timeout=180)
    run('knowledge_discovery_jvm',['bash','scripts/local/check-knowledge-discovery.sh'],('bash','kotlinc','java'),kind='production knowledge suggestions and topical discovery on JVM',timeout=180)
    run('weather_cache_jvm',['bash','scripts/local/check-weather-cache.sh'],('bash','kotlinc','java'),kind='production weather cache policy and preview selection on JVM',timeout=180)
    run('backup_safety_jvm',['bash','scripts/local/check-backup-safety.sh'],('bash','kotlinc','java'),kind='real filesystem staging and experimental checkpoint integrity on JVM',timeout=180)
    run('privacy_search_jvm',['bash','scripts/local/check-privacy-search.sh'],('bash','kotlinc','java'),kind='production shared text privacy, local search and sharing warnings on JVM',timeout=180)
    run('ai_evidence_jvm',['bash','scripts/local/check-ai-evidence.sh'],('bash','kotlinc','java','python3'),kind='production local assistant and evidence selection compiled on JVM; Android adapters excluded',timeout=240)
    run('unified_places_jvm',['bash','scripts/local/check-unified-places.sh'],('bash','kotlinc','java'),kind='production map name filter on JVM',timeout=180)
    for name,reason in [('android_build','Android SDK/NDK, Gradle and dependency cache not validated; APK not built'),('android_device','Compose rendering, GPS, sensors, alarms, network and permissions not executed'),('android_junit','Gradle Android/JUnit/Robolectric tests not executed'),('native_android','Full llama.cpp/JNI ARM64 build and 16 KiB ELF verification not executed'),('editorial_review','Catalogue sources not independently verified')]:
        results.append({'name':name,'status':'NOT_RUN','kind':'outside offline scope','reason':reason})
    files=[]
    for base in (ROOT/'app/src',ROOT/'app/schemas',ROOT/'scripts'):
        for path in sorted(base.rglob('*')):
            if path.is_file() and not path.is_symlink() and '__pycache__' not in path.parts:
                files.append({'path':path.relative_to(ROOT).as_posix(),'sha256':hashlib.sha256(path.read_bytes()).hexdigest(),'bytes':path.stat().st_size})
    tools={x:shutil.which(x) for x in ('java','kotlinc','clang++','cmake','ninja','gradle','adb','emulator')}
    sdk_paths=[Path(x) for x in [os.getenv('ANDROID_HOME'),os.getenv('ANDROID_SDK_ROOT'),str(Path.home()/'Android/Sdk'),'/opt/android-sdk','/usr/lib/android-sdk'] if x]
    sdk=[str(x) for x in sdk_paths if (x/'platforms/android-35/android.jar').is_file()]
    report={'timestamp_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),'results':results,'tools':tools,'sdk35_detected_at':sdk,'vendored_llama_cpp':(ROOT/'app/src/main/cpp/llama.cpp/CMakeLists.txt').is_file(),'main_kotlin_files':len(list((ROOT/'app/src/main').rglob('*.kt'))),'existing_unit_test_kotlin_files':len(list((ROOT/'app/src/test').rglob('*.kt'))),'inventory':files}
    (out/'report.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
    summary=['# DALVETER LOCAL LAB','', '| Check | Status | Scope |','|---|---|---|']+[f"| {r['name']} | {r['status']} | {r.get('reason',r['kind'])} |" for r in results]
    (out/'report.md').write_text('\n'.join(summary)+'\n',encoding='utf-8')
    print('Report:',out/'report.json',flush=True)
    return int(any(r['status'] in ('FAIL','BLOCKED') for r in results))
if __name__=='__main__': sys.exit(main())
