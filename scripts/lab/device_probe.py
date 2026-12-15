#!/usr/bin/env python3
"""Bounded UIAutomator probe for disposable DALVETER test devices.
Uses stable Compose resource IDs; never falls back to coordinates guessed from labels.
Does not install, reset, enter data, or invoke external services.
"""
import argparse
import re
import subprocess
import time
import uuid
import xml.etree.ElementTree as ET

BOUNDS = re.compile(r'^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$')
TAG = re.compile(r'^dv_[a-z0-9_]+$')


def center(bounds, size):
    m = BOUNDS.fullmatch(bounds or '')
    if not m:
        return None
    x1, y1, x2, y2 = map(int, m.groups())
    x1, y1 = max(0, x1), max(0, y1)
    x2, y2 = min(x2, size[0]), min(y2, size[1])
    return ((x1+x2)//2, (y1+y2)//2) if x2 > x1 and y2 > y1 else None


def locate(xml, tag, size, package='ru.dikora.app'):
    if not TAG.fullmatch(tag):
        raise ValueError('Invalid test tag')
    if len(xml) > 4_000_000 or '<!DOCTYPE' in xml.upper() or '<!ENTITY' in xml.upper():
        raise ValueError('Unsafe or oversized UI XML')
    matches = []
    for node in ET.fromstring(xml).iter('node'):
        a = node.attrib
        if a.get('package') != package or a.get('resource-id') not in (tag, package+':id/'+tag):
            continue
        point = center(a.get('bounds'), size)
        if point and a.get('enabled') == 'true':
            matches.append(point)
    if len(matches) > 1:
        raise ValueError('Ambiguous enabled test tag: '+tag)
    return matches[0] if matches else None


def find_with_scroll(snapshot, swipe, tag, size, direction, attempts):
    if direction not in ('up','down','left','right') or not 0 <= attempts <= 8:
        raise ValueError('Invalid scroll parameters')
    for i in range(attempts+1):
        point = locate(snapshot(), tag, size)
        if point is not None:
            return point
        if i < attempts:
            swipe(direction)
    raise LookupError('Test tag not visible: '+tag)


class Adb:
    def __init__(self, serial):
        if not re.fullmatch(r'emulator-\d+', serial):
            raise ValueError('Only an explicitly selected emulator is supported')
        self.serial = serial
    def run(self, *args, timeout=20):
        return subprocess.run(['adb','-s',self.serial,*args], check=True, capture_output=True, text=True, timeout=timeout).stdout.strip()
    def ready(self, seconds=90):
        end = time.monotonic()+seconds
        while time.monotonic() < end:
            try:
                if (self.run('get-state',timeout=5)=='device' and
                    self.run('shell','getprop','sys.boot_completed',timeout=5)=='1' and
                    'package:' in self.run('shell','pm','path','android',timeout=5)):
                    return
            except (subprocess.SubprocessError, OSError):
                pass
            time.sleep(2)
        raise TimeoutError('ADB or Android package manager not ready')
    def dump(self):
        remote='/data/local/tmp/dv-ui-'+uuid.uuid4().hex+'.xml'
        try:
            self.run('shell','uiautomator','dump',remote,timeout=25)
            return self.run('shell','cat',remote)
        finally:
            try: self.run('shell','rm','-f',remote,timeout=5)
            except (subprocess.SubprocessError,OSError): pass
    def size(self):
        sizes=re.findall(r'(?:Physical|Override) size: (\d+)x(\d+)',self.run('shell','wm','size'))
        if not sizes: raise ValueError('Display size unavailable')
        return tuple(map(int,sizes[-1]))
    def swipe(self,direction,size,region):
        x1,y1,x2,y2=region
        w,h=size
        if not (0 <= x1 < x2 <= w and 0 <= y1 < y2 <= h and x2-x1 >= 30 and y2-y1 >= 30):
            raise ValueError('Scroll region outside display')
        mx,my=(x1+x2)//2,(y1+y2)//2
        a,b,c,d=x1+(x2-x1)//5,y1+(y2-y1)//5,x2-(x2-x1)//5,y2-(y2-y1)//5
        coords={'up':(mx,d,mx,b),'down':(mx,b,mx,d),'left':(c,my,a,my),'right':(a,my,c,my)}[direction]
        self.run('shell','input','swipe',*map(str,coords),'400')
        time.sleep(0.35)


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--serial',required=True)
    p.add_argument('--tag',required=True)
    p.add_argument('--direction',choices=('up','down','left','right'),default='up')
    p.add_argument('--attempts',type=int,default=0)
    p.add_argument('--region',type=int,nargs=4,help='Explicit scrollable viewport, in pixels')
    a=p.parse_args()
    if not TAG.fullmatch(a.tag) or not 0 <= a.attempts <= 8 or (a.attempts and not a.region):
        p.error('Invalid tag or scroll configuration')
    dev=Adb(a.serial);dev.ready();size=dev.size()
    point=find_with_scroll(dev.dump,lambda d: dev.swipe(d,size,a.region),a.tag,size,a.direction,a.attempts)
    print(f'VISIBLE {a.tag}: {point[0]},{point[1]}')

if __name__=='__main__': main()
