// Presentation only. Never activate ECU profiles or infer part health from artwork.
// The field profile is an artwork hint only, not proof of the exact vehicle.
// Refuse conflicting make/model/VIN; allow the observed partial Mode 09 identity.
function peugeotFieldMatch(v) {
  return ['identified','partial'].includes(v.identity_status)
    && v.candidate_profile_id==='peugeot_208_edc17c10_br2'
    && v.profile_match_status==='field_calibration_candidate'
    && v.calibration_id==='9691319799'
    && v.modules?.['7E8']?.calibration_1==='9691319799'
    && (!v.manufacturer||v.manufacturer==='Peugeot')
    && (!v.model||['208','208 I','208 1.6 HDi'].includes(v.model))
    && (!v.vin||/^VF3[A-HJ-NPR-Z0-9]{14}$/.test(v.vin))
    && !v.vin_synthetic;
}
export const VEHICLE_PACKS = Object.freeze([
  {id:'audi-q3-8u',front:'./vehicle-assets/audi-q3-8u/front.png',enginePack:'q3-2tdi-reference',
   title:'Audi Q3',match:v=>v.manufacturer==='Audi' && v.model==='Q3' && /^(WAU|WA1)[A-HJ-NPR-Z0-9]{3}8U[A-HJ-NPR-Z0-9]{9}$/.test(v.vin||'')},
  {id:'peugeot-208-1.6hdi',title:'Peugeot 208',front:'./vehicle-assets/peugeot-208-1.6hdi/front.png',enginePack:'dv6-hdi-reference',match:peugeotFieldMatch,fieldCandidate:true},
]);
export const ENGINE_PACKS = Object.freeze({
  'q3-2tdi-reference': {
    image:'./vehicle-assets/audi-q3-8u/engine.png',aspectRatio:'1372 / 1341',title:'2.0 TDI · EA288',referenceKey:'dashboard.engine_reference',
    // Original July portal labels this image 2.0 TDI, not a verified CUWA parts diagram.
    match:v=>v.engine_family==='EA288' && v.engine_code==='CUWA' && v.profile_match_status==='calibration_matched',
    hotspots:[
      {id:'core',x:31,y:31,label:'identity.engine',category:'engine',signals:[['engine_speed'],['engine_load_calculated','engine_load']]},
      {id:'cooling',x:67,y:78,label:'overview.coolant',category:'temperature',signals:[['engine_coolant_temperature','coolant_temp'],['engine_oil_temperature']]},
      {id:'air',x:76,y:22,label:'category.air',category:'air',signals:[['mass_airflow','maf'],['intake_air_temperature']]},
      {id:'pressure',x:57,y:52,label:'overview.pressure',category:'pressure',signals:[['intake_manifold_pressure','intake_pressure']]},
      {id:'electrical',x:25,y:66,label:'category.electrical',category:'electrical',signals:[['ecu_voltage','module_voltage']]},
    ],
  },
  'dv6-hdi-reference': {
    image:'./vehicle-assets/peugeot-208-1.6hdi/engine.png',aspectRatio:'476 / 473',title:'1.6 HDi · DV6',referenceKey:'dashboard.dv6_reference',
    match:peugeotFieldMatch,
    // These are reading-group markers, not verified component coordinates.
    hotspots:[
      {id:'core',x:46,y:46,label:'identity.engine',category:'engine',signals:[['engine_speed'],['engine_load_calculated','engine_load']]},
      {id:'cooling',x:24,y:70,label:'overview.coolant',category:'temperature',signals:[['engine_coolant_temperature','coolant_temp'],['engine_oil_temperature']]},
      {id:'air',x:24,y:22,label:'category.air',category:'air',signals:[['mass_airflow','maf'],['intake_air_temperature']]},
      {id:'pressure',x:76,y:29,label:'overview.pressure',category:'pressure',signals:[['intake_manifold_pressure','intake_pressure']]},
      {id:'electrical',x:80,y:66,label:'category.electrical',category:'electrical',signals:[['ecu_voltage','module_voltage']]},
    ],
  }
});
export function resolveDashboardAssets(status,vehicle,assessable) {
  if(status!=='live'||!assessable||!vehicle)return null;
  const recorded=vehicle.source==='recorded_audi_q3_acceptance_fixture' && vehicle.source_type==='dataset_replay' && vehicle.candidate_profile_id==='audi_q3_8u_cuwa_edc17c64' && vehicle.manufacturer==='Audi' && vehicle.model==='Q3';
  const verified=vehicle.identity_verified===true && vehicle.identity_status==='identified';
  const pack=recorded?VEHICLE_PACKS[0]:VEHICLE_PACKS.find(p=>(verified||p.fieldCandidate)&&p.match(vehicle));
  if(!pack)return null;
  const engine=ENGINE_PACKS[pack.enginePack];
  return {...pack,engine:engine&&(recorded||engine.match(vehicle))?engine:null,recorded,provisional:!!pack.fieldCandidate};
}
export function dashboardReading(signals,names) {
  for(const name of names) {
    const s=signals.find(s=>s.mnemonic===name && s.source==='obd' && !s.profile && s.value!==null && s.value!==undefined && s.value!=='' && Number.isFinite(Number(s.value)));
    if(s)return s;
  }
  return null;
}


// Dashboard-only fallback for the exact field-matched Audi. The native marker
// attests to the loaded decoder contract, including scale, offset and address.
export function visualDashboardReading(signals,names,vehicle,now=Date.now()) {
  const fresh=signals.filter(s=>s?.availability!=='stale'&&Number(s.updated_at)>0&&Number(s.updated_at)<=now&&now-Number(s.updated_at)<=30000);
  const standard=dashboardReading(fresh,names);
  if(standard)return standard;
  if(vehicle?.identity_verified!==true||vehicle.identity_status!=='identified'||vehicle.manufacturer!=='Audi'||vehicle.model!=='Q3'||vehicle.engine_code!=='CUWA'||vehicle.profile_match_status!=='calibration_matched'||vehicle.calibration_id!=='04L016BH2916BEAK')return null;
  const voltage=names.some(n=>n==='ecu_voltage'||n==='module_voltage');
  const oil=names.includes('engine_oil_temperature');
  const rule=voltage?{key:'candidate_did_7e0_105e',pid:0x105e,unit:'V',evidence:'field_correlated_voltage',min:0,max:40}:oil?{key:'candidate_oil_temperature',pid:0x11be,unit:'°C',evidence:'reference_candidate_oil',min:-40,max:180}:null;
  if(!rule)return null;
  const reading=fresh.find(s=>s.source==='obd'&&s.profile==='EA288_CUWA_candidate'&&s.ecu_address==='7E0'&&s.pid===rule.pid&&s.mnemonic===rule.key&&s.unit===rule.unit&&s.dashboard_evidence===rule.evidence&&s.availability==='measured'&&typeof s.value==='number'&&Number.isFinite(s.value)&&s.value>=rule.min&&s.value<=rule.max);
  return reading?{...reading,visualProvenance:voltage?'field_correlated':'candidate'}:null;
}
