"""Recompute R59 image receipt metrics offline from legally obtained original files.

Run with a directory containing files named by originalSHA256 (without suffix).
No network requests. Comparison indicates visual similarity, not species identity.
"""
import argparse
import csv
import hashlib
from pathlib import Path
from PIL import Image, ImageChops, ImageOps, ImageStat

ROOT = Path(__file__).resolve().parents[2]


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def preview(path):
    with Image.open(path) as image:
        return ImageOps.exif_transpose(image).convert('RGB').resize((96, 96), Image.Resampling.LANCZOS)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('originals', type=Path)
    directory = parser.parse_args().originals
    checked = 0
    with (ROOT / 'research/encyclopedia-59/review66.tsv').open(encoding='utf-8') as stream:
        for row in csv.DictReader(stream, delimiter='\t'):
            if row['originalGET'] != '200':
                continue
            for key in ('assetSHA256', 'originalSHA256'):
                value = row[key]
                if len(value) != 64 or set(value) - set('0123456789abcdef'):
                    raise ValueError(f"{row['id']}: invalid {key}")
            original = directory / row['originalSHA256']
            local = ROOT / 'app/src/main/assets/knowledge/photos' / (row['assetSHA256'] + '.webp')
            if digest(original) != row['originalSHA256'] or digest(local) != row['assetSHA256']:
                raise ValueError(f"{row['id']}: digest mismatch")
            diff = ImageChops.difference(preview(original), preview(local))
            mae = round(sum(ImageStat.Stat(diff).mean) / 3, 3)
            if mae != float(row['MAE96']):
                raise ValueError(f"{row['id']}: observed MAE {mae}, expected {row['MAE96']}")
            checked += 1
    if not checked:
        raise ValueError('No comparable originals')
    print(f'PASS {checked} original and offline image pairs')


if __name__ == '__main__':
    main()
