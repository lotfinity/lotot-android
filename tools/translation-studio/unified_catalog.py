"""Data-only cross-platform linguistic workbench. Saving a draft never publishes or signs."""
import json,re,hashlib,collections,xml.etree.ElementTree as ET
from pathlib import Path
LOCALES=('en','fr','ar-DZ')
FOLDERS=dict(zip(LOCALES,('values','values-fr','values-ar-rDZ')))
def encode(x):return json.dumps(x,sort_keys=True,ensure_ascii=False,separators=(',',':')).encode()
def digest(x):return hashlib.sha256(encode(x)).hexdigest()
def tokens(s,scope="ui"):
 named=re.findall(r'\{[A-Za-z_][\w.]*\}',s)
 # React / website percentages are literal text, not Java printf formats.
 if scope=="native":
  named+=re.findall(r'%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[dsf]|%%',s)
 return collections.Counter(named)

def android_value(s):
 if s.startswith('"') and s.endswith('"'):s=s[1:-1]
 return re.sub(r'\\(n|t|[\\\'"@?])',lambda m:{'n':'\n','t':'\t'}.get(m[1],m[1]),s)
def load(root,website,vocab,ui):
 root=Path(root);rows=[]
 def add(scope,key,values,**meta):
  assert all(isinstance(values[l],str) and values[l].strip() for l in LOCALES),(scope,key)
  rows.append({'id':scope+':'+key,'scope':scope,'key':key,**{l:values[l] for l in LOCALES},**meta})
 def groups(scope,d):
  assert all(set(d[l])==set(d['en']) for l in LOCALES)
  for k in d['en']:add(scope,k,{l:d[l][k] for l in LOCALES})
 groups('ui',ui)
 nat={}
 for l,folder in FOLDERS.items():
  nat[l]={}
  for fn in ['strings.xml','lototi_linguistic.xml']:
   p=root/'androbd/src/main/res'/folder/fn
   if not p.exists():continue
   for n in ET.parse(p).getroot():
    if n.tag=='string' and n.get('translatable')!='false':
     assert n.get('name') not in nat[l]
     nat[l][n.get('name')]=android_value(''.join(n.itertext()))
 groups('native',nat)
 d=json.loads((root/'androbd/src/main/assets/dtc_translations.json').read_text())
 for code,en in d['source_en'].items():add('dtc',code,{'en':en,**{l:d['translations'][l][code] for l in LOCALES[1:]}},provenance='generic; source-bound')
 raw=Path(website).read_text();web=json.loads(raw[raw.index('{'):raw.rindex('}')+1])
 for k,values in web.items():add('website',k,dict(zip(LOCALES,values)))
 for v in json.loads(Path(vocab).read_text()):
  add('vehicle',v['id'],v,provenance=v['source'],status=v['status'])
 for k,en,fr,ar in [('ecu','Electronic control unit (ECU)','Calculateur (ECU)','وحدة التحكم الإلكترونية (ECU)'),('obd','OBD diagnostic adapter','Adaptateur de diagnostic OBD','جهاز فحص السيارة (OBD)'),('fault_code','Fault code','Code défaut','رمز عطل'),('live_readings','Live readings','Données en direct','القراءات المباشرة'),('engine_speed','Engine speed','Régime moteur','سرعة دوران المحرك'),('maintenance','Maintenance log','Carnet d’entretien','سجل الصيانة'),('assistant','Intelligent assistant','Assistant intelligent','المساعد الذكي'),('partial_scan','Partial scan','Lecture partielle des codes défaut','فحص جزئي'),('no_claim','A fault code alone does not establish the cause.','Un code défaut seul ne suffit pas à établir la cause.','رمز العطل وحده لا يثبت السبب.')]:
  add('agent',k,dict(zip(LOCALES,(en,fr,ar))),provenance='terminology only; cannot modify agent permissions or tool policy')
 assert len({r['id'] for r in rows})==len(rows)
 return {'schema':1,'revision':digest(rows),'rows':rows}
def draft(current,request):
 if request.get('revision')!=current['revision']:raise ValueError('Catalog changed; reload before saving')
 changes=request.get('changes')
 if not isinstance(changes,list) or len(changes)>3000:raise ValueError('Invalid changes')
 rows=json.loads(json.dumps(current['rows']));by={r['id']:r for r in rows};seen=set()
 for c in changes:
  if not isinstance(c,dict) or set(c)!={'id','locale','value'}:raise ValueError('Invalid change')
  k,l,v=c['id'],c['locale'],c['value']
  if k not in by or l not in LOCALES[1:] or (k,l) in seen:raise ValueError('Unknown or duplicate translation')
  seen.add((k,l));r=by[k]
  if not isinstance(v,str) or not v.strip() or len(v)>12000 or '\x00' in v or tokens(v,r['scope'])!=tokens(r['en'],r['scope']):raise ValueError('Text or placeholder mismatch: '+k)
  r[l]=v
 return {'schema':1,'revision':digest(rows),'parent_revision':current['revision'],'rows':rows,'status':'draft-unpromoted'}
def ota(c):
 out={l:{} for l in LOCALES}
 for r in c['rows']:
  scope=r['scope'];key=r['key'] if scope=='ui' else scope+'.'+r['key']
  if not re.fullmatch(r'[A-Za-z0-9_.-]{1,160}',key):raise ValueError('Invalid OTA key '+key)
  for l in LOCALES:
   if key in out[l]:raise ValueError('Duplicate OTA key '+key)
   if tokens(r[l],scope)!=tokens(r['en'],scope):raise ValueError('Placeholder mismatch '+key)
   out[l][key]=r[l]
 if len(out['en'])>3000 or len(encode(out))>400000:raise ValueError('Content limit')
 return out
