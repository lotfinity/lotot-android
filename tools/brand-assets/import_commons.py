#!/usr/bin/env python3
"""Curated make -> Wikipedia page -> Wikidata P154 -> Commons licensed raster asset.
Candidate discovery only: outputs go to evidence and must be manually reviewed before incorporating into the app."""
import argparse,concurrent.futures,html,json,re,time,urllib.parse,urllib.request
from pathlib import Path
MAKES={
 'Volvo':'Volvo Cars','Geely':'Geely','Land Rover':'Land Rover','Haval':'Haval (marque)','Vauxhall':'Vauxhall Motors','BYD':'BYD Auto','Great Wall':'Great Wall Motor','Jetta':'Jetta (marque)','Lada':'Lada','Changan':'Changan Automobile','Subaru':'Subaru','Chery':'Chery','Jeep':'Jeep','General Motors':'General Motors','Mercedes-Benz':'Mercedes-Benz','Jaguar':'Jaguar Cars','Mazda':'Mazda','GMC':'GMC (marque)','RAM':'Ram Trucks','Dodge':'Dodge','Lexus':'Lexus','Porsche':'Porsche','JAC':'JAC Motors','GAC':'GAC Group','Exeed':'Exeed','Genesis':'Genesis Motor','Maxus':'Maxus','Trumpchi':'Trumpchi','Cadillac':'Cadillac','Alfa Romeo':'Alfa Romeo','Ora':'Ora (marque)','Tank':'Tank (marque)','Suzuki':'Suzuki','Omoda':'Omoda','Acura':'Acura','Tesla':'Tesla, Inc.','Infiniti':'Infiniti','Mini':'Mini (marque)','Buick':'Buick','Chrysler':'Chrysler','Lincoln':'Lincoln Motor Company','Maserati':'Maserati','Ferrari':'Ferrari','Lamborghini':'Lamborghini','Bentley':'Bentley','Rolls-Royce':'Rolls-Royce Motor Cars','Aston Martin':'Aston Martin','Isuzu':'Isuzu','Daihatsu':'Daihatsu','Smart':'Smart (marque)','Saab':'Saab Automobile',
}
UA='LoToTiWorkshop/0.9 private engineering asset review (Wikimedia API; low request rate)'
def fetch(url,limit=4_000_000):
 r=urllib.request.Request(url,headers={'User-Agent':UA,'Accept':'application/json,image/png,image/jpeg,*/*;q=0.5'})
 with urllib.request.urlopen(r,timeout=15) as f:
  b=f.read(limit+1)
  if len(b)>limit:raise ValueError('oversize')
  return b
def api(host,**p):
 return json.loads(fetch('https://'+host+'/w/api.php?'+urllib.parse.urlencode(dict(format='json',formatversion=2,**p))))
def batches(seq,n):
 for i in range(0,len(seq),n):yield seq[i:i+n]
def clean(v):
 return re.sub(r'\s+',' ',html.unescape(re.sub(r'<[^>]*>',' ',str(v or '')))).strip()[:1000]
def slug(s):return re.sub(r'[^a-z0-9]+','-',s.lower()).strip('-')
def license_ok(name):
 return name.lower() in ('public domain','cc0','cc0 1.0') or bool(re.fullmatch(r'CC BY(?:-SA)? (?:[1-4]\.0|2\.5)(?: [A-Z]{2,3})?',name,re.I))
def main():
 p=argparse.ArgumentParser();p.add_argument('--root',required=True);p.add_argument('--evidence',required=True);args=p.parse_args()
 root=Path(args.root);evidence=Path(args.evidence);data=json.loads((root/'src/data/workshop-vehicle-catalog.json').read_text());existing=set(f['brand'] for x in data['profiles'] for f in x['fitments']);selected={k:v for k,v in MAKES.items() if k in existing}
 out=evidence/'commons-candidate-assets';out.mkdir(parents=True,exist_ok=True);manifest={};notes={}
 # Known explicit editorial mappings; Wikipedia page redirect and QID are retained as provenance.
 ids={};titles=list(selected.values())
 for chunk in batches(titles,25):
  d=api('en.wikipedia.org',action='query',prop='pageprops',ppprop='wikibase_item',redirects=1,titles='|'.join(chunk))['query']
  redirects={x['from']:x['to'] for x in d.get('redirects',[])};normalized={x['from']:x['to'] for x in d.get('normalized',[])}
  pages={x['title']:x.get('pageprops',{}).get('wikibase_item') for x in d['pages']}
  for t in chunk:
   canonical=normalized.get(t,t)
   for _ in range(4):canonical=redirects.get(canonical,canonical)
   ids[t]=pages.get(canonical)
  time.sleep(.3)
 entities={}
 for chunk in batches(list(set(x for x in ids.values() if x)),25):
  d=api('www.wikidata.org',action='wbgetentities',ids='|'.join(chunk),props='claims|labels|descriptions',languages='en')
  entities.update(d.get('entities',{}));time.sleep(.3)
 candidates={}
 for make,title in selected.items():
  qid=ids.get(title);entity=entities.get(qid,{})
  claim=entity.get('claims',{}).get('P154',[])
  names=[]
  for x in claim:
   v=x.get('mainsnak',{}).get('datavalue',{}).get('value')
   if isinstance(v,str) and x.get('rank')!='deprecated':names.append(v)
  if not names:notes[make]='No Wikidata Commons logo';continue
  candidates[make]={'file':names[0],'qid':qid,'page':title,'entity':entity.get('labels',{}).get('en',{}).get('value',''),'description':entity.get('descriptions',{}).get('en',{}).get('value','')}
 # Look up file metadata in small batches (expensive Commons property).
 fetched={}
 names=list(dict.fromkeys('File:'+x['file'] for x in candidates.values()))
 for chunk in batches(names,5):
  try:
   d=api('commons.wikimedia.org',action='query',titles='|'.join(chunk),redirects=1,prop='imageinfo',iiprop='url|extmetadata|mime',iiurlwidth=180,iilimit=1)['query']
   redirects={x['from']:x['to'] for x in d.get('redirects',[])};norm={x['from']:x['to'] for x in d.get('normalized',[])}
   pages={x['title']:x for x in d['pages']}
   for name in chunk:
    canonical=norm.get(name,name)
    for _ in range(4):canonical=redirects.get(canonical,canonical)
    fetched[name]=pages.get(canonical,{})
  except Exception as ex:
   for name in chunk:fetched[name]={}
   print('Metadata batch skipped:',str(ex)[:150],flush=True)
  time.sleep(.35)
 def apply(item):
  make,info=item;page=fetched.get('File:'+info['file'],{});ii=page.get('imageinfo',[{}])[0];meta=ii.get('extmetadata',{})
  get=lambda k:clean(meta.get(k,{}).get('value',''))
  license=get('LicenseShortName');url=ii.get('thumburl','')
  if not license_ok(license):return make,None,'Unverified or incompatible license: '+license
  if not url.startswith('https://upload.wikimedia.org/'):return make,None,'No approved raster thumbnail'
  # Reuse original trademark shape and colors. No recoloring; only a bounded raster thumbnail.
  try:
   b=fetch(url,500000)
   if b.startswith(b'\x89PNG\r\n\x1a\n'):ext='png'
   elif b.startswith(b'\xff\xd8\xff'):ext='jpg'
   else:return make,None,'Unexpected image type'
   filename='commons-'+slug(make)+'.'+ext
   (out/filename).write_bytes(b)
   return make,dict(asset=filename,source=ii.get('descriptionurl') or 'https://commons.wikimedia.org/wiki/'+urllib.parse.quote('File:'+info['file']),license=license,licenseUrl=get('LicenseUrl'),artist=get('Artist') or get('Credit') or 'See Commons file record',credit=get('Credit'),restrictions=get('Restrictions'),**info),None
  except Exception as ex:return make,None,'Download failed: '+str(ex)[:100]
 with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
  for make,record,note in pool.map(apply,candidates.items()):
   if record:manifest[make]=record;print(make,record['license'],record['file'],flush=True)
   else:notes[make]=note
 (evidence/'commons-candidate-manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n')
 (evidence/'commons-brand-review.json').write_text(json.dumps({'catalogBrands':len(existing),'requested':len(selected),'accepted':manifest,'skipped':notes},ensure_ascii=False,indent=2)+'\n')
 print('Downloaded',len(manifest),'approved raster candidates;',len(notes),'skipped',flush=True)
if __name__=='__main__':main()
