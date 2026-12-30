import io
import sqlite3
import tempfile
import unittest
from pathlib import Path
from unittest.mock import Mock
from urllib.error import HTTPError

from datahub.collector import collect, fetch, LIMIT

URL = 'https://example.invalid/items'
ITEM = b'[{"id":1,"value":"a"}]'


def pdf():
    body = b'BT /F1 14 Tf 40 100 Td (Test) Tj ET'
    objects = [b'/Type /Catalog /Pages 2 0 R', b'/Type /Pages /Kids [3 0 R] /Count 1',
               b'/Type /Page /Parent 2 0 R /MediaBox [0 0 300 300] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >>',
               b'/Length %d >>\nstream\n%s\nendstream' % (len(body), body),
               b'/Type /Font /Subtype /Type1 /BaseFont /Helvetica']
    data = b'%PDF-1.4\n'
    offsets = b'0000000000 65535 f \n'
    for i, obj in enumerate(objects, 1):
        offsets += b'%010d 00000 n \n' % len(data)
        data += b'%d 0 obj << %s\nendobj\n' % (i, obj if i == 4 else obj + b' >>')
    return data + b'xref\n0 6\n' + offsets + b'trailer << /Root 1 0 R /Size 6 >>\nstartxref\n%d\n%%%%EOF' % len(data)


class CollectorTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def put(self, data, fmt='json'):
        return collect(self.root, fmt, URL, fmt, data)

    def test_formats(self):
        for fmt, data in [('csv', b'id,value\n1,a'), ('json', ITEM),
                          ('xml', b'<records><record><id>1</id><value>a</value></record></records>'),
                          ('html', b'<table><tr><th>id</th><th>value</th></tr><tr><td>1</td><td>a</td></tr></table>'),
                          ('pdf', pdf())]:
            with self.subTest(fmt=fmt):
                self.assertEqual('updated', self.put(data, fmt)['status'])

    def test_baseline(self):
        initial = self.put(ITEM)
        duplicate = self.put(ITEM[:-1] + b',' + ITEM[1:])
        self.assertEqual('unchanged', duplicate['status'])
        self.assertEqual(['1'], duplicate['changes']['duplicates'])
        self.assertEqual('incomplete', self.put(ITEM[:-1] + b',' + ITEM[1:].replace(b'"a"', b'"b"'))['status'])
        self.assertEqual(['1'], self.put(b'[]')['changes']['missing'])
        self.assertEqual('format_changed', self.put(ITEM.replace(b'value', b'other'))['status'])
        self.assertEqual('too_large', self.put(b'x' * (LIMIT + 1))['status'])
        new = self.put(ITEM.replace(b'"a"', b'"b"'))
        self.assertEqual(['1'], new['changes']['replaced'])
        self.assertEqual(duplicate['sha256'], new['previous'])
        db = sqlite3.connect(self.root / 'collector.sqlite3')
        self.addCleanup(db.close)
        self.assertEqual(7, db.execute('SELECT count(*) FROM journal').fetchone()[0])
        self.assertEqual(ITEM, db.execute('SELECT payload FROM snapshots WHERE sha=?',
                                        (initial['sha256'],)).fetchone()[0])

    def test_reject(self):
        self.assertEqual("incomplete", self.put(b'[{"id":1,"value":null}]')["status"])
        self.assertEqual('format_changed', self.put(b'<!DOCTYPE records><records/>', 'xml')['status'])
        self.assertEqual('incomplete', self.put(b'id,value\n1', 'csv')['status'])
        self.assertEqual('format_changed', self.put(b'{')['status'])

    def test_http(self):
        client, sleep = Mock(), Mock()
        response = io.BytesIO(ITEM)
        response.status = 200
        response.headers = {'ETag': '"one"', 'Last-Modified': 'date'}
        client.open.side_effect = [TimeoutError(), response, HTTPError(URL, 304, '', {}, None),
                                   HTTPError(URL, 403, '', {}, None)]

        def run(allowed):
            return fetch(self.root, 'test', allowed, opener=client, sleep=sleep)

        with self.assertRaises(PermissionError):
            run({})
        client.open.assert_not_called()
        allowed = {'test': (URL, 'json')}
        self.assertEqual(2, run(allowed)['attempts'])
        self.assertGreaterEqual(sleep.call_count, 2)
        self.assertEqual('unchanged', run(allowed)['status'])
        headers = client.open.call_args.args[0].headers
        self.assertEqual('"one"', headers['If-none-match'])
        self.assertEqual('date', headers['If-modified-since'])
        self.assertEqual('unavailable', run(allowed)['status'])
        self.assertEqual('unchanged', collect(self.root, 'test', URL, 'json', ITEM)['status'])
