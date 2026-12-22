#!/usr/bin/env python3
import os, signal, subprocess, sys, time

# Usage: gradle_guard2.py <workdir> <log_path> <summary_path> <cg_anon_max_mb> <min_vm_avail_mb> <env_json_path> -- <gradle argv>
wd, logp, sump = sys.argv[1], sys.argv[2], sys.argv[3]
cg_max = int(sys.argv[4]); va_min = int(sys.argv[5])
envp = sys.argv[6]
assert sys.argv[7] == '--'
gargs = sys.argv[8:]

import json
extra_env = json.load(open(envp))
env = os.environ.copy()
env.update(extra_env)

fd_va = os.open('/proc/meminfo', os.O_RDONLY)
fd_an = os.open('/sys/fs/cgroup/user/memory.stat', os.O_RDONLY)

def rfd(fd, k):
    os.lseek(fd, 0, 0)
    for l in os.read(fd, 8192).decode('ascii', 'replace').splitlines():
        if l.startswith(k):
            try: return int(l.split()[1])
            except Exception: return -1
    return -1

def java_procs():
    res = []
    try:
        for pid in sorted(int(x) for x in os.listdir('/proc') if x.isdigit()):
            try:
                if pid == os.getpid():
                    continue  # never match self: our own argv contains the child's java command
                comm = open(f'/proc/{pid}/comm').read().strip()
                if comm != 'java':
                    continue  # comm is authoritative; catches long-cmdline K2JVMCompiler too
                cmd = open(f'/proc/{pid}/cmdline', 'rb').read().replace(b'\0', b' ').decode('utf-8', 'replace')
                if '/jcmd' in cmd or 'jdk.attach' in cmd:
                    continue  # jcmd helper is a java process but not our build target
                rss = 0
                for l in open(f'/proc/{pid}/status'):
                    if l.startswith('VmRSS:'):
                        rss = int(l.split()[1]) // 1024
                        break
                role = 'other'
                if 'GradleDaemon' in cmd: role = 'gradle-daemon'
                elif 'K2JVMCompiler' in cmd: role = 'k2-compiler'
                elif 'GradleMain' in cmd or 'gradle-gradle-cli' in cmd or '-Xmx64m' in cmd: role = 'gradle-client'
                elif 'JUnitTest' in cmd or 'worker.org.gradle' in cmd: role = 'test-worker'
                res.append((pid, rss, role))
            except Exception:
                pass
    except Exception:
        pass
    return res

t0 = time.time()
p = subprocess.Popen(gargs, cwd=wd, env=env, stdout=open(logp, 'w', buffering=1), stderr=subprocess.STDOUT, start_new_session=True)
# Put log fd handle close via context below? We opened anonymous file obj; keep reference:
reason = None
last_print = 0.0
gc_done = False
gc_count = 0
gc_ts = 0.0
gc_ts_diag = False
gc_ts_diag2 = False
with open(logp, 'a') as tailf:
    while True:
        rc = p.poll()
        now = time.time()
        va_kb = rfd(fd_va, 'MemAvailable:')
        an_kb = rfd(fd_an, 'anon ')
        va_mb = va_kb // 1024 if va_kb > 0 else -1
        an_mb = an_kb // (1024*1024) if an_kb > 0 else -1
        procs = java_procs()
        roles = {}
        for pid, rss, r in procs:
            roles[r] = roles.get(r, 0) + rss
        rsummary = ' '.join(f'{k}={v}MB' for k, v in sorted(roles.items())) + f' cg_anon={an_mb}MB vm_avail={va_mb}MB'
        if now - last_print >= 5:
            last_print = now
            tailf.write(f'[GUARD {int(now-t0):3d}s] {rsummary}\n')
            tailf.flush()
        # Trigger Full GC on idle gradle daemon once compiler child is running
        if not gc_done and now - t0 > 18:
            # don't do it more than once per run unless memory high
            gcpids = [pid for pid, rss, r in procs if r == 'gradle-daemon']
            k2running = any(r == 'k2-compiler' for _, _, r in procs)
            if gcpids and (k2running or now - t0 > 35):
                env_j = dict(env)
                env_j.pop('JAVA_TOOL_OPTIONS', None)
                jcmd = '/var/tmp/dalveter/lab/jdk-extract/zulu17.70.201-ca-jdk17.0.21.1-linux_x64/bin/jcmd'
                for gp in gcpids:
                    try:
                        subprocess.run([jcmd, str(gp), 'GC.run'], env=env_j, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=8)
                        tailf.write(f'[GUARD] GC.run on daemon {gp} at {int(now-t0)}s\n')
                    except Exception as e:
                        tailf.write(f'[GUARD] GC.run failed: {e}\n')
                gc_done = True
                gc_count = 1
                gc_ts = now
        elif gc_count == 1 and now - gc_ts > 25 and any(r == 'k2-compiler' for _, _, r in procs):
            gcpids = [pid for pid, rss, r in procs if r == 'gradle-daemon']
            env_j = dict(env); env_j.pop('JAVA_TOOL_OPTIONS', None)
            jcmd = '/var/tmp/dalveter/lab/jdk-extract/zulu17.70.201-ca-jdk17.0.21.1-linux_x64/bin/jcmd'
            for gp in gcpids:
                try:
                    subprocess.run([jcmd, str(gp), 'GC.run'], env=env_j, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=8)
                    tailf.write(f'[GUARD] 2nd GC.run on daemon {gp}\n')
                except Exception:
                    pass
            gc_count = 2

        # one-shot native/heap diagnostic on the K2 compiler at ~45s
        if (not gc_ts_diag and now - t0 > 45) or (not gc_ts_diag2 and now - t0 > 65):
            k2p = [pid for pid, _, r in procs if r == 'k2-compiler']
            if k2p:
                if now - t0 > 60:
                    gc_ts_diag2 = True
                else:
                    gc_ts_diag = True
                env_j = dict(env); env_j.pop('JAVA_TOOL_OPTIONS', None)
                jcmd = '/var/tmp/dalveter/lab/jdk-extract/zulu17.70.201-ca-jdk17.0.21.1-linux_x64/bin/jcmd'
                for diag in (['VM.metaspace'], ['GC.heap_info'], ['VM.native_memory', 'summary']):
                    try:
                        o = subprocess.run([jcmd, str(k2p[0])] + diag, env=env_j,
                                           stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=8)
                        txt = o.stdout.decode('utf-8', 'replace').replace('\n', ' | ')[:2600]
                        tailf.write(f'[DIAG {int(now-t0)}s] {diag}: {txt}\n')
                        tailf.flush()
                    except Exception as e:
                        tailf.write(f'[DIAG] {diag} failed: {e}\n'); tailf.flush()
        if rc is not None:
            break
        if (an_mb > cg_max and an_mb > 0) or (0 <= va_mb < va_min):
            reason = f'GUARD_KILLED at {int(now-t0)}s ({rsummary})'
            tailf.write('\n' + reason + '\n')
            # Kill all java processes belonging to this run (all java on this sandbox are ours)
            jpids = [pid for pid, _, _ in java_procs()]
            for pid in jpids:
                try: os.kill(pid, signal.SIGKILL)
                except Exception: pass
            try: os.killpg(p.pid, signal.SIGKILL)
            except Exception: pass
            break
        time.sleep(0.8)

try: p.wait(timeout=10)
except Exception: pass
# Final sweep to be 100% sure zero java left
for pid, _, _ in java_procs():
    try: os.kill(pid, signal.SIGKILL)
    except Exception: pass

rc_final = p.returncode if p.returncode is not None else 143
dur = int(time.time() - t0)
lines = [f'exit={rc_final} duration={dur}s guard={reason or "NONE"} end={time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())}']
cnt = 0
for r, _, fs in os.walk(os.path.join(wd, 'app/build/tmp/kotlin-classes')):
    cnt += sum(1 for f in fs if f.endswith('.class'))
lines.append(f'kotlin .class files (all debug + debugUnitTest dirs counted below per subdir)')
for sub in ('debug', 'debugUnitTest'):
    c = 0
    base = os.path.join(wd, f'app/build/tmp/kotlin-classes/{sub}')
    for r, _, fs in os.walk(base):
        c += sum(1 for f in fs if f.endswith('.class'))
    lines.append(f'{sub} kotlin .class files = {c}')
apk = 0
for base in (os.path.join(wd, 'app/build'), os.path.join(wd, 'build')):
    if os.path.isdir(base):
        for r, _, fs in os.walk(base):
            apk += sum(1 for f in fs if f.endswith(('.apk', '.aab')))
lines.append(f'APK/AAB in build dirs = {apk}')
open(sump, 'w').write('\n'.join(lines) + '\n')
print('\n'.join(lines))
