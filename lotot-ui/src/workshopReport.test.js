import test from 'node:test';
import assert from 'node:assert/strict';
import { workshopSnapshot, workshopReport, compareWorkshopReading, workshopSessionKey, workshopProvenance } from './workshopReport.js';
const now=100000,start=90000;
function input(){
return {status:'live',connected:{medium:'classic',address:'AA:BB:CC:DD:EE:FF'},presentation:{assessable:true},
 vehicle:{manufacturer:'Audi',model:'Q3',model_year:2014,vin:'WAUZZZ8U9FR123456',profile_match_status:'calibration_matched'},
 signals:[
 {key:'RPM',source:'obd',unit:'rpm',value:811,updated_at:99500},
 {key:'VAG_7E0_1234',source:'obd',profile:'EA288',ecu_address:'7E0',unit:'kPa',value:101,updated_at:99400},
 {key:'VIN',source:'obd',value:123,updated_at:99500},
 {key:'GPS_LAT',source:'gps',unit:'deg',value:41,updated_at:99500},
 {key:'stale',source:'obd',value:7,updated_at:80000},
 {key:'old_session',source:'obd',value:7,updated_at:89900},
 {key:'future',source:'obd',value:7,updated_at:999999},
 {key:'RPM',source:'obd',unit:'rpm',value:800,updated_at:99000},
 {key:'empty',source:'obd',value:'',updated_at:99500},
 ],diagnostics:{scan_status:'ready',scanned_at:95000,dtcs:[{code:'P0401',description:'private text'},{code:'P0401'}]}};
}
test('counts only freshly observed ECU values, deduplicates and suppresses private fields',()=>{
 const r=workshopReport(input(),start,[],now);
 assert.deepEqual(r.observed_counts,{standard:1,enhanced:1});assert.equal(r.readings[0].value,811);
 assert.equal(r.readings[1].formula_status,'candidate_not_validated');
 assert.deepEqual(r.scan.codes,['P0401']);
 const raw=JSON.stringify(r);assert.ok(!raw.includes('WAUZZZ')&&!raw.includes('AA:BB')&&!raw.includes('GPS_LAT')&&!raw.includes('private text'));
});
test('offline, disconnected, not assessable and pre-consent sessions cannot produce reports',()=>{
 for(const patch of [{status:'lost'},{connected:null},{presentation:{assessable:false}}])assert.equal(workshopReport({...input(),...patch},start,[],now),null);
 assert.equal(workshopReport(input(),0,[],now),null);
});
test('stale fault state is not a clean scan',()=>{
 const x=input();x.diagnostics.scanned_at=1000;
 assert.deepEqual(workshopSnapshot(x,start,now).scan,{state:'not_observed',codes:[]});
 x.diagnostics={scan_status:'failed',scanned_at:99000,dtcs:[]};
 assert.equal(workshopSnapshot(x,start,now).scan.state,'observed_incomplete');
});
test('simulation and unknown network sources are never labeled direct adapters',()=>{
 assert.equal(workshopProvenance({...input(),status:'demo'}),'simulation');
 assert.equal(workshopProvenance({...input(),vehicle:{vin_synthetic:true}}),'simulation');
 assert.equal(workshopProvenance({...input(),connected:{medium:'network',address:'localhost:1234'}}),'network_unverified');
 assert.equal(workshopProvenance(input()),'direct_adapter');
});
test('professional comparisons use same unit, preserve measured value and cannot validate automatically',()=>{
 const row=workshopSnapshot(input(),start,now).readings[0];
 const c=compareWorkshopReading(row,810);assert.equal(c.lototi_value,811);assert.equal(c.reference_value,810);assert.match(c.reference_basis,/not_independently_verified/);
});
test('comparison rejects invalid values, accepts finite references and identifies reconnect',()=>{
 const row=workshopSnapshot(input(),start,now).readings[0];
 assert.equal(compareWorkshopReading(row,''),null);assert.equal(compareWorkshopReading(row,'NaN'),null);
 const c=compareWorkshopReading(row,810);assert.equal(c.difference,-1);assert.equal(c.unit,'rpm');
 assert.notEqual(workshopSessionKey(input()),workshopSessionKey({...input(),status:'lost'}));
});
