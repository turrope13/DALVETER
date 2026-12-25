"""Reproducibly instance existing OFL fonts for non-map DALVETER typography.
The original variable fonts remain available for the preserved map theme;
no glyph subset or change to outlines is intentional. Derived static fonts
are renamed to DALVETER Heading / DALVETER Body and keep OFL notices.
"""
from pathlib import Path
import hashlib, json, sys
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools import __version__ as fonttools_version

src=Path(sys.argv[1]); out=Path(sys.argv[2]);out.mkdir(parents=True,exist_ok=True)
manifest={'fonttools':fonttools_version,'source_note':'Existing repository OFL 1.1 fonts, exact local inputs; static weight instantiation, names changed; glyphs retained.','fonts':[]}
weights={400:'Regular',500:'Medium',600:'SemiBold',700:'Bold'}
for base,sl,family,license in [('manrope','heading','DALVETER Heading','manrope-ofl.txt'),('golos_text','body','DALVETER Body','golos_text_ofl.txt')]:
 orig=src/(base+'.ttf'); source_sha=hashlib.sha256(orig.read_bytes()).hexdigest()
 for weight,style in weights.items():
  f=TTFont(orig,recalcTimestamp=False); glyphs=f.getGlyphOrder(); cmap=f.getBestCmap();
  s=instantiateVariableFont(f,{'wght':weight},inplace=True,updateFontNames=True)
  assert 'fvar' not in s and s['OS/2'].usWeightClass==weight and s.getGlyphOrder()==glyphs and s.getBestCmap()==cmap
  # Respect OFL even if an upstream family name were reserved. Keep author,
  # copyright and license fields from source, change family/PostScript names.
  ps=family.replace(' ','')+'-'+style
  legacy_family=family if weight in (400,700) else family+' '+style
  legacy_style='Bold' if weight==700 else 'Regular'
  names={1:legacy_family,2:legacy_style,3:ps,4:family+' '+style,6:ps,16:family,17:style,21:family,22:style}
  locales={(n.platformID,n.platEncID,n.langID) for n in s['name'].names if n.nameID==1}
  for n in list(s['name'].names):
   if n.nameID in names:s['name'].setName(names[n.nameID],n.nameID,n.platformID,n.platEncID,n.langID)
  for platform,encoding,language in locales:
   for name_id in (16,17):s['name'].setName(names[name_id],name_id,platform,encoding,language)
  s['name'].removeNames(nameID=25) # no variations remain; remove obsolete original prefix
  # Style grouping: all weights separate, consistent weight class and explicit Android resource mapping.
  dest=out/f'dalveter_{sl}_{weight}.ttf';s.recalcTimestamp=False;s.save(dest)
  z=TTFont(dest,recalcTimestamp=False);assert 'fvar' not in z and z['OS/2'].usWeightClass==weight and z.getBestCmap()==cmap
  manifest['fonts'].append({'file':dest.name,'source':orig.name,'source_sha256':source_sha,'weight':weight,'glyphs':len(glyphs),'unicode_mappings':len(cmap),'bytes':dest.stat().st_size,'sha256':hashlib.sha256(dest.read_bytes()).hexdigest(),'license_asset':license})
(out.parent/'FONT_INSTANTIATION_MANIFEST.json').write_text(json.dumps(manifest,indent=2)+'\n')
print('Validated static fonts:',len(manifest['fonts']),'total bytes:',sum(x['bytes'] for x in manifest['fonts']))
