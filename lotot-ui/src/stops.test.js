import test from 'node:test';
import assert from 'node:assert/strict';
import {shortlist,ranked,roadStop,viaUrl,tripDraft} from './stops.js';
const route={km:100,minutes:90,line:[[40,29],[40,30]]};
const rows=[[40,29.25,'A','yes'],[40.001,29.25,'duplicate'],[40,29.8,'B','no'],[41,29.1,'distant']];
test('bounded candidates, diesel tags, distance and clustering',()=>{
 assert.equal(shortlist(route,rows,null).length,2);
 assert.equal(shortlist(route,rows,0).length,0);
 assert.equal(shortlist(route,rows,30)[0].name,'A');
 assert.equal(shortlist(route,rows,null,true).length,1);
 assert.equal(shortlist(route,rows,10).length,0);
});
test('recheck actual road distance, unavailable routes and snapped points',()=>{
 const s=shortlist(route,rows,30)[0];
 const data={code:'Ok',routes:[{distance:102000,duration:5700,geometry:{coordinates:[[29,40],[30,40]]},legs:[{distance:31000},{distance:71000}]}],waypoints:[{},{location:[29.25,40]}]};
 const result=roadStop(route,s,data);
 assert.equal(result.extra,2);assert.equal(result.at,31);
 assert.equal(result.minutes,5);assert.deepEqual(ranked([result],30),[]);
 assert.equal(ranked([result,{...result,extra:1}],null)[0].extra,1);
 assert.match(viaUrl(route,s),/29.25000,40.00000/);
 data.waypoints[1].location=[30,41];assert.equal(roadStop(route,s,data),null);
});
test('trip draft excludes identifiers, place names and exact coordinates',()=>{
 const text=tripDraft({...route,vin:'SECRET'}, {available:10,range:80},[{name:'SECRET',point:[1.234,2.345],at:52,extra:1}],'TRY','en');
 assert.doesNotMatch(text,/SECRET|1\.234|2\.345|undefined|NaN/);
 assert.match(text,/52.0 km/);
});
