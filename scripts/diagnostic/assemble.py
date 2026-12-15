from pathlib import Path
import zipfile,struct,os
root=Path(os.environ["DV_DIAGNOSTIC"])
e=root
libs=Path(__file__).resolve().parents[2] / 'app/build/intermediates/merged_native_libs/debug/mergeDebugNativeLibs/out'
os.chdir(e)
with zipfile.ZipFile('debug-unsigned.apk','w',zipfile.ZIP_DEFLATED,compresslevel=5) as z:
 def write(name,data,alignment=1):
  assert name not in z.NameToInfo and '..' not in Path(name).parts and not Path(name).is_absolute(),name
  if alignment==1:z.writestr(name,data);return
  i=zipfile.ZipInfo(name)
  need=(-(z.fp.tell()+30+len(name.encode())+6))%alignment
  i.extra=struct.pack('<HHH',0xd935,2+need,alignment)+bytes(need)
  z.writestr(i,data)
 for entry in ['resources-app.zip','dex.zip']:
  with zipfile.ZipFile(entry) as src:
   for n in src.namelist():
    if not n.endswith('/'):write(n,src.read(n),4 if n.endswith('.arsc') else 1)
 for path in (root/'cp').read_text().split(':')+['main.jar']:
  with zipfile.ZipFile(path) as src:
   for n in src.namelist():
    if n.endswith(('/','.class','.SF','.RSA','.DSA')) or n.startswith(('META-INF/versions','META-INF/MANIFEST.MF','META-INF/proguard','META-INF/com.android.tools/')):continue
    write(n,src.read(n))
 for lib in sorted(libs.rglob('*.so')):write(str(lib.relative_to(libs)),lib.read_bytes(),16384)
