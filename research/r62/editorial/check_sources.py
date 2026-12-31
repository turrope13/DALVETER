"""One-off editorial QA, no app network. Run from repository root with --online."""
import concurrent.futures, hashlib, html, json, re, subprocess, sys, threading, time
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urlparse, parse_qs

assets = Path('app/src/main/assets/knowledge')
articles = json.loads((assets/'catalog-v1.json').read_bytes())['articles']
credits = json.loads((assets/'photo-credits.json').read_bytes())
refs = {e['sourceUrl'] for a in articles for e in a.get('evidence', [])}
refs.update(a['sourceUrl'] for a in articles if a.get('sourceUrl'))
photos = [(key,p) for key,v in credits.items() for p in [v,*v.get('gallery',[])]]
out = Path(__file__).parent
agent = 'DALVETER-EditorialReview/1.0 (https://github.com/turrope13/DALVETER)'
def api(url):
    m = re.fullmatch(r'https://(?:www.gbif.org/species|api.gbif.org/v1/species)/(\d+)',url)
    if m: return 'https://api.gbif.org/v1/species/'+m[1]
    if url.startswith(('https://www.gbif.org/occurrence/search?', 'https://api.gbif.org/v1/occurrence/search?')):
        q = url.split('?')[1]
        if 'limit=' not in q: q += '&limit=0'
        if parse_qs(q).get('limit') == ['0']:
            return 'https://api.gbif.org/v1/occurrence/search?'+q

def fetch(url, cap):
    p = subprocess.run(['curl','-s','--proto','=https','--max-time','12','--max-filesize',str(cap),
                        '-A',agent,'-w','\n%{http_code}',url],capture_output=True)
    raw,_,code = p.stdout.rpartition(b'\n')
    code=code.decode("ascii", "replace")
    info=dict(url=url,http=code,exit=p.returncode,at=datetime.now(timezone.utc).isoformat(timespec='seconds'))
    if p.returncode or code!='200': return info,b''
    info['digest']=hashlib.sha256(raw).hexdigest()
    return info,raw

def gbif(url):
    info,raw=fetch(url,200000)
    if raw:
        try:
            d=json.loads(raw)
            for k in ('key','canonicalName','rank','taxonomicStatus','acceptedKey','datasetKey','count','kingdom','class'):
                if k in d: info[k]=d[k]
        except (ValueError,TypeError): info['error']='invalid'
    return info

def run(name, urls, callback, workers, delay):
    if '--online' not in sys.argv: raise SystemExit('explicit --online required')
    path=out/(name+'.jsonl')
    done={json.loads(line)['url'] for line in path.read_text().splitlines()} if path.exists() else set()
    stop=threading.Event()
    lock=threading.Lock()
    def task(url):
        with lock:
            if stop.is_set(): return
            time.sleep(delay)
        info=callback(url)
        if info['http']=='429': stop.set()
        with write:
            f.write(json.dumps(info,ensure_ascii=False)+'\n')
            f.flush()
    write=threading.Lock()
    with path.open('a') as f, concurrent.futures.ThreadPoolExecutor(workers) as pool:
        list(pool.map(task,sorted(set(urls)-done)))
if __name__=='__main__':
    run('gbif',filter(None,map(api,refs)),gbif,4,.34)
