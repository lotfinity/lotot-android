import data from './data/workshop-vehicle-catalog.json' with {type:'json'};
export const CATALOG_STATS=Object.freeze({profiles:data.profile_count,fitments:data.fitment_count,brands:data.brand_count});
const normalize=s=>String(s??'').normalize('NFKD').replace(/[\u0300-\u036f]/g,'').toLowerCase().trim();
// Presentation aliases only; raw source labels and IDs remain unchanged. Distinct marques
// (e.g. Opel/Vauxhall and Land Rover/Range Rover) are intentionally not merged.
const aliasGroups={
 'Chevrolet':['Chevy'], 'Dongfeng':['DFM'], 'Jetour':['Jietu'],
 'KGM':['KG Mobility','KG Mobility (KGM)'], 'Roewe':['SAIC Roewe'],
 'Lada':['ВАЗ','Лада','VAZ'], 'AmberAvto':['Амберавто'],
 'ZAZ':['ЗАЗ'], 'Citroën':['Citroen'], 'Škoda':['Skoda'],
 'SEAT':['Seat'], 'MINI':['Mini'], 'Isuzu':['ISUZU'],
 'Li Auto':['Li Auto / Li Xiang / 理想汽车','Li Xiang','理想汽车'],
 'Volkswagen':['VW'], 'Mercedes-Benz':['Mercedes','Mercedes Benz'],
 'RAM':['Ram'], 'XPeng':['Xpeng'],
};
const canonicalByName=new Map(), aliasesByName=new Map();
for(const [canonical,aliases] of Object.entries(aliasGroups)){
 const all=[canonical,...aliases];aliasesByName.set(canonical,all);
 for(const alias of all)canonicalByName.set(normalize(alias),canonical);
}
export function canonicalMake(make){return canonicalByName.get(normalize(make))||String(make??'').trim()}
export function makeSearchText(make){const canonical=canonicalMake(make);return normalize([make,canonical,...(aliasesByName.get(canonical)||[])].join(' '))}
export const FITMENTS=Object.freeze(data.profiles.flatMap(p=>p.fitments.map(f=>Object.freeze({...f,profileId:p.id,count:p.count,requests:p.requests,kind:p.kind,search:normalize([makeSearchText(f.brand),f.name,f.description,p.id].join(' '))}))).sort((a,b)=>canonicalMake(a.brand).localeCompare(canonicalMake(b.brand),'en')||a.name.localeCompare(b.name)||a.id-b.id));
export const MAKES=Object.freeze([...new Set(FITMENTS.map(r=>r.brand))].sort((a,b)=>a.localeCompare(b)));
export const DISPLAY_MAKES=Object.freeze([...new Set(MAKES.map(canonicalMake))].sort((a,b)=>a.localeCompare(b,'en')));
const byId=new Map(FITMENTS.map(f=>[String(f.id),f]));
export function fitmentFor(id){return byId.get(String(id))||null}
export function searchFitments(make='',query=''){const words=normalize(query).split(/\s+/).filter(Boolean);return FITMENTS.filter(r=>(!make||canonicalMake(r.brand)===canonicalMake(make))&&words.every(w=>r.search.includes(w)))}
export function recentVehicleIds(ids,chosen='',limit=5){
 const prior=Array.isArray(ids)?ids:[];return [...new Set([chosen,...prior].map(String).filter(id=>fitmentFor(id)))].slice(0,limit)
}
// Explicit mapping only. The existing native reader must still match the ECU calibration.
// No catalog-sourced command or formula is executed.
export function readerForFitment(f){
 if(f?.profileId==='1:88'&&f.brand==='Peugeot'&&f.id===1944)return 'peugeot_208_edc17c10_br2';
 if(f?.profileId==='1:84'&&f.brand==='Audi'&&[51,66].includes(f.id))return 'audi_q3_cuwa';
 return 'generic_obd';
}
