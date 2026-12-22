#!/usr/bin/env python3
"""Этап 003 §2 — аудит параллельных разработок DALVETER (v2, группировка по пространствам).

Пространства: BRANCH (petro/development/validation/arena/dot), PR (drive-bundle/pull),
ARCHIVE (drive-bundle/archive — сводка, не таблица на 900 строк), OTHER.
Фактическое содержимое: is-ancestor, rev-list count, diff --stat, темы по путям.
Выход: research/PARALLEL_DEV_REGISTRY.md + .json. PR/ветки не закрываются и не удаляются.
"""
import subprocess, json, re, sys, time

CLONE = '/home/user/dalveter'
BASE = 'f8dc7d312d63ab0385e71ed73fb45a1ba7d06940'
OUT_MD = '/home/user/dalveter/research/PARALLEL_DEV_REGISTRY.md'
OUT_JSON = '/home/user/dalveter/research/PARALLEL_DEV_REGISTRY.json'
DATE_CUT = '2026-12-16'
CAPS = {'BRANCH': 80, 'PR': 20, 'ARCHIVE': 12, 'OTHER': 10}

THEMES = [
    (r'weather|forecast|pressure|meteor', 'WEATHER'),
    (r'journal|outing|diary', 'JOURNAL/DATA'),
    (r'map|place|search|basemap|catalog', 'MAPS'),
    (r'gpx|route|track|nav|compass|geodes', 'MAPS/GPS'),
    (r'backup|restore|recovery|atomic|migration', 'DATA PROTECTION'),
    (r'planner|gear|checklist|equipment', 'OUTDOOR/PLANNING'),
    (r'qwen|llm|model|local.?ai|inference|token|native.?ai', 'LOCAL AI'),
    (r'\bui\b|screen|theme|design|compose|icon|anim|typography|color', 'DESIGN/UI'),
    (r'encycloped|knowledge|article|reference|astronom', 'KNOWLEDGE'),
    (r'fish|hunt|mushroom|tour|survival|field', 'OUTDOOR'),
    (r'permission|foreground|background|battery|energy', 'PLATFORM'),
    (r'security|provenance|sandbox|permission.?grant', 'SECURITY'),
    (r'depend|gradle|ci|workflow|lint|detekt|ksp', 'BUILD/QA'),
]

def git(args, t=60):
    try:
        return subprocess.run(['git', '-C', CLONE] + args, capture_output=True, text=True, timeout=t).stdout
    except Exception:
        return ''

def refs_from(pattern):
    out = []
    for line in git(['for-each-ref',
                     '--format=%(refname:short)|%(objectname)|%(committerdate:short)|%(subject)',
                     pattern], t=120).splitlines():
        p = line.split('|', 3)
        if len(p) == 4:
            if p[0].startswith('origin/'):
                p[0] = p[0][7:]
            out.append(p)
    return out

def namespace(ref):
    if ref.startswith('drive-bundle/archive/'):
        return 'ARCHIVE'
    if ref.startswith('drive-bundle/pull/'):
        return 'PR'
    if ref.startswith(('petro/', 'development/', 'validation/', 'arena/', 'dot/')):
        return 'BRANCH'
    return 'OTHER'

def main():
    t0 = time.time()
    seen, all_refs = set(), []
    for r in refs_from('refs/remotes/origin/') + refs_from('refs/heads/') + refs_from('refs/drive-bundle/'):
        if r[1] not in seen:
            seen.add(r[1]); all_refs.append(r)
    recent = [r for r in all_refs if r[2] >= DATE_CUT and r[1] != BASE]
    print(f'refs={len(all_refs)} recent={len(recent)}')

    by_ns = {k: [] for k in CAPS}
    for name, sha, date, subj in recent:
        ns = namespace(name)
        anc = subprocess.run(['git', '-C', CLONE, 'merge-base', '--is-ancestor', sha, BASE],
                             capture_output=True).returncode == 0
        try:
            cnt = int((git(['rev-list', '--count', f'{BASE}..{sha}'], t=40) or '0').strip() or 0)
        except Exception:
            cnt = -1
        by_ns[ns].append({'ref': name, 'sha': sha[:12], 'full_sha': sha, 'date': date,
                          'subject': subj[:130], 'integrated_into_base': anc,
                          'commits_not_in_base': cnt})

    counts = {}
    for ns, items in by_ns.items():
        counts[ns] = {'total': len(items),
                      'integrated': sum(1 for i in items if i['integrated_into_base']),
                      'unique': sum(1 for i in items if not i['integrated_into_base'] and i['commits_not_in_base'] > 0)}
        print(ns, counts[ns])

    # diffstat для уникальных в пределах капов (сортировка: свежие сверху)
    analyzed = {}
    for ns, items in by_ns.items():
        uniq = [i for i in items if not i['integrated_into_base'] and i['commits_not_in_base'] > 0]
        uniq.sort(key=lambda r: (r['date'], r['commits_not_in_base']), reverse=True)
        if ns == 'ARCHIVE':
            uniq.sort(key=lambda r: r['commits_not_in_base'], reverse=True)
        take = uniq[:CAPS[ns]]
        for r in take:
            stat = git(['diff', '--stat', f'{BASE}...{r["full_sha"]}'], t=90)
            lines = [l for l in stat.splitlines() if l.strip()]
            r['diffstat'] = lines[-1].strip()[:170] if lines else ''
            files = re.findall(r'\|\s+(\S+)', '\n'.join(lines[:-1]))
            r['paths_sample'] = files[:8]
            blob = (' '.join(files) + ' ' + r['subject']).lower()
            r['themes'] = sorted({t for pat, t in THEMES if re.search(pat, blob)}) or ['OTHER']
        analyzed[ns] = take
        print(f'{ns}: diffstat {len(take)}/{len(uniq)}')

    payload = {
        'base': BASE, 'generated_utc': time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime()),
        'date_cut': DATE_CUT, 'refs_total': len(all_refs), 'counts': counts,
        'analyzed': analyzed,
        'unique_total': sum(c['unique'] for c in counts.values()),
        'integrated_total': sum(c['integrated'] for c in counts.values()),
    }
    json.dump(payload, open(OUT_JSON, 'w'), indent=1, ensure_ascii=False)

    L = ['# Реестр параллельных разработок DALVETER (ЭТАП 003 §2, v2)', '']
    L.append(f'- База: `{BASE}` (f8dc). Окно: коммиты ≥ {DATE_CUT}. Сгенерировано: {payload["generated_utc"]}.')
    L.append(f'- Всего ref-ов: {len(all_refs)}; **интегрировано в базу: {payload["integrated_total"]}**; '
             f'**уникальных не в базе: {payload["unique_total"]}**.')
    L.append('- Проверялось содержимое (is-ancestor / rev-list / diff --stat), а не названия. '
             'PR и ветки НЕ закрываются и НЕ удаляются.')
    L.append('- Diffstat-кап: ' + ', '.join(f'{k}≤{v}' for k, v in CAPS.items()) + '.\n')

    titles = {'BRANCH': 'A. Ветки разработчиков (petro/development/validation/arena)',
              'PR': 'B. PR- heads (drive-bundle/pull)',
              'ARCHIVE': 'C. Архивы drive-bundle (сводка, топ по объёму)',
              'OTHER': 'D. Прочие ref-ы'}
    for ns in ['BRANCH', 'PR', 'ARCHIVE', 'OTHER']:
        take = analyzed.get(ns, [])
        c = counts[ns]
        L.append(f'## {titles[ns]}')
        L.append(f'_уникальных: {c["unique"]}, в базу интегрировано: {c["integrated"]}, в таблице: {len(take)}_\n')
        if not take:
            L.append('_нет уникальных в окне аудита._\n'); continue
        L.append('| Дата | Ref | +commits | Темы | Diffstat | Субъект |')
        L.append('|---|---|---|---|---|---|')
        for r in take:
            L.append(f"| {r['date']} | `{r['ref']}` ({r['sha']}) | +{r['commits_not_in_base']} | "
                     f"{', '.join(r['themes'])} | {r['diffstat']} | {r['subject'][:70]} |")
        L.append('')

    # Интегрированные (сводка по пространствам)
    L.append('## E. Интегрировано в базу f8dc (не дублировать)')
    for ns in ['BRANCH', 'PR', 'ARCHIVE']:
        integ = [i for i in by_ns[ns] if i['integrated_into_base']]
        if integ:
            L.append(f'- **{ns}**: {len(integ)} ref-ов; примеры: '
                     + ', '.join(f"`{i['ref']}`" for i in integ[:6]))
    open(OUT_MD, 'w').write('\n'.join(L) + '\n')
    print(f'done {time.time()-t0:.0f}s → {OUT_MD}')

if __name__ == '__main__':
    sys.exit(main())
