import test from 'node:test';
import assert from 'node:assert/strict';
import {currentEcuObservations} from './connectionVerification.js';
test('verification requires current fresh ECU response after attempt',()=>{
 const signals=[{source:'obd',value:0,updated_at:1000},{source:'obd',value:12,updated_at:500},{source:'gps',value:20,updated_at:1000},{source:'obd',value:12,updated_at:90000},{source:'obd',value:1,updated_at:1000,availability:'stale'}];
 assert.equal(currentEcuObservations('live',signals,900,1100).length,1);
 assert.equal(currentEcuObservations('lost',signals,900,1100).length,0);
 assert.equal(currentEcuObservations('live',signals,0,1100).length,0);
 assert.equal(currentEcuObservations('live',signals,900,21000).length,0);
});
