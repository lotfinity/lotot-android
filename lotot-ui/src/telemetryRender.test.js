import test from 'node:test';
import assert from 'node:assert/strict';
import {mergeChangedReadings} from './telemetryRender.js';
test('unchanged parked fast samples retain object identity',()=>{
 const a={vehicle_speed:0,engine_rpm:0,maf:1.2};
 assert.strictEqual(mergeChangedReadings(a,{vehicle_speed:0,engine_rpm:0}),a);
});
test('changed speed/rpm preserved immediately, including zero and null',()=>{
 const a={vehicle_speed:12,engine_rpm:850,maf:1.2};
 const b=mergeChangedReadings(a,{vehicle_speed:0,engine_rpm:null});
 assert.deepEqual(b,{vehicle_speed:0,engine_rpm:null,maf:1.2});
 assert.notStrictEqual(b,a);
});
