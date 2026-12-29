"""Recenter rendered Blender assets without distortion, encode transparent WebP."""
from PIL import Image
from pathlib import Path
import sys
p=Path(sys.argv[1])
for name in ['home','map','community','reference','settings','preparation']:
    src=Image.open(p/(name+'.png')).convert('RGBA')
    assert src.size==(192,192)
    bbox=src.getchannel('A').getbbox()
    assert bbox and bbox[0]>0 and bbox[1]>0 and bbox[2]<192 and bbox[3]<192
    crop=src.crop(bbox);crop.thumbnail((164,164),Image.Resampling.LANCZOS)
    centered=Image.new('RGBA',(192,192))
    centered.paste(crop,((192-crop.width)//2,(192-crop.height)//2))
    centered.save(p/(name+'.webp'),format='WEBP',lossless=True,method=6)
