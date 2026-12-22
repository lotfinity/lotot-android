export const PILOT_PROFILES=Object.freeze({auto:'', 'audi-q3-8u-cuwa':'Audi Q3 · CUWA', 'peugeot-208-2014-edc17c10-br2':'Peugeot 208 · EDC17C10_BR2'});
export const PILOT_CURRENCIES=['TRY','DZD','EUR','USD','GBP','MAD','TND'];
export function cleanPilot(raw){
 if(!raw||typeof raw.name!=='string'||!raw.name.trim()||[...raw.name.trim()].length>80||/[\u0000-\u001f\u007f-\u009f\u202a-\u202e\u2066-\u2069]/u.test(raw.name)||!['en','fr','ar-DZ'].includes(raw.language))return null;
 const name=raw.name.trim(),currency=PILOT_CURRENCIES.includes(raw.currency)?raw.currency:'',price=currency&&typeof raw.price==='string'&&/^[0-9]{1,5}(\.[0-9]{1,3})?$/.test(raw.price)?raw.price:'';
 const profile=Object.hasOwn(PILOT_PROFILES,raw.profile)?raw.profile:'auto',fuel=['diesel','petrol','hybrid','electric','lpg'].includes(raw.fuel)?raw.fuel:'';
 return {name,language:raw.language,currency,price,profile,fuel};
}
export function readPilot(){try{return cleanPilot(JSON.parse(globalThis.window?.LotoTNative?.getPilotPreferences?.()||'{}'));}catch{return null;}}
export function initialFuelPrefs(existing,pilot){
 const saved=existing&&typeof existing==='object'?existing:{};
 return {price:String(saved.price??pilot?.price??''),average:String(saved.average??''),currency:PILOT_CURRENCIES.includes(saved.currency)?saved.currency:pilot?.currency||'TRY'};
}
export function tripPilotDefaults(pilot){return pilot?{...(pilot.currency?{money:pilot.currency}:{}),...(pilot.price?{price:pilot.price}:{})}:{};}
export function preferredCatalogProfile(pilot){return {'audi-q3-8u-cuwa':'audi_q3_cuwa','peugeot-208-2014-edc17c10-br2':'peugeot_208_edc17c10_br2'}[pilot?.profile]||'';}
