"""Conservative availability and literal match checks. No redirects, no page copies."""
from check_sources import *
from urllib.robotparser import RobotFileParser
from urllib.parse import unquote
from collections import defaultdict

def normalized(t):
    return ' '.join(html.unescape(t).lower().replace('ё','е').split())

def check_host(pair):
    host,urls=pair
    policy,robots=fetch('https://'+host+'/robots.txt',500000)
    bot=RobotFileParser()
    bot.parse(robots.decode(errors='replace').splitlines())
    blocked=policy['http'] not in ('200','404') or policy['exit']!=0
    for url in urls:
        record=dict(url=url,robots=policy['http'],at=policy['at'])
        delay=bot.crawl_delay(agent) or 1
        if blocked or not bot.can_fetch(agent,url) or delay>10:
            record['decision']='manual'
        else:
            time.sleep(max(delay,1))
            meta,raw=fetch(url,2000000)
            record.update(meta)
            if meta['http'] in ('403','429'): blocked=True
            if raw and not raw.startswith(b'%PDF'):
                s=raw.decode('cp1251' if b'windows-1251' in raw[:5000].lower() else 'utf8',errors='replace')
                text=normalized(re.sub('<[^>]+>',' ',s))
                if any(k in text for k in ('captcha','verify you are human','just a moment...')):
                    record['decision']='challenge'
                    blocked=True
                else:
                    record['literal']=[a['id'] for a in articles if
                        (a.get('sourceUrl')==url or any(e['sourceUrl']==url for e in a.get('evidence',[])))
                        and any(normalized(t) in text for t in (a.get('scientificName'),a['title']) if t)]
        with lock:
            f.write(json.dumps(record,ensure_ascii=False)+'\n')
            f.flush()

if __name__=='__main__' and '--online' in sys.argv:
    path=out/'pages.jsonl'
    done={json.loads(l)['url'] for l in path.read_text().splitlines()} if path.exists() else set()
    jobs=defaultdict(list)
    for url in sorted((refs|{p['sourceUrl'] for _,p in photos})-done):
        host=urlparse(url).hostname
        if not api(url) and url.startswith('https://') and host!='commons.wikimedia.org':
            jobs[host].append(url)
    lock=threading.Lock()
    with path.open('a') as f, concurrent.futures.ThreadPoolExecutor(4) as pool:
        list(pool.map(check_host,jobs.items()))
