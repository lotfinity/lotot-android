"""Approved file-page references verified as public-domain/CC0; original shape only."""
from pathlib import Path
import argparse,hashlib,json,re,time,urllib.parse,urllib.request,xml.etree.ElementTree as E
REVIEWED={
 'Mercedes-Benz':('Mercedes-Benz free logo.svg','Public domain','Unknown author'),
 'BYD':('BYD Auto 2022 logo.svg','Public domain','BYD'),
 'Haval':('Haval 2023 logo.svg','Public domain','Great Wall Motors'),
 'Land Rover':('Land Rover 2023.svg','Public domain','Jaguar Land Rover Automotive PLC'),
 'Jeep':('Jeep logo.svg','CC0 1.0','AxG'),
 'Subaru':('Subaru logo.svg','Public domain','Subaru (2003–2019 wordmark)'),
 'Geely':('Geely logo.svg','Public domain','Geely'),
 'Chery':('Chery logo.svg','Public domain','Chery'),
 'Mazda':('Mazda logo.svg','Public domain','Mazda'),
 'General Motors':('General Motors 2021 gloss.svg','Public domain','General Motors'),
}
UA='LoToTiWorkshop/0.9 (private brand asset review)'
def safe_svg(b):
 if len(b)>150000 or re.search(br'<!DOCTYPE|<!ENTITY|<\?xml-stylesheet',b,re.I):return False
 try:root=E.fromstring(b)
 except E.ParseError:return False
 if root.tag.split('}')[-1]!='svg':return False
 for n in root.iter():
  t=n.tag.split('}')[-1].lower()
  if t in {'script','foreignobject','image','iframe','audio','video','animate','animatetransform','set','use','a','style'}:return False
  for k,v in n.attrib.items():
   k=k.split('}')[-1].lower()
   if k.startswith('on') or (k in ('href','src') and not v.startswith('#')) or re.search(r'javascript:|data:|https?:|@import',v,re.I) or re.search(r'url\(\s*(?!#)',v,re.I):return False
 return True
def main():
 p=argparse.ArgumentParser();p.add_argument('--root',required=True);args=p.parse_args();root=Path(args.root)
 manifest_path=root/'src/data/workshop-commons-brands.json';m=json.loads(manifest_path.read_text()) if manifest_path.exists() else {}
 # Reject a misleading automated retrieval (Volvo Trucks logo for Volvo Cars).
 wrong=m.pop('Volvo',None)
 if wrong:(root/'public/brands'/wrong['asset']).unlink(missing_ok=True)
 for brand,(name,license,author) in REVIEWED.items():
  if brand in m:continue
  file=name.replace(' ','_');h=hashlib.md5(file.encode()).hexdigest();quoted=urllib.parse.quote(file)
  base='https://upload.wikimedia.org/wikipedia/commons/'
  source='https://commons.wikimedia.org/wiki/File:'+quoted
  # The original SVG is fetched from the canonical Commons file path and verified as inert artwork.
  url=base+h[0]+'/'+h[:2]+'/'+quoted
  try:
   req=urllib.request.Request(url,headers={'User-Agent':UA})
   with urllib.request.urlopen(req,timeout=12) as f:b=f.read(150001)
   if not safe_svg(b):raise ValueError('SVG not in safe static subset')
   dest='commons-'+re.sub('[^a-z0-9]+','-',brand.lower()).strip('-')+'.svg'
   (root/'public/brands'/dest).write_bytes(b)
   m[brand]={'asset':dest,'file':name,'source':source,'license':license,'licenseUrl':'https://creativecommons.org/publicdomain/zero/1.0/' if license=='CC0 1.0' else '', 'artist':author,'restrictions':'Trademark identification only','sha256':hashlib.sha256(b).hexdigest()}
   print(brand,dest,license,flush=True)
  except Exception as e:print('Skipped',brand,str(e)[:100],flush=True)
  time.sleep(.7)
 manifest_path.write_text(json.dumps(m,ensure_ascii=False,indent=2)+'\n')
 print('Reviewed Commons assets:',len(m),flush=True)
if __name__=='__main__':main()
