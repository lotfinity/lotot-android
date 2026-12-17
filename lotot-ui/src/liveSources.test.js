import test from 'node:test';
import assert from 'node:assert/strict';
import {liveSource,readingsForSource,liveSourceCounts} from './liveSources.js';
test('standard, enhanced, phone and unknown are mutually exclusive',()=>{
 const rows=[{source:'obd',pid:12},{source:'obd',profile:'EA288_CUWA_candidate',pid:4190,dashboard_evidence:'field_correlated_voltage'},{source:'obd',profile:'EDC17C10_BR2_candidate',lid:12},{source:'gps'},{source:'motion'},{source:'other'}];
 assert.deepEqual(liveSourceCounts(rows),{standard:1,enhanced:2,phone:2,other:1});
 assert.deepEqual(readingsForSource(rows,'enhanced'),rows.slice(1,3));
 assert.deepEqual(readingsForSource(rows,'standard'),rows.slice(0,1));
});
test('validated manufacturer value remains enhanced; unknown never becomes standard',()=>{
 assert.equal(liveSource({source:'obd',dashboard_evidence:'field_correlated_voltage'}),'enhanced');
 assert.equal(liveSource({source:'gps',profile:'anything'}),'phone');
 assert.equal(liveSource({pid:12}),'other');
});
