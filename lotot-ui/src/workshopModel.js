import {workshopSnapshot,workshopProvenance} from './workshopReport.js';
export const GENERIC='generic_obd';
const meta={generic_obd:{make:'OBD-II',model:'Generic',engine:'Standard emissions diagnostics'},audi_q3_cuwa:{make:'Audi',model:'Q3 (8U)',engine:'2.0 TDI CUWA · EDC17C64'},peugeot_208_edc17c10_br2:{make:'Peugeot',model:'208',engine:'1.6 HDi · EDC17C10 BR2'}};
export function catalogProfiles(rows=[]){const groups=new Map([[GENERIC,[]]]);for(const r of rows){if(!r||typeof r.profile!=='string'||!meta[r.profile]||r.profile===GENERIC)continue;if(!groups.has(r.profile))groups.set(r.profile,[]);groups.get(r.profile).push(r)}return [...groups].map(([id,definitions])=>({id,...meta[id],definitions,count:definitions.filter(x=>x.enabled).length,status:id===GENERIC?'standard':'candidate'}));}
export function detectedProfile(v={}){const s=v.candidate_profile_id||v.profile_id||'';return s==='audi_q3_8u_cuwa_edc17c64'||s==='audi_q3_cuwa'?'audi_q3_cuwa':s==='peugeot_208_edc17c10_br2'?s:'';}
export function profileRelation(id,ctx={}){if(id===GENERIC)return 'generic';if(ctx.status!=='live'||!detectedProfile(ctx.vehicle))return 'waiting';return id===detectedProfile(ctx.vehicle)?(ctx.vehicle?.profile_match_status==='calibration_matched'?'matched':'candidate'):'mismatch';}
export function catalogState(rows){return Array.isArray(rows)&&catalogProfiles(rows).some(p=>p.id!==GENERIC&&p.definitions.length>0)?'ready':'unavailable';}
export function coverageState(profile,catalog='loading',connected=false){
 if(profile.id===GENERIC)return connected?'generic_live':'generic_waiting';
 if(profile.definitions.length)return 'manufacturer';
 return catalog==='loading'?'loading':'unavailable';
}
export function profileNames(rows=[]){const m=new Map();for(const s of rows){if(s?.key&&s?.label){m.set(s.key,s.label);if(s.profile==='audi_q3_cuwa'&&s.header&&s.request)m.set('VAG_'+s.header+'_'+s.request.slice(2),s.label);if(s.profile==='peugeot_208_edc17c10_br2')m.set('PSA_'+s.key.replace(':','_'),s.label)}}return m;}
export function displayNumber(n){return Number.isFinite(Number(n))?Number(Number(n).toPrecision(5)).toString():'—';}
export function anonymousId(){const a=new Uint8Array(16);crypto.getRandomValues(a);a[6]=(a[6]&15)|64;a[8]=(a[8]&63)|128;return [...a].map((x,i)=>([4,6,8,10].includes(i)?'-':'')+x.toString(16).padStart(2,'0')).join('')}
export function workshopPacket(ctx,session,event='sample',issue='',now=Date.now()){
  if(!session||!['start','sample','end','issue'].includes(event))return null;
  const snap=workshopSnapshot(ctx,session.started,now);
  const verifiedUnits=snap.readings.filter(r=>r.unit_status!=='unconfirmed');
  if(event==='sample'&&(!verifiedUnits.length||ctx.status!=='live'))return null;
  const relation=profileRelation(session.profile,ctx);
  return {schema:'lototi.workshop.telemetry.v1',session:session.id,event,observed_at:now,profile:session.profile,...(session.catalogProfile&&session.fitmentId?{catalog_profile:session.catalogProfile,catalog_fitment:String(session.fitmentId)}:{}),profile_relation:relation,source:workshopProvenance(ctx),connection:ctx.status==='live'?'live':ctx.status==='connecting'?'connecting':'offline',readings:event==='sample'?verifiedUnits.map(r=>({id:r.id,source:r.source,value:r.value,unit:r.unit,observed_at:r.observed_at,...(r.module?{module:r.module}:{}),...(r.formula_status?{formula_status:r.formula_status}:{})})):[],scan:event==='sample'?snap.scan:{state:'not_observed',codes:[]},issue:event==='issue'?issue:''};
}
