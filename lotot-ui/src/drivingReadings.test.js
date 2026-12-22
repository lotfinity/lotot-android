import test from 'node:test';
import assert from 'node:assert/strict';
import {drivingReadings,readingSlots,toggleDrivingPin} from './drivingReadings.js';
const now=20000;
const s=(mnemonic,pid=1,extra={})=>({source:'obd',mnemonic,pid,value:0,updated_at:now,unit:'%',...extra});
test('fresh verified ECU readings only; excludes permanent instruments',()=>{
 const a=drivingReadings([s('engine_speed',12),s('vehicle_speed',13),s('fuel_level',47),s('ecu_voltage',66),s('oil',92),s('oil',92),s('bad',9,{validation:'response_valid_formula_unverified'}),s('stale',8,{updated_at:1000}),s('future',8,{updated_at:now+2000}),s('phone',8,{source:'gps'}),s('verified_extra',1,{profile:'test',validation:'verified'})],now);
 assert.deepEqual(a.map(x=>x.mnemonic),['oil','verified_extra']);
});
test('maximum four pins, fifth slot always rotates, missing pins never fabricate readings',()=>{
 let pins=[];for(const key of ['a','b','c','d','e'])pins=toggleDrivingPin(pins,key);
 assert.deepEqual(pins,['a','b','c','d']);
 const r=readingSlots([s('a'),s('e'),s('f')],pins);
 assert.equal(r.slots,1);assert.equal(r.fixed[1].signal,undefined);assert.deepEqual(r.rotating.map(s=>s.mnemonic),['e','f']);
 assert.deepEqual(toggleDrivingPin(pins,'b'),['a','c','d']);
});
