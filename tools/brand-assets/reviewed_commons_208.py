"""Explicitly reviewed PD-textlogo file pages; conservative static validation and bounded download."""
import sys,hashlib,json,re,urllib.request,urllib.parse,time,xml.etree.ElementTree as E
from pathlib import Path
from reviewed_commons import safe_svg
root=Path(sys.argv[1]);f=root/'src/data/workshop-commons-brands.json';m=json.loads(f.read_text())
reviewed={'Haval':('Haval 2023 logo.svg','Great Wall Motors'),'Chery':('Chery symbol.svg','Chery Automobile'),'SsangYong':('Ssangyong company logo.svg','Unknown; SsangYong Motor brochure'),'Lexus':('Lexus.svg','Gaspard'),'GMC':('GMC-Logo.svg','Unknown')}
for brand,(name,artist) in reviewed.items():
 if brand in m:continue
 # Wikimedia file page verified for each named original.
 file=name.replace(' ','_');h=hashlib.md5(file.encode()).hexdigest();q=urllib.parse.quote(file)
 url='https://upload.wikimedia.org/wikipedia/commons/'+h[0]+'/'+h[:2]+'/'+q
 try:
  req=urllib.request.Request(url,headers={'User-Agent':'LoToTiWorkshop/0.9 (private engineering asset review)'})
  with urllib.request.urlopen(req,timeout=8) as r:b=r.read(150001)
  if not safe_svg(b):raise ValueError('not in static SVG subset')
  dest='commons-'+re.sub('[^a-z0-9]+','-',brand.lower())+'.svg';(root/'public/brands'/dest).write_bytes(b)
  m[brand]={'asset':dest,'file':name,'source':'https://commons.wikimedia.org/wiki/File:'+q,'license':'Public domain (Commons file record)','artist':artist,'restrictions':'Trademark identification only','sha256':hashlib.sha256(b).hexdigest()}
  print('Added',brand,flush=True)
 except Exception as e:
  print('Skipped',brand,str(e)[:125],flush=True)
  if '429' in str(e):break
 time.sleep(.8)
f.write_text(json.dumps(m,ensure_ascii=False,indent=2)+'\n')
