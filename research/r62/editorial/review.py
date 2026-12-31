"""Reconcile evidence snapshots. Deliberately never promote an article or media license."""
from check_sources import articles, credits, photos, refs, out, api, assets
import csv, json, collections, re, hashlib
from urllib.parse import urlparse, parse_qs, unquote
from PIL import Image
from check_names import lookup

def read(name):
    lines=(out/(name+'.jsonl')).read_text().splitlines()
    result={r['url']:r for r in map(json.loads,lines)}
    assert len(result)==len(lines)
    return result

def write(name,items):
    with (out/(name+'.csv')).open('w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=list(items[0]),lineterminator='\n')
        writer.writeheader()
        writer.writerows(items)

def norm(s):
    return ' '.join((s or '').casefold().replace('ё','е').split())

def path(s):
    u=urlparse(s)
    if u.hostname != 'creativecommons.org' or u.query or u.fragment:
        return s
    return 'creativecommons.org'+re.sub(r'/deed\.[A-Za-z-]+$','',u.path.rstrip('/'))

def status(m):
    if not m: return 'NO_RESULT'
    if m.get('decision'): return m['decision']
    if m.get('exit'): return 'transport_error'
    if m.get('http')!='200': return 'http_'+str(m.get('http'))
    if m.get('error'): return 'invalid'
    return 'response'

def reconcile():
    names=read('names')
    accepted=read('accepted')
    corrections=[]
    evidence={**read('gbif'),**read('pages'),**read('commons')}
    media,rows,links=[],[],[]
    terms=collections.defaultdict(list)
    pixels={}
    for key,p in photos:
        url=p['sourceUrl']
        m=evidence.get(url,{})
        with Image.open(assets.parent/p['assetPath']) as im:
            im.load()
            px=hashlib.sha256(im.convert('RGB').tobytes()).hexdigest()
            size=im.size
        file=unquote(urlparse(p['originalUrl']).path.split('/')[-1]).replace('_',' ')
        declared=unquote(urlparse(url).path.split('/wiki/File:')[-1]).replace('_',' ')
        flags=[]
        if px in pixels: flags.append('pixel_duplicate:'+pixels[px])
        pixels[px]=key
        if status(m)!='response': flags.append(status(m))
        if path(p['licenseUrl']) not in {path(s) for s in m.get('terms',[])}: flags.append('verify_deed')
        if not m.get('name_seen'): flags.append('verify_subject')
        if not m.get('author_seen'): flags.append('verify_author')
        if not m.get('file_seen') and file!=declared: flags.append('verify_original')
        if key in {'fish-zander','insects-small-tortoiseshell','insects-german-wasp'}: flags.append('historic_quarantine')
        terms[key].extend(flags)
        media.append(dict(id=key,asset=p['assetPath'],width=size[0],height=size[1],pixel_sha256=px,
            source=url,declared=p['licenseUrl'],observed=' | '.join(m.get('terms',[])),
            page=status(m),flags=' | '.join(flags),rights='HOLD'))
    for i in articles:
        key=i['id']
        flags=[]
        ev=i.get('evidence',[])
        tax=[]; occ=[]
        for e in [dict(kind='PRIMARY',sourceUrl=i.get('sourceUrl')),*ev]:
            url=e.get('sourceUrl') or ''
            target=api(url) or url
            m=evidence.get(target,{})
            state=status(m)
            if state!='response': flags.append(e['kind']+'_'+state)
            literal=key in m.get('literal',[])
            links.append(dict(id=key,kind=e['kind'],url=url,checked=target,
                              result=state,at=m.get('at'),http=m.get('http'),literal=literal,
                              name=m.get('canonicalName'),count=m.get('count')))
            if e['kind']=='TAXONOMY': tax.append(m)
            if e['kind']=='RUSSIAN_OCCURRENCES': occ.append(m)
        sci=i.get('scientificName')
        matching=[t for t in tax if t.get('canonicalName')]
        t=matching[0] if matching else {}
        name='not_applicable'
        if tax:
            name='literal_only' if any(key in z.get('literal',[]) for z in tax) else 'no_name_match'
            if t:
                if str(t.get('key'))!=t['url'].split('/')[-1]: name='key_conflict'
                elif not sci: name='check_rank'
                elif norm(sci)!=norm(t['canonicalName']): name='name_conflict'
                elif t.get('rank')!='SPECIES' or t.get('taxonomicStatus')!='ACCEPTED': name='check_status'
                else: name='exact_name_only'
            if name!='exact_name_only': flags.append(name)
        elif not i['isArchived']: flags.append('non_taxonomic_scope')
        printed=re.search(r'учтено (\d+) запис',i['body'])
        count=occ[0].get('count') if occ else None
        if printed and count!=int(printed[1]): flags.append('refresh_count' if count is not None else 'count_unchecked')
        if occ and 'api.gbif.org/v1/occurrence/' not in occ[0].get('url',''):
            flags.append('regional_document_only')
        elif occ:
            if not count: flags.append('check_occurrence')
            q=parse_qs(urlparse(occ[0].get('url','')).query)
            if q.get('country')!=['RU'] or (t and q.get('taxon_key') not in ([str(t['key'])],[str(t.get('acceptedKey',t['key']))])): flags.append('check_scope')
        lookup_url=lookup(i)
        other=names.get(lookup_url,{})
        candidate=other or t
        if lookup_url:
            exact=(other.get('matchType')=='EXACT' and norm(other.get('canonicalName'))==norm(sci)
                   and other.get('status')=='ACCEPTED' and other.get('rank')=='SPECIES')
            if not exact: flags.append('check_secondary')
        kingdom={'PLANTS':'Plantae','FUNGI':'Fungi'}.get(i['category'],'Animalia')
        cl={'BIRDS':'Aves','MAMMALS':'Mammalia','INSECTS':'Insecta','ARACHNIDS':'Arachnida','AMPHIBIANS':'Amphibia'}.get(i['category'])
        if candidate.get('kingdom') and (candidate['kingdom']!=kingdom or (cl and cl!=candidate.get('class'))):
            flags.append('check_classification')
        if t.get('acceptedKey'):
            target='https://api.gbif.org/v1/species/'+str(t['acceptedKey'])
            alt=accepted.get(target,evidence.get(target,{}))
            corrections.append(dict(id=key,field='scientificName',bundled=sci,
                observed=alt.get('canonicalName'),url=target,as_of=alt.get('at'),
                decision='Сверить ранг и трактовку с профильным реестром. Не переименовывать автоматически.'))
        if 'refresh_count' in flags:
            corrections.append(dict(id=key,field='body',bundled=printed[1],observed=count,
                url=occ[0]['url'],as_of=occ[0]['at'],
                decision='Сохранить дату исходной выборки. Перед новой редакцией пересчитать вместе с месяцами и регионами.'))
        if key not in credits: flags.append('no_photo')
        if terms[key]: flags.append('media_check')
        if i['category'] in ('SAFETY','REGULATIONS','PLANTS','FUNGI'): flags.append('specialist')
        rows.append(dict(id=key,title=i['title'],category=i['category'],latin=sci,gbif=t.get('canonicalName'),
            gbif_key=t.get('key'),accepted_key=t.get('acceptedKey'),rank=t.get('rank'),status=t.get('taxonomicStatus'),name_result=name,
            bundled_count=printed[1] if printed else '',response_count=count,
            secondary=lookup_url,secondary_name=other.get('canonicalName'),secondary_match=other.get('matchType'),
            secondary_status=other.get('status'),secondary_key=other.get('usageKey'),
            flags=' | '.join(flags),disposition='ARCHIVE' if i['isArchived'] else 'HOLD'))
    write('CORRECTIONS',corrections)
    assert len(rows)==len(set(i['id'] for i in rows))==1000
    assert len(media)==633
    for name,items in [('CARDS',rows),('MEDIA',media),('CITATIONS',links)]: write(name,items)
    print(collections.Counter(i['name_result'] for i in rows))
    for items in [rows,media]:
        print(collections.Counter(f for i in items for f in i['flags'].split(' | ') if f))
    print(collections.Counter(i['result'] for i in links))
if __name__=='__main__': reconcile()
