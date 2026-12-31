"""Public Commons description pages only. Discard page contents after extraction."""
from check_sources import *
from urllib.parse import unquote
def clean(s):
    return ' '.join(unquote(html.unescape(s)).replace('_',' ').lower().split())
def media(url):
    info,raw=fetch(url,1000000)
    if not raw: return info
    body=html.unescape(raw.decode(errors='replace')).split('id="footer"')[0]
    info['terms']=sorted(set(re.findall(r'licensetpl_link"[^>]*>\s*(https?://[^<\s]+)',body)))
    info['licenses']=sorted(set(re.findall(r'licensetpl_short"[^>]*>\s*([^<]{1,60})<',body)))
    normalized=clean(re.sub('<[^>]*>', ' ',body))
    for key,p in photos:
        if p['sourceUrl']!=url: continue
        sci=next(a.get('scientificName') for a in articles if a['id']==key)
        info['name_seen']=bool(sci and clean(sci) in normalized)
        info['author_seen']=bool(p.get('author') and clean(p['author']) in normalized)
        info['file_seen']=clean(p['originalUrl'].split('/')[-1]) in clean(body)
    return info
if __name__=='__main__':
    run('commons',[p['sourceUrl'] for _,p in photos if p['sourceUrl'].startswith(('https://commons.wikimedia.org/?curid=', 'https://commons.wikimedia.org/wiki/File:', 'https://commons.wikimedia.org/wiki/File%3A'))],media,2,.75)
