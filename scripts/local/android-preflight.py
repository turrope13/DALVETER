#!/usr/bin/env python3
"""Read-only Android build prerequisite check; no downloads or license acceptance."""
import argparse, json, os, re, shutil, subprocess, sys, tomllib, zipfile
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]
def run():
    p=argparse.ArgumentParser(); p.add_argument('--mode',choices=['debug','native'],default='debug'); p.add_argument('--sdk',type=Path); args=p.parse_args()
    v=tomllib.loads((ROOT/'gradle/libs.versions.toml').read_text())['versions']
    wrapper=ROOT/'gradle/wrapper/gradle-wrapper.properties'; properties=dict(line.split('=',1) for line in wrapper.read_text().splitlines() if '=' in line and not line.startswith('#'))
    build=(ROOT/'app/build.gradle.kts').read_text(); compile_sdk=re.search(r'compileSdk\s*=\s*(\d+)',build).group(1); ndk=re.search(r'ndkVersion\s*=\s*"([^"]+)"',build).group(1); cmake=re.search(r'version\s*=\s*"(3\.[^"]+)"',build).group(1)
    local=ROOT/'local.properties'; local_sdk=None
    if local.is_file():
        for line in local.read_text().splitlines():
            if line.startswith('sdk.dir='): local_sdk=line.split('=',1)[1].replace('\\:',':').replace('\\\\','\\')
    sdk=next((Path(x).expanduser() for x in [args.sdk,local_sdk,os.getenv('ANDROID_HOME'),os.getenv('ANDROID_SDK_ROOT'),str(Path.home()/'Android/Sdk')] if x and Path(x).expanduser().is_dir()),None)
    java_home=os.getenv('JAVA_HOME'); java=str(Path(java_home)/'bin/java') if java_home else shutil.which('java'); checks={}
    def record(name,ok,detail,required=True): checks[name]={'ok':bool(ok),'detail':detail,'required':required}
    try:
        result=subprocess.run([java,'-version'],capture_output=True,text=True,timeout=10); ver=next((line for line in (result.stderr+result.stdout).splitlines() if 'version "' in line),''); major=int(re.search(r'version "(\d+)',ver).group(1)); record('jdk',result.returncode==0 and 17<=major<=22,ver)
    except (OSError,ValueError,TypeError,AttributeError,IndexError,subprocess.TimeoutExpired): record('jdk',False,'JDK 17 recommended; Gradle 8.9 supports runtime through Java 22')
    javac=str(Path(java_home)/'bin/javac') if java_home else shutil.which('javac')
    record('java_compiler',bool(javac and os.access(javac,os.X_OK)),str(javac or 'Missing javac'))
    try:
        with zipfile.ZipFile(ROOT/'gradle/wrapper/gradle-wrapper.jar') as z: ok=z.testzip() is None and 'org/gradle/wrapper/GradleWrapperMain.class' in z.namelist()
    except (OSError,zipfile.BadZipFile): ok=False
    record('wrapper',ok and bool(re.fullmatch(r'[0-9a-f]{64}',properties.get('distributionSha256Sum',''))),properties.get('distributionUrl',''))
    record('sdk',sdk is not None,str(sdk) if sdk else 'No SDK directory found')
    def sdkfile(name,path,required=True): record(name,sdk is not None and (sdk/path).is_file(),path,required)
    sdkfile('platform',f'platforms/android-{compile_sdk}/android.jar'); sdkfile('build_tools','build-tools/34.0.0/aapt2'); sdkfile('adb','platform-tools/adb',False); sdkfile('emulator','emulator/emulator',False)
    native=args.mode=='native'; sdkfile('ndk',f'ndk/{ndk}/source.properties',native); sdkfile('cmake',f'cmake/{cmake}/bin/cmake',native); sdkfile('ninja',f'cmake/{cmake}/bin/ninja',native)
    llama=ROOT/'app/src/main/cpp/llama.cpp'; record('llama_sources',all((llama/x).is_file() for x in ['CMakeLists.txt','include/llama.h','ggml/include/ggml.h']),'Pinned local source tree required; no network fetch',native)
    cache=Path(os.getenv('GRADLE_USER_HOME',str(Path.home()/'.gradle'))); dist=list((cache/'wrapper/dists/gradle-8.9-bin').glob('*/gradle-8.9/bin/gradle')); record('gradle_cached',any(x.is_file() for x in dist) or bool(shutil.which('gradle')),'Installed Gradle or wrapper cache; verify exact version before building.')
    record('dependency_cache',(cache/'caches/modules-2/files-2.1').is_dir(),'Cache presence only, not completeness')
    agp=cache/'caches/modules-2/files-2.1/com.android.tools.build/gradle'/v['agp']
    record('agp_cached',any(agp.glob('*/gradle-*.jar')),'AGP artifact presence only; offline Gradle resolution is the authoritative check')
    ok=all(c['ok'] for c in checks.values() if c['required']); print(json.dumps({'mode':args.mode,'versions':v,'compileSdk':compile_sdk,'ndk':ndk,'cmake':cmake,'checks':checks,'ready_to_attempt':ok,'android_build_confirmed':False},indent=2)); return 0 if ok else 2
if __name__=='__main__': sys.exit(run())
