from pathlib import Path
import subprocess,hashlib,json
from PIL import Image
p=Path(__file__).parent
defs='<defs><linearGradient id="rear" x1="0" x2="0" y1="0" y2="1"><stop stop-color="#f8fafc"/><stop offset="1" stop-color="#aebbc4"/></linearGradient><linearGradient id="front" x1="0" x2="0" y1="0" y2="1"><stop stop-color="#ffffff"/><stop offset=".62" stop-color="#f1f3f5"/><stop offset="1" stop-color="#c0c9d0"/></linearGradient><radialGradient id="sun"><stop stop-color="#fff5cb"/><stop offset="1" stop-color="#ffbf52"/></radialGradient></defs>'
cloud='<path d="M37 64 C32 53 39 36 50 35 C51 10 82 8 86 39 C98 40 99 67 84 71 L45 71 C40 71 37 69 37 64 Z" fill="url(#rear)"/><path d="M15 84 C1 82 2 58 18 55 C18 38 37 25 46 42 C58 25 73 39 74 55 C90 59 87 84 70 84 Z" fill="url(#front)"/>'
sun='<circle cx="50" cy="50" r="24" fill="url(#sun)"/><g stroke="#ffdb7a" stroke-width="3.5" stroke-linecap="round"><path d="M50 8v9 M50 83v9 M8 50h9 M83 50h9 M20 20l7 7 M73 73l7 7 M20 80l7-7 M73 27l7-7"/></g>'
part='<circle cx="72" cy="27" r="18" fill="url(#sun)"/><g transform="translate(-1 7) scale(.93)">'+cloud+'</g>'
precip='<g transform="translate(0 -8)">'+cloud+'</g><g stroke="#9dd5ed" stroke-width="4" stroke-linecap="round"><path d="M34 79v10 M52 79v10 M70 79v10"/></g>'
wind='<g fill="none" stroke="#f9f7f1" stroke-width="5" stroke-linecap="round"><path d="M10 31H65 Q91 31 79 15"/><path d="M10 50H85 Q101 50 93 35"/><path d="M10 69H61 Q80 69 68 84"/></g>'
assets={}
for name,body in dict(cloudy=cloud,clear=sun,partly_cloudy=part,precipitation=precip,windy=wind).items():
    svg=p/f'{name}.svg'; svg.write_text(f'<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100" viewBox="0 0 100 100">{defs}{body}</svg>')
    png=p/f'{name}.png'
    subprocess.run(['inkscape',str(svg),'--export-width=192','--export-height=192',f'--export-filename={png}'],check=True,capture_output=True)
    im=Image.open(png).convert('RGBA'); assert im.size==(192,192); assert im.getextrema()[3][0]==0
    f=p/f'{name}.webp'; im.save(f,'WEBP',lossless=True)
    with Image.open(f) as check: assert check.size==(192,192) and check.mode=='RGBA';check.verify()
    assets[f.name]={'sha256':hashlib.sha256(f.read_bytes()).hexdigest(),'bytes':f.stat().st_size,'origin':'Original procedural vector artwork, DALVETER V178, no third-party imagery','source_svg':svg.name}
(p/'provenance.json').write_text(json.dumps({'assets':assets},indent=2))
print(json.dumps(assets,indent=2))
