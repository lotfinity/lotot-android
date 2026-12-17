import test from 'node:test';
import assert from 'node:assert/strict';
import {existsSync} from 'node:fs';
import {resolveDashboardAssets,dashboardReading,visualDashboardReading,VEHICLE_PACKS,ENGINE_PACKS} from './dashboardAssets.js';
const audi={manufacturer:'Audi',model:'Q3',vin:'WAUZZZ8U0GR123456',identity_verified:true,identity_status:'identified',engine_family:'EA288',engine_code:'CUWA',profile_match_status:'calibration_matched'};
test('verified first generation Audi Q3 selects original vehicle and engine assets',()=>{
 const p=resolveDashboardAssets('live',audi,true);assert.equal(p.id,'audi-q3-8u');assert.ok(p.engine);assert.equal(p.engine.hotspots.length,5);
});
test('vehicle with known exterior but unconfirmed engine uses exterior only',()=>assert.equal(resolveDashboardAssets('live',{...audi,engine_code:'unknown'},true).engine,null));
test('unsupported, uncertain, disconnected, generic demos and other generations retain standard dashboard',()=>{
 for(const [status,v,available] of [['live',{...audi,manufacturer:'Peugeot',model:'208'},true],['live',{...audi,vin:'WAUZZZF30GR123456'},true],['live',{...audi,identity_verified:false},true],['live',{...audi,identity_status:'reading'},true],['live',audi,false],['lost',audi,true],['demo',audi,true],['offline',audi,true]])assert.equal(resolveDashboardAssets(status,v,available),null);
});
test('only explicit Audi recorded fixture can bypass verified VIN; provenance retained',()=>{
 const v={manufacturer:'Audi',model:'Q3',candidate_profile_id:'audi_q3_8u_cuwa_edc17c64',source_type:'dataset_replay',source:'recorded_audi_q3_acceptance_fixture'};
 assert.equal(resolveDashboardAssets('live',v,true).recorded,true);assert.equal(resolveDashboardAssets('live',{...v,source:'unknown'},true),null);
});
test('all registered images exist in the Android UI public asset directory',()=>{
 for(const p of VEHICLE_PACKS)assert.ok(existsSync(new URL('../public/'+p.front.slice(2),import.meta.url)));
 for(const e of Object.values(ENGINE_PACKS))assert.ok(existsSync(new URL('../public/'+e.image.slice(2),import.meta.url)));
});
test('zero is real, missing is null, phone and unverified candidate formulas are not used',()=>{
 const s={source:'obd',mnemonic:'engine_speed',value:0};
 assert.equal(dashboardReading([s],['engine_speed']).value,0);
 for(const a of [[],[{...s,source:'gps'}],[{...s,profile:'candidate'}],[{...s,value:null}],[{...s,value:''}]])assert.equal(dashboardReading(a,['engine_speed']),null);
});
const psa={identity_status:'partial',identity_verified:false,candidate_profile_id:'peugeot_208_edc17c10_br2',profile_match_status:'field_calibration_candidate',calibration_id:'9691319799',modules:{'7E8':{calibration_1:'9691319799'}}};
test('observed Peugeot calibration selects a provisional 208 visual pack with DV6 illustration',()=>{
 const p=resolveDashboardAssets('live',psa,true);assert.equal(p.id,'peugeot-208-1.6hdi');assert.equal(p.provisional,true);assert.equal(p.engine.title,'1.6 HDi · DV6');assert.equal(p.engine.hotspots.length,5);
});
test('conflicting vehicle identity or incomplete calibration does not select Peugeot artwork',()=>{
 for(const v of [{...psa,manufacturer:'Citroën'},{...psa,model:'Expert'},{...psa,vin:'WAUZZZ8U0GR123456'},{...psa,vin_synthetic:true},{...psa,calibration_id:'other'},{...psa,modules:{}},{...psa,identity_status:'reading'}])assert.equal(resolveDashboardAssets('live',v,true),null);
 for(const mode of ['demo','offline','connecting','lost'])assert.equal(resolveDashboardAssets(mode,psa,true),null);
 assert.equal(resolveDashboardAssets('live',psa,false),null);
});

const fieldAudi={...audi,calibration_id:'04L016BH2916BEAK'};
const v189={source:'obd',profile:'EA288_CUWA_candidate',ecu_address:'7E0',pid:0x105e,mnemonic:'candidate_did_7e0_105e',unit:'V',dashboard_evidence:'field_correlated_voltage',availability:'measured',value:12.3,updated_at:99000};
test('field correlated Audi voltage fallback, standard priority and exact identity',()=>{
 const names=['ecu_voltage','module_voltage'];
 assert.equal(visualDashboardReading([v189],names,fieldAudi,100000).value,12.3);
 const normal={source:'obd',mnemonic:'ecu_voltage',value:14.2,unit:'V',updated_at:99500,availability:'measured'};
 assert.equal(visualDashboardReading([v189,normal],names,fieldAudi,100000),normal);
 for(const signal of [{...v189,ecu_address:'7E1'},{...v189,dashboard_evidence:undefined},{...v189,updated_at:1},{...v189,updated_at:100001},{...v189,unit:'mV'},{...v189,value:null},{...v189,availability:'stale'}])assert.equal(visualDashboardReading([signal],names,fieldAudi,100000),null);
 assert.equal(visualDashboardReading([v189],names,{...fieldAudi,calibration_id:'other'},100000),null);
 assert.equal(visualDashboardReading([v189],['fuel_level'],fieldAudi,100000),null);
 assert.equal(dashboardReading([v189],names),null);
});
test('oil fallback remains explicitly provisional',()=>{
 const oil={...v189,pid:0x11be,mnemonic:'candidate_oil_temperature',unit:'°C',value:28.3,dashboard_evidence:'reference_candidate_oil'};
 assert.equal(visualDashboardReading([oil],['engine_oil_temperature'],fieldAudi,100000).visualProvenance,'candidate');
});
