import { liveSource } from './liveSources.js';
import { isKnownSoftwareEmulator, isRecordedAudiReplay, isDynamicAudiLab } from './simulatorProvenance.js';

const MAX_AGE=15000;
const KEY=/^[a-zA-Z0-9_.:-]{1,80}$/;
const CODE=/^[PCBU][0-9A-F]{4}$/;
const PRIVATE=/vin|serial|imei|imsi|latitude|longitude|location|registration|owner|customer|phone|gps|plate/i;
const finite=v=>(typeof v==='number'||typeof v==='string'&&v.trim()!=='')&&Number.isFinite(Number(v));
const fresh=(stamp,now,start)=>finite(stamp)&&Number(stamp)>=start&&Number(stamp)<=now+2000&&now-Number(stamp)<=MAX_AGE;
const safeKey=v=>typeof v==='string'&&KEY.test(v)&&!PRIVATE.test(v)&&!/^[A-HJ-NPR-Z0-9]{17}$/i.test(v)?v:null;
const safeUnit=v=>typeof v==='string'&&v.length<=24&&!PRIVATE.test(v)&&!/[A-HJ-NPR-Z0-9]{17}|@|https?:/i.test(v)?v:'';
const safeIdentity=v=>typeof v==='string'&&!/[A-HJ-NPR-Z0-9]{17}/i.test(v)&&!/@|https?:|[\x00-\x1f]/i.test(v)?v.slice(0,64):'';
const allowedStates=new Set(['calibration_matched','field_calibration_candidate','identity_matched','identity_mismatch','identity_unavailable','not_matched','unknown']);

export function workshopSessionKey(ctx={}) {
  // Used in memory only, never serialized in an evidence report.
  return JSON.stringify([ctx.status,ctx.connected?.medium,ctx.connected?.address,ctx.vehicle?.vin,ctx.vehicle?.calibration_id,ctx.vehicle?.profile_match_status]);
}
export function workshopProvenance(ctx={}) {
  if(ctx.status!=='live')return ctx.status==='demo'?'simulation':'offline';
  if(ctx.vehicle?.vin_synthetic||ctx.dynamicAudiLab||ctx.recordedAudiReplay||ctx.softwareEmulator||
    isKnownSoftwareEmulator(ctx.status,ctx.connected)||isRecordedAudiReplay(ctx.status,ctx.connected)||isDynamicAudiLab(ctx.status,ctx.connected))return 'simulation';
  return ['classic','ble','usb'].includes(ctx.connected?.medium)?'direct_adapter':'network_unverified';
}
export function workshopSnapshot(ctx={},startedAt=0,now=Date.now()) {
  const provenance=workshopProvenance(ctx);
  const validStart=finite(startedAt)&&startedAt>0&&startedAt<=now;
  if(!validStart||ctx.status!=='live'||!ctx.connected||!ctx.presentation?.assessable)return {provenance,readings:[],counts:{standard:0,enhanced:0},scan:{state:'not_observed',codes:[]}};
  const rows=new Map();
  for(const s of ctx.signals||[]){
    const source=liveSource(s),id=safeKey(s.key)||safeKey(s.mnemonic);
    if(!id||!['standard','enhanced'].includes(source)||!finite(s.value)||!fresh(s.updated_at,now,startedAt)||s.availability==='stale')continue;
    const reading={id,source,value:Number(s.value),unit:safeUnit(s.unit),observed_at:Number(s.updated_at)};
    if(source==='enhanced'){
      const module=safeKey(String(s.ecu_address||s.module||''));
      if(module)reading.module=module;
      reading.formula_status='candidate_not_validated';
      if(s.unit_status==='unconfirmed')reading.unit_status='unconfirmed';
    }
    const k=source+':'+id;
    if(!rows.has(k)||rows.get(k).observed_at<reading.observed_at)rows.set(k,reading);
  }
  const readings=[...rows.values()].slice(0,250);
  const counts={standard:readings.filter(r=>r.source==='standard').length,enhanced:readings.filter(r=>r.source==='enhanced').length};
  const d=ctx.diagnostics||{};
  const scanFresh=finite(d.scanned_at)&&Number(d.scanned_at)>=startedAt&&Number(d.scanned_at)<=now+2000&&now-Number(d.scanned_at)<=300000;
  const scanState=scanFresh&&d.scan_status==='ready'?'observed_ready':scanFresh?'observed_incomplete':'not_observed';
  const codes=scanState==='observed_ready'?(Array.isArray(d.dtcs)?[...new Set(d.dtcs.map(x=>String(x?.code||'').toUpperCase()).filter(c=>CODE.test(c)))].slice(0,100):[]):[];
  return {provenance,readings,counts,scan:{state:scanState,codes}};
}
export function compareWorkshopReading(row,value) {
  if(!row||row.unit_status==='unconfirmed'||!safeKey(row.id)||!finite(row.value)||!finite(value))return null;
  const reference=Number(value),delta=reference-row.value;
  if(!Number.isFinite(delta))return null;
  return {id:row.id,source:row.source,unit:row.unit,lototi_value:row.value,reference_value:reference,difference:delta,observed_at:row.observed_at,reference_basis:'operator_entered_same_unit_not_independently_verified'};
}
export function workshopReport(ctx,startedAt,comparisons=[],now=Date.now()) {
  const snap=workshopSnapshot(ctx,startedAt,now);
  if(!snap.readings.length)return null;
  const vehicle=ctx.vehicle||{};
  return {schema:'lototi.workshop.v1',created_at:new Date(now).toISOString(),source:snap.provenance,
    vehicle:{manufacturer:safeIdentity(vehicle.manufacturer),model:safeIdentity(vehicle.model),year:/^\d{4}$/.test(String(vehicle.model_year||''))?String(vehicle.model_year):'',profile_match:allowedStates.has(vehicle.profile_match_status)?vehicle.profile_match_status:'unknown'},
    observed_counts:snap.counts,readings:snap.readings,scan:snap.scan,
    comparisons:comparisons.filter(c=>c&&safeKey(c.id)&&['standard','enhanced'].includes(c.source)&&finite(c.lototi_value)&&finite(c.reference_value)&&finite(c.observed_at)&&c.observed_at>=startedAt&&c.observed_at<=now+2000).slice(0,50).map(c=>({id:c.id,source:c.source,unit:safeUnit(c.unit),lototi_value:Number(c.lototi_value),reference_value:Number(c.reference_value),difference:Number(c.reference_value)-Number(c.lototi_value),observed_at:Number(c.observed_at),reference_basis:'operator_entered_same_unit_not_independently_verified'})),
    limitations:['observed responses only; absent signals are not proven unsupported','enhanced measurements are not validated solely by receiving a response','professional reference is operator-entered','no universal compatibility or repair conclusion','no VIN, customer identifiers, adapter addresses, GPS or raw ECU payloads included']};
}
