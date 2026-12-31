"""Secondary GBIF check sends only public Latin names, never app text or local IDs."""
from check_sources import *
from urllib.parse import quote

def lookup(article):
    name=article.get('scientificName','')
    if article['isArchived'] or not name or not re.fullmatch(r'[A-Za-z -]{4,90}',name):
        return None
    if any(api(e['sourceUrl']) for e in article.get('evidence',[]) if e['kind']=='TAXONOMY'):
        return None
    return 'https://api.gbif.org/v1/species/match?name='+quote(name)

def match(url):
    m,raw=fetch(url,100000)
    if raw:
        try:
            d=json.loads(raw)
            for k in ('usageKey','canonicalName','rank','status','matchType','confidence','kingdom','class'):
                if k in d: m[k]=d[k]
        except (ValueError,TypeError): m['error']='invalid'
    return m

if __name__=='__main__':
    run('names',filter(None,map(lookup,articles)),match,2,.6)
