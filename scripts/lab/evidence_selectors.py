#!/usr/bin/env python3
"""Read-only UIAutomator evidence analysis, not a device test or a pass verdict."""
import argparse
import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path
from device_probe import center, TAG

PKG = 'ru.dikora.app'


def parse(xml):
    if len(xml) > 4_000_000 or '<!DOCTYPE' in xml.upper() or '<!ENTITY' in xml.upper():
        raise ValueError('Unsafe or oversized XML')
    return ET.fromstring(xml)


def select(xml, *, size, tag=None, literal=None, pattern=None):
    """Explicit selectors; punctuation in literal text is never interpreted as regex."""
    if sum(x is not None for x in (tag, literal, pattern)) != 1:
        raise ValueError('Specify exactly one selector')
    if tag is not None and not TAG.fullmatch(tag):
        raise ValueError('Invalid resource ID')
    if literal is not None and not literal.strip():
        raise ValueError('Empty literal')
    regex = re.compile(pattern) if pattern is not None else None
    if len(size) != 2 or any(type(x) is not int or x <= 0 for x in size):
        raise ValueError('Invalid display dimensions')
    tree = parse(xml)
    hits = []
    for node in tree.iter('node'):
        a = node.attrib
        if a.get('package') != PKG or a.get('enabled') != 'true':
            continue
        values = tuple(a.get(k, '') for k in ('text', 'content-desc'))
        matched = (a.get('resource-id') in (tag, PKG + ':id/' + tag) if tag is not None
                   else literal in values if literal is not None
                   else any(regex.fullmatch(v) for v in values if v))
        if matched and (point := center(a.get('bounds'), size)) is not None:
            hits.append({'class': a.get('class'), 'point': point, 'bounds': a.get('bounds')})
    return {'status': 'VISIBLE' if len(hits)==1 else 'AMBIGUOUS' if hits else 'NOT_VISIBLE',
            'matches': hits, 'device_test_passed': False}


def scroll_candidates(xml, size):
    result=[]
    for n in parse(xml).iter('node'):
        a=n.attrib
        if a.get('package') != PKG or a.get('scrollable') != 'true' or a.get('enabled') != 'true':
            continue
        if center(a.get('bounds'),size) is None:
            continue
        cls=a.get('class','')
        direction='horizontal' if cls.endswith('HorizontalScrollView') else 'vertical' if cls.endswith('ScrollView') else 'unknown'
        result.append({'axis':direction,'bounds':a.get('bounds'),'resource_id':a.get('resource-id','')})
    return result


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('xml',type=Path);p.add_argument('--size',nargs=2,type=int,required=True)
    g=p.add_mutually_exclusive_group(required=True);g.add_argument('--tag');g.add_argument('--literal');g.add_argument('--pattern')
    a=p.parse_args()
    if a.xml.stat().st_size>4_000_000: p.error('XML exceeds size limit')
    xml=a.xml.read_text(); r=select(xml,size=a.size,tag=a.tag,literal=a.literal,pattern=a.pattern)
    r['scroll_candidates']=scroll_candidates(xml,a.size)
    print(json.dumps(r,ensure_ascii=False,indent=2))

if __name__=='__main__': main()
