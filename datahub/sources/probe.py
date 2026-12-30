"""One anonymous HEAD per curated public URL. No redirects, retries or body."""
import csv
import datetime
import subprocess
from pathlib import Path

HERE = Path(__file__).resolve().parent
# Static targets only. Never fetch URLs from imported records.
TARGETS = {
    'law': ('legislation', '*', 'https://www.pravo.gov.ru/'),
    'acts': ('publications', '*', 'https://publication.pravo.gov.ru/'),
    'justice': ('faq', '*', 'https://minjust.gov.ru/ru/appeals/faq/605/'),
    'fish': ('basin_rules', '*', 'https://fish.gov.ru/otraslevaya-deyatelnost/organizacziya-rybolovstva/pravila-rybolovstva/'),
    'tomsk': ('open_data', 'RU-TOM', 'https://krh.tomsk.gov.ru/opendata/7017069388-GORF32'),
    'fns': ('organization_check', '*', 'https://www.nalog.gov.ru/donline/'),
    'mnr': ('environment', '*', 'https://www.mnr.gov.ru/'),
    'dor': ('hunting_fishing', 'RU-TOM', 'https://dor.tomsk.gov.ru/'),
    'ojm': ('bioresources', 'RU-TA', 'https://ojm.tatarstan.ru/'),
    'mep': ('environment', 'RU-MOS', 'https://mep.mosreg.ru/'),
    'ozm': ('wildlife', 'RU-IRK', 'https://irkobl.ru/sites/ozm/'),
    'nso': ('protected_areas', 'RU-NVS', 'https://maps.nso.ru/arcgis2/rest/services/OMS/Oopt/MapServer'),
    'kurgan': ('news', 'RU-KGN', 'https://animals.kurganobl.ru/about/news/13896/'),
    'ivanovo': ('news', 'RU-IVA', 'https://eco.ivanovoobl.ru/news/?id=124583&type=news'),
    'baltic': ('fishing_office', 'RU-KGD', 'https://fish.gov.ru/territorial_adm/zapadno-baltijskoe/'),
    'northeast': ('fishing_office', 'RU-CHU', 'https://fish.gov.ru/territorial_adm/severo-vostochnoe/'),
}
FIELDS = 'id type scope url format cadence terms stable_api checked_utc adapter transport proposed_hours'.split()
HOURS = dict(law=12, acts=6, justice=168, fish=12, tomsk=168, fns=720,
             mnr=24, dor=6, ojm=6, mep=24, ozm=12, nso=720, kurgan=6,
             ivanovo=6, baltic=12, northeast=12)


def inspect(url):
    result = subprocess.run(['curl', '-q', '--head', '--silent', '--max-time', '9',
                             '--proto', '=https', '--output', '/dev/null', '--write-out',
                             '%{response_code} %{content_type}', url],
                            capture_output=True, text=True)
    if result.returncode:
        return f'curl_{result.returncode}', 'unknown'
    status, _, mime = result.stdout.partition(' ')
    return 'HTTP_' + status, (mime.split(';')[0] or 'unknown') if status == '200' else 'unknown'


if __name__ == '__main__':
    import sys
    writer = csv.writer(sys.stdout, lineterminator='\n')
    writer.writerow(FIELDS)
    for key, (kind, scope, url) in TARGETS.items():
        status, mime = inspect(url)
        day = datetime.datetime.now(datetime.timezone.utc).date()
        writer.writerow([key, kind, scope, url, mime, 'unknown', 'manual_link_only',
                         'unconfirmed', day, 'editorial.' + key, status, HOURS[key]])
