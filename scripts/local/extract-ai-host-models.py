#!/usr/bin/env python3
"""Extract exact pure declarations from mixed Android files for the host test; no substitute engines."""
from pathlib import Path
import sys
root, out = map(Path, sys.argv[1:])
def between(file, start, end):
    s=(root/file).read_text(); assert s.count(start)==1 and s.count(end)==1, file
    a=s.index(start); b=s.index(end,a); return s[a:b].strip()
parts=['package ru.dikora.app.data.ai','import java.util.UUID','import java.text.SimpleDateFormat','import java.util.Date','import java.util.Locale']
parts += [between('AiContext.kt','data class AiLocalRecord(', '/** On-demand'), between('AiActionEngine.kt','enum class ActionDraftStatus','    fun toJson(): JSONObject')+'\n}', between('AiProviderArchitecture.kt','enum class AiProviderType','/**\n * Status of the AI provider subsystem.'), between('InternetSearchEngine.kt','data class ProductSearchResult(', 'data class RegulationSearchResult(')]
parts += [next(l for l in (root/'AiContext.kt').read_text().splitlines() if l.startswith('internal fun aiDate('))]
out.write_text('\n\n'.join(parts)+'\n')
