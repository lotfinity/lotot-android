import test from 'node:test';
import assert from 'node:assert/strict';
import {vehiclePresentation} from './vehiclePresentation.js';
const n=100000, ecu={source:'obd', value:0, updated_at:n-2000}, phone={source:'motion',value:1,updated_at:n};
test('fresh zero reading is genuine ECU evidence',()=>assert.equal(vehiclePresentation('live',[ecu],n).kind,'ecu_online'));
test('phone or stale data cannot imply ECU online or assessable',()=>{ for (const s of [[phone],[{...ecu,updated_at:n-31000}],[{...ecu,value:null}]]) {const v=vehiclePresentation('live',s,n);assert.equal(v.kind,'ecu_wait');assert.equal(v.assessable,false);} });
test('transport state overrides retained vehicle observations',()=>{assert.equal(vehiclePresentation('lost',[ecu],n).kind,'retry');assert.equal(vehiclePresentation('lost',[ecu],n).ecu.length,0);assert.equal(vehiclePresentation('offline',[ecu,phone],n).kind,'phone_only');assert.equal(vehiclePresentation('connecting',[ecu],n).assessable,false);});
test('demo stays identified as simulated',()=>assert.equal(vehiclePresentation('demo',[ecu],n).simulated,true));
