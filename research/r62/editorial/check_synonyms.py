"""Resolve only the accepted keys explicitly supplied by GBIF."""
from check_sources import *

def targets():
    species={r['key']:r for r in map(json.loads,(out/'gbif.jsonl').read_text().splitlines()) if r.get('key')}
    return ['https://api.gbif.org/v1/species/'+str(k) for k in {t.get('acceptedKey') for t in species.values()}
            if type(k) is int and k not in species]
if __name__=='__main__':
    run('accepted',targets(),gbif,2,.6)
