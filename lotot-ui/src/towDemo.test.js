import {test} from 'node:test';
import assert from 'node:assert/strict';
import {fleetAnchor,DEMO_TOW_DB,nearbyTow,demoFleet,kmBetween,mapBusiness} from './towDemo.js';
const DEMO_CITY=[36.161439,5.39875];
test('demo fleet is fictional, available only, geographically ranked',()=>{
 const x=nearbyTow(DEMO_CITY,100000);
 assert.equal(DEMO_TOW_DB.length,8);assert.equal(x.length,6);
 assert.ok(x.every(d=>d.status==='available'&&d.source==='demo'&&d.contact.kind==='demo'&&!d.contact.phone&&d.distanceKm<10));
 assert.ok(x.every((d,i)=>!i||d.distanceKm>=x[i-1].distanceKm));
 for(const fix of [[36.75,3.05],[41.002,28.64],[-33.9,151.2]]){const list=nearbyTow(fix,100000);assert.equal(list.length,6);assert.ok(list.every(d=>d.distanceKm<6&&d.rating>=4.5));}assert.deepEqual(nearbyTow(null),[]);
});
test('positions move without inventing actual tracking',()=>{
 assert.notDeepEqual(demoFleet(DEMO_CITY,100000)[0].point,demoFleet(DEMO_CITY,115000)[0].point);
 assert.deepEqual(demoFleet(DEMO_CITY,100000)[3].point,demoFleet(DEMO_CITY,115000)[3].point);
 assert.equal(kmBetween(DEMO_CITY,DEMO_CITY),0);
});
test('business route targets are validated, phone actions bounded',()=>{
 assert.equal(mapBusiness({title:'x',latitude:99,longitude:3}),null);
 assert.equal(mapBusiness({title:'x',latitude:36,longitude:5,phone:'javascript:x'}).phone,null);
 assert.equal(mapBusiness({title:'x',latitude:36,longitude:5,phone:'+213 555 123 456'}).phone,'+213555123456');
});

test('anchor stays stable during local driving and relocates with GPS',()=>{const a=DEMO_CITY;assert.equal(fleetAnchor(a,[36.162,5.398]),a);assert.deepEqual(fleetAnchor(a,[36.75,3.05]),[36.75,3.05]);assert.equal(fleetAnchor(a,null),null);});
