#!/usr/bin/env python3
"""Extract exact Room model declarations for host compilation only; omit Room annotations.
Fail on missing or unexpected declaration boundaries. Not a replacement for Room tests.
"""
import re, sys
from pathlib import Path
source = Path(sys.argv[1]).read_text()
parts = ['package ru.dikora.app.data.journal', 'import java.util.UUID']
for name in ('OutingEntity', 'JournalEventEntity', 'JournalPhotoEntity'):
    found = re.findall(r'^data class ' + name + r'\(\n.*?^\)$', source, re.M | re.S)
    if len(found) != 1:
        raise ValueError(f'Cannot extract unique {name}')
    body = found[0].replace('@PrimaryKey ', '')
    if '@' in body:
        raise ValueError(f'Unexpected annotation in {name}')
    parts.append(body)
for name in ('OutingKind', 'OutingStatus', 'JournalEventType', 'HuntOutcome'):
    found = re.findall(r'^enum class ' + name + r'\(.*?^\}$', source, re.M | re.S)
    if len(found) != 1:
        raise ValueError(f'Cannot extract unique {name}')
    parts.append(found[0])
Path(sys.argv[2]).write_text('\n\n'.join(parts) + '\n')
