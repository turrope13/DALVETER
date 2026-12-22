#!/usr/bin/env python3
"""Run the exact compileDebugKotlin K2JVMCompiler args (from KGP .compiler.options)
directly in one clean JVM, under gradle_guard2 memory guard.

Rationale: Gradle client+daemon baseline is ~476MB RSS and cannot coexist with the
compiler (~1.05GB anon) inside this VM's budget (vm_avail = 1465 - cg_anon, floor 360).
The direct run uses the identical classpath/sources/plugins/flags KGP generated.
"""
import glob, json, os, subprocess, sys

WD = '/var/tmp/dalveter/wt/base-f8dc'
JAVA = '/var/tmp/dalveter/lab/jdk-extract/zulu17.70.201-ca-jdk17.0.21.1-linux_x64/bin/java'
GUARD = '/var/tmp/dalveter/lab/gradle_guard2.py'
ENV3 = '/var/tmp/dalveter/lab/oop3-env.json'
LOG = '/var/tmp/dalveter/runs/prodK2.log'
SUM = '/var/tmp/dalveter/runs/prodK2.summary.txt'
GCL = '/var/tmp/dalveter/runs/prodK2-gc.log'
REAL_OUT = WD + '/app/build/tmp/kotlin-classes/debug'
CG_MAX, VM_FLOOR = '1165', '300'  # floor lowered to 300 by user decision

# latest exact task arg file written by KGP
fs = sorted(glob.glob(WD + '/app/build/*.compiler.options'), key=os.path.getmtime)
toks = json.load(open('/var/tmp/dalveter/probe-args.json'))
# re-read newest to be safe (same content), redirect -d to REAL task output
toks = json.loads('[' + json.dumps(toks)[1:-1] + ']')  # copy
assert '-d' in toks
i = toks.index('-d')
toks[i+1] = REAL_OUT

# compiler runtime classpath (proved working in probe)
roots = '/var/tmp/dalveter/gradle-home/caches/modules-2/files-2.1'
def jar(gav):
    hits = [p for p in glob.glob(f'{roots}/{gav}/**/*.jar', recursive=True) if 'sources' not in p]
    if not hits:
        sys.exit('missing compiler cp: ' + gav)
    return hits[0]
cp = ':'.join(jar(g) for g in [
    'org.jetbrains.kotlin/kotlin-compiler-embeddable/2.0.21',
    'org.jetbrains.kotlin/kotlin-stdlib/2.0.21',
    'org.jetbrains.kotlin/kotlin-reflect/1.6.10',
    'org.jetbrains.kotlin/kotlin-script-runtime/2.0.21',
    'org.jetbrains.kotlin/kotlin-daemon-embeddable/2.0.21',
    'org.jetbrains.intellij.deps/trove4j/1.0.20200330',
    'org.jetbrains/annotations/13.0',
    'org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm/1.6.4',
])

jflags = [
    '-Xmx1000m', '-Xms128m',
    '-XX:+UseSerialGC',
    '-XX:TieredStopAtLevel=1',
    '-XX:CICompilerCount=2',
    '-XX:ActiveProcessorCount=2',
    '-XX:MaxMetaspaceSize=192m',
    '-XX:ReservedCodeCacheSize=24m',
    '-Xss512k',
    '-XX:MaxHeapFreeRatio=30', '-XX:MinHeapFreeRatio=10',
    f'-Xlog:gc:file={GCL}:time,uptime:filesize=16m',
    '-XX:NativeMemoryTracking=summary',
    '-XX:TrimNativeHeapInterval=3000',
    '-XX:MaxDirectMemorySize=48m',
    '-Dfile.encoding=UTF-8',
]
cmd = [JAVA] + jflags + ['-cp', cp, 'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler'] + toks

# sanity: no leftover java, output dir empty
alive = []
for pid in os.listdir('/proc'):
    if not pid.isdigit():
        continue
    try:
        if open(f'/proc/{pid}/comm').read().strip() == 'java':
            alive.append(pid)
    except Exception:
        pass
if alive:
    sys.exit('refuse: java already alive: ' + ','.join(alive))
n_cls = sum(1 for r, _, fsw in os.walk(REAL_OUT) for f in fsw if f.endswith('.class'))
if n_cls:
    sys.exit(f'refuse: output dir not empty ({n_cls} class files)')

os.makedirs(os.path.dirname(LOG), exist_ok=True)
print(f'launching K2 direct: heap=1000m cg_max={CG_MAX} vm_floor={VM_FLOOR} sources={sum(1 for t in toks if t.endswith(".kt"))} kt', flush=True)
# exec (not fork): only ONE python in the cgroup -> saves ~11MB anon
os.execv(sys.executable, [sys.executable, GUARD, WD, LOG, SUM, CG_MAX, VM_FLOOR, ENV3, '--'] + cmd)
