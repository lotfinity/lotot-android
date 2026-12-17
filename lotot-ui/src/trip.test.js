import {test} from 'node:test';
import assert from 'node:assert/strict';
import {currentPosition,gpsFix,places,parseRoute,routeUrl} from './trip.js';
test('GPS accepts fresh matched phone fixes only',()=>{
 const s=['LATITUDE','LONGITUDE'].map((k,i)=>({mnemonic:'GPS_'+k,value:41-i*12,source:'gps',updated_at:5000}));
 assert.deepEqual(gpsFix(s,5100),[41,29]);
 assert.equal(gpsFix(s,36000),null);
 for(const change of [{source:'obd'},{simulated:true},{updated_at:4999},{value:null},{value:91}])assert.equal(gpsFix([{...s[0],...change},s[1]],5100),null);
});
test('GeoJSON point order, deduplication and malformed positions',()=>{
 const f={properties:{name:'Test'},geometry:{coordinates:[29,41]}};
 assert.deepEqual(places({features:[f,f,{properties:{name:'Missing'}}]}),[{name:'Test',point:[41,29]}]);
});
test('route geometry, distance and time come from road response',()=>{
 assert.match(routeUrl([41,29],[40,30]),/29.00000,41.00000;30.00000,40.00000/);
 assert.deepEqual(parseRoute({code:'Ok',routes:[{geometry:{coordinates:[[29,41],[30,40]]},distance:12400,duration:610}]}),{km:12.4,minutes:10,line:[[41,29],[40,30]]});
 assert.throws(()=>parseRoute({code:'NoRoute'}));
 assert.throws(()=>routeUrl([1,222],[41,29]));
});

test('authoritative native fix changes country and expires, including debug mock',()=>{
 const gps={enabled:true,permission_granted:true,fix:{latitude:36.161439,longitude:5.39875,observedAt:5000,mock:true}};
 assert.deepEqual(currentPosition(gps,5001),[36.161439,5.39875]);
 assert.deepEqual(currentPosition({...gps,fix:{...gps.fix,latitude:41,longitude:29,observedAt:6000}},6001),[41,29]);
 assert.equal(currentPosition(gps,35001),null);assert.equal(currentPosition({...gps,permission_granted:false},5001),null);
});
