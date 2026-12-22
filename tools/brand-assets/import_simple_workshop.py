"""Import explicit automotive-only marks from the previously integrity-verified Simple Icons release."""
import sys,tarfile,json,hashlib,base64
from pathlib import Path
w=Path(sys.argv[1]);root=w/'android/lotot-ui';archive=w/'evidence/simple-icons-16.36.0.tgz'
pkg=json.loads((w/'evidence/simple-icons-package.json').read_text())
assert pkg['dist']['integrity']=='sha512-'+base64.b64encode(hashlib.sha512(archive.read_bytes()).digest()).decode()
# Exact automotive sources verified from archive metadata. No electronics Samsung, Proton VPN or Tata Steel.
allow={'Acura':'acura','Aston Martin':'astonmartin','Bentley':'bentley','Bugatti':'bugatti','Cadillac':'cadillac','Chrysler':'chrysler','Ferrari':'ferrari','General Motors':'generalmotors','Infiniti':'infiniti','Lada':'lada','Lamborghini':'lamborghini','MAN':'man','Maserati':'maserati','Mazda':'mazda','McLaren':'mclaren','MG':'mg','Mini':'mini','Polestar':'polestar','Porsche':'porsche','RAM':'ram','Smart':'smart','Suzuki':'suzuki','Vauxhall':'vauxhall','Volvo':'volvo'}
with tarfile.open(archive) as t:
 data={r['slug']:r for r in json.load(t.extractfile('package/data/simple-icons.json'))};m={}
 for brand,slug in allow.items():
  r=data[slug];b=t.extractfile('package/icons/'+slug+'.svg').read()
  assert b.startswith(b'<svg') and b'<script' not in b and b'<path' in b
  f='si-'+slug+'.svg';(root/'public/brands'/f).write_bytes(b)
  m[brand]={'asset':f,'provider':'simple-icons','source':r['source'],'artist':'Simple Icons contributors; '+r['title'],'license':'Simple Icons v16.36.0 (project CC0; trademark and brand-specific rights apply)','licenseUrl':'https://github.com/simple-icons/simple-icons/blob/16.36.0/LICENSE.md','guidelines':r.get('guidelines',''),'sha256':hashlib.sha256(b).hexdigest()}
 (root/'src/data/workshop-simple-brands.json').write_text(json.dumps(m,ensure_ascii=False,indent=2)+'\n')
 print('Imported',len(m),'automotive marks with exact source metadata')
