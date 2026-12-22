import {signalKey} from './utils/signalUtils.js';
const fixed=new Set(['engine_speed','vehicle_speed','ecu_voltage','module_voltage','fuel_level','fuel_tank_level_input']);
const fixedPids=new Set([12,13,47,66]);
const priority=['intake_manifold_pressure','engine_coolant_temperature','engine_oil_temperature','candidate_boost_absolute','ambient_air_temperature','mass_airflow','engine_load'];
export function drivingReadings(signals,now){
 const seen=new Set();
 return (signals||[]).filter(s=>s.source==='obd'&&(!s.validation||s.validation==='verified')&&s.availability!=='stale'&&!s.status_text&&Number.isFinite(s.value)&&Number.isFinite(s.updated_at)&&s.updated_at<=now+1500&&now-s.updated_at<=8000)
 .filter(s=>!fixed.has(s.mnemonic)&&(s.profile||!fixedPids.has(Number(s.pid)))&&!seen.has(signalKey(s))&&seen.add(signalKey(s)))
 .sort((a,b)=>(priority.indexOf(a.mnemonic)+1||99)-(priority.indexOf(b.mnemonic)+1||99)||signalKey(a).localeCompare(signalKey(b)));
}
export function toggleDrivingPin(pins,key){return pins.includes(key)?pins.filter(k=>k!==key):pins.length<4?[...pins,key]:pins;}
export function readingSlots(candidates,pins){
 const byKey=new Map(candidates.map(s=>[signalKey(s),s]));
 const fixed=pins.slice(0,4).map(k=>({key:k,signal:byKey.get(k)}));
 return {fixed,rotating:candidates.filter(s=>!pins.includes(signalKey(s))),slots:5-fixed.length};
}
