// Packed Mode 01 PID 01 / 41 readiness fields. The high byte of the
// legacy TEST_STATUS_8 encoding is C (support), low bit D (incomplete).
const monitorNames=['status_catalyst_test','status_catalyst_test_nox_monitor','status_evaporative_system_test','status_secondary_air_system_test','status_ac_refrigerant_test','status_oxygen_sensor_test','status_oxygen_sensor_heater_test','status_egr_system_test'];
const petrol=['Catalyst','Heated catalyst','Evaporative system','Secondary air','A/C refrigerant','Oxygen sensor','Oxygen sensor heater','EGR / VVT'];
const diesel=['NMHC catalyst','NOx / SCR','Reserved','Boost pressure','Reserved','Exhaust gas sensor','Particulate filter','EGR / VVT'];
const common={'status_misfires':'Misfire','status_fuel_system':'Fuel system','status_component_test':'Components'};
export function normalizeReadiness(signals=[]){
 const byName=new Map(signals.map(s=>[s.mnemonic,s]));
 return signals.map(s=>{
  const key=String(s.mnemonic||'');
  const cycle=key.endsWith('_41'),base=cycle?key.slice(0,-3):key;
  const suffix=cycle?'_41':'';
  // PID01 identifies supported monitors. PID41 reports cycle enablement and completion.
  const ignition=byName.get('status_ignition_monitoring');
  const compression=ignition?.value!=null&&Number(ignition.value)===1;
  const knownType=ignition?.value!=null&&[0,1].includes(Number(ignition.value));
  if(base==='status_ignition_monitoring'){
   if(cycle)return {...s,value:knownType?(compression?'Compression ignition':'Spark ignition'):'Unknown',label:'Ignition type (current cycle)',status_text:true,raw_value:s.value};
   return {...s,value:knownType?(compression?'Compression ignition':'Spark ignition'):'Unknown',label:'Ignition type',status_text:true,raw_value:s.value};
  }
  if(base==='status_mil')return s;
  const index=monitorNames.indexOf(base);
  if(index<0&&!Object.hasOwn(common,base))return s;
  const raw=Number(s.value),valid=s.value!==null&&s.value!==undefined&&Number.isInteger(raw)&&[0,1,index>=0?256:16,index>=0?257:17].includes(raw);
  const support=index>=0?(raw&256)!==0:(raw&1)!==0;
  const prior=byName.get(base);
  const priorValid=prior?.value!=null&&[0,1,index>=0?256:16,index>=0?257:17].includes(Number(prior.value));
  const supported=cycle?(priorValid?(Number(prior.value)&(index>=0?256:1))!==0:null):support;
  const incomplete=index>=0?(raw&1)!==0:(raw&16)!==0;
  const reserved=index>=0&&knownType&&compression&&[2,4].includes(index);
  const label=(index>=0?(knownType?(compression?diesel:petrol)[index]:'Readiness monitor '+index):common[base])+' · '+(cycle?'Current cycle':'Since clear');
  return {...s,label,readiness_label:label,value:reserved?'Reserved':!valid||supported===null?'Unknown':!supported?'Not supported':cycle&&!support?(incomplete?'Disabled / incomplete':'Disabled / complete'):incomplete?'Incomplete':'Complete',raw_value:s.value,status_text:true};
 });
}
