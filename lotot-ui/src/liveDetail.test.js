import test from 'node:test';
import assert from 'node:assert/strict';
import {measurementModule,groupModules,windowStats} from './liveDetail.js';
const vag=(addr)=>({source:'obd',profile:'EA288_CUWA_candidate',ecu_address:addr});
test('module addresses scoped to manufacturer profile; standard ECU origin is not invented',()=>{
 assert.equal(measurementModule({source:'obd',pid:12}),null);
 assert.equal(measurementModule(vag('714')).kind,'cluster');
 assert.equal(measurementModule(vag('713')).kind,'abs');
 assert.equal(measurementModule({...vag('714'),profile:'other'}).kind,'unknown');
 assert.equal(measurementModule({source:'obd',profile:'EDC17C10_BR2_candidate',ecu_address:'688'}).kind,'engine');
 assert.deepEqual(groupModules([vag('714'),vag('7E0'),vag('7E0'),vag('7E1')]).map(g=>[g.kind,g.signals.length]),[['engine',2],['transmission',1],['cluster',1]]);
});
test('window stats use actual finite timestamped samples, preserve zero and exclude stale/future',()=>{
 assert.deepEqual(windowStats([{t:80,v:0},{t:90,v:4},{t:100,v:8},{t:101,v:900},{t:60,v:99},{t:95,v:NaN}],100,30),{count:3,min:0,max:8,mean:4});
 assert.deepEqual(windowStats([],100,30),{count:0,min:null,max:null,mean:null});
});
