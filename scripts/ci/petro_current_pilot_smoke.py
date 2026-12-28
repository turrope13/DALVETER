#!/usr/bin/env python3
"""Fresh disposable API35 emulator only. No personal data, no raw UI/log output."""
import re, subprocess as sp, time, xml.etree.ElementTree as ET
P='ru.dikora.app.acceptancepilot'; C=P+'/ru.dikora.app.MainActivity'; F='/data/local/tmp/dv-smoke.xml'
DOCK={'Главная','Карта','Выезд','Инструменты','Ещё'}
HOME=DOCK|{'Погода','Начать выезд','Сообщество'}
EXPECTED=['guest_home','restart_home','weather','community','outing','planner','tools','compass','more','knowledge','profile','return_home']
def adb(*a):
    p=sp.run(['adb',*a],capture_output=True,timeout=25)
    if p.returncode: raise RuntimeError('adb_failed')
    return p.stdout

def tree():
    adb('shell','uiautomator','dump',F)
    data=adb('exec-out','cat',F)
    assert 0<len(data)<=2_000_000 and b'<!DOCTYPE' not in data.upper() and b'<!ENTITY' not in data.upper()
    r=ET.fromstring(data);assert r.tag=='hierarchy'
    return r

def names(n):
    out=set()
    for k in ('text','content-desc'):
        v=n.get(k,'').strip()
        if v:
            out.add(v)
            # Compose merged label/description keeps exact complete label segments.
            out.update(z.strip() for z in re.split(r'\n|,\s+',v) if z.strip())
    return out

def labels(r):return set().union(*(names(n) for n in r.iter('node') if n.get('package')==P))
def wait(required,seconds=28):
    end=time.monotonic()+seconds
    while time.monotonic()<end:
        try:
            r=tree()
            if set(required)<=labels(r):return r
        except (RuntimeError,ET.ParseError,sp.TimeoutExpired):pass
        time.sleep(.4)
    raise RuntimeError('destination_missing')

def tap(label,scroll=False):
    end=time.monotonic()+28;swipes=0
    while time.monotonic()<end:
        try:r=tree()
        except (RuntimeError,ET.ParseError,sp.TimeoutExpired):continue
        parents={c:p for p in r.iter() for c in p};points=set()
        for n in r.iter('node'):
            if n.get('package')!=P or label not in names(n):continue
            q=n
            while q is not None and q.get('package')==P and q.get('clickable')!='true':q=parents.get(q)
            if q is None or q.get('package')!=P or q.get('enabled')!='true':continue
            m=re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]',q.get('bounds',''))
            if m:
                x,y,X,Y=map(int,m.groups())
                if 0<=x<X<=1080 and 0<=y<Y<=2400:points.add(((x+X)//2,(y+Y)//2))
        if len(points)==1:
            x,y=next(iter(points));adb('shell','input','tap',str(x),str(y));return
        if len(points)>1:raise RuntimeError('ambiguous_action')
        if scroll and swipes<5:
            adb('shell','input','swipe','540','1750','540','650','400');swipes+=1
        time.sleep(.4)
    raise RuntimeError('action_missing')
def back():adb('shell','input','keyevent','4')
def launch():adb('shell','am','start','-W','-n',C)
def default_network(value):
    if len(value)>2_000_000:return 'unavailable'
    found=re.findall(rb'(?m)^\s*Active default network: (none|[0-9]{1,10})\s*$',value)
    if len(found)!=1:return 'unavailable'
    return 'none' if found[0]==b'none' else 'active'
def offline():
    assert adb('shell','settings','get','global','wifi_on').strip()==b'0'
    assert adb('shell','settings','get','global','mobile_data').strip()==b'0'
    assert adb('shell','cmd','connectivity','airplane-mode').strip()==b'enabled'
    assert default_network(adb('shell','dumpsys','connectivity'))=='none'
seen=[]
def ok(stage,required):
    wait(required);assert adb('shell','pidof',P).strip();offline()
    assert stage==EXPECTED[len(seen)];seen.append(stage);print('PILOT_SMOKE_OK stage='+stage,flush=True)
def error_kind(e):
    if isinstance(e,AssertionError):return 'assertion'
    if isinstance(e,sp.TimeoutExpired):return 'timeout'
    if isinstance(e,ET.ParseError):return 'xml_parse'
    if isinstance(e,RuntimeError) and str(e) in {'adb_failed','destination_missing','ambiguous_action','action_missing','preflight_predicate'}:return str(e)
    return 'other'
def preflight():
    # Keep every original predicate. Report bounded observation categories only.
    checks=[('sdk',('shell','getprop','ro.build.version.sdk'),lambda v:v==b'35'),
            ('abi',('shell','getprop','ro.product.cpu.abi'),lambda v:b'x86_64' in v),
            ('size',('shell','wm','size'),lambda v:v.endswith(b'1080x2400')),
            ('density',('shell','wm','density'),lambda v:v.endswith(b'440')),
            ('wifi',('shell','settings','get','global','wifi_on'),lambda v:v==b'0'),
            ('mobile_data',('shell','settings','get','global','mobile_data'),lambda v:v==b'0'),
            ('airplane',('shell','cmd','connectivity','airplane-mode'),lambda v:v==b'enabled'),
            ('default_network',('shell','dumpsys','connectivity'),lambda v:default_network(v)=='none')]
    results=[]
    for key,args,predicate in checks:
        try:
            value=adb(*args).strip();matched=bool(predicate(value));kind='observed'
            state={b'0':'zero',b'1':'one',b'null':'null',b'':'empty'}.get(value,'other') if key in {'wifi','mobile_data'} else 'not_radio'
            if key=='airplane':state={b'enabled':'enabled',b'disabled':'disabled'}.get(value,'other')
            if key=='default_network':state=default_network(value)
        except Exception as e:
            matched=False;kind=error_kind(e);state='unavailable'
        results.append(matched)
        print(f'PILOT_SMOKE_PREFLIGHT check={key} matched={int(matched)} kind={kind} state={state}',flush=True)
    if not all(results):raise RuntimeError('preflight_predicate')
    try:adb('logcat','-c')
    except Exception as e:
        print('PILOT_SMOKE_PREFLIGHT check=logcat_clear matched=0 kind='+error_kind(e)+' state=not_radio',flush=True);raise
    print('PILOT_SMOKE_PREFLIGHT check=logcat_clear matched=1 kind=observed state=not_radio',flush=True)
    print('PILOT_SMOKE_PREFLIGHT_COMPLETE exact=9 matched=9',flush=True)
stage='preflight'
try:
    preflight()
    stage='welcome';launch();wait({'Продолжить как гость'},60);tap('Продолжить как гость');ok('guest_home',HOME)
    stage='restart';adb('shell','am','force-stop',P);launch();ok('restart_home',HOME)
    stage='weather';tap('Погода');ok('weather',{'Сейчас','Прогноз'});back();wait(HOME)
    stage='community';tap('Сообщество');ok('community',{'Сообщество','Обзор'});back();wait(HOME)
    stage='outing';tap('Выезд');ok('outing',{'Запланированные','Активный','История'});tap('Мои планы',True);ok('planner',{'План','Мои путешествия'});back();wait({'Запланированные','Активный','История'})
    stage='tools';tap('Инструменты');ok('tools',{'Полевой набор','Компас','Высота'});tap('Компас');ok('compass',{'Компас','Направление'});back();wait({'Полевой набор','Компас'})
    stage='more';tap('Ещё');ok('more',{'Ещё','Виды активности','Знания и поиск'});tap('Справочник',True);ok('knowledge',{'Энциклопедия'});back();wait(DOCK)
    stage='profile';tap('Личный профиль',True);ok('profile',{'Профиль','Внешний вид'});back();wait(DOCK)
    stage='return';tap('Главная');ok('return_home',HOME)
    stage='crash';crash=adb('logcat','-d','-b','crash','-t','300');assert P.encode() not in crash
    events=adb('logcat','-d','-b','events','-t','1500')
    assert not any(P.encode() in line and (b'am_crash' in line or b'am_anr' in line) for line in events.splitlines())
    assert seen==EXPECTED and len(set(seen))==12
    print('PILOT_SMOKE_ACCEPTED exact=12 crash=0 anr=0 offline_radios=1 airplane=1 default_network_none=1 synthetic=1 physical=0 no_restore=1 no_real_data=1',flush=True)
except Exception as e:
    print('PILOT_SMOKE_HELD stage='+stage+' kind='+error_kind(e),flush=True);raise SystemExit(1)
finally:
    try:adb('shell','rm','-f',F)
    except Exception:pass
