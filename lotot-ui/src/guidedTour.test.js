import test from 'node:test';
import assert from 'node:assert/strict';
import {TOUR_STEPS,shouldOfferTour,tourSafe,spotlightRect,readTourState,writeTourState} from './guidedTour.js';
test('fresh installations only; pending resumes, completion or skip persists',()=>{
 assert.equal(shouldOfferTour(false,''),true);
 assert.equal(shouldOfferTour(true,''),false);
 assert.equal(shouldOfferTour(true,'pending'),true);
 assert.equal(shouldOfferTour(false,'done'),false);
 assert.equal(shouldOfferTour(false,'skipped'),false);
 const s=new Map();const storage={getItem:k=>s.get(k),setItem:(k,v)=>s.set(k,v)};
 writeTourState(storage,'done');assert.equal(readTourState(storage),'done');
});
test('no tour during driving dashboard or motion',()=>{
 for(const d of [{open:true},{motionLocked:true},{state:{kind:'moving'}},{state:{kind:'creeping'}}])assert.equal(tourSafe(d),false);
 assert.equal(tourSafe({state:{kind:'stationary_off'}}),true);
});
test('spotlight clipped to viewport, unique steps',()=>{
 assert.deepEqual(spotlightRect({left:0,top:5,right:100,bottom:50,width:100,height:45},100,200),{x:0,y:0,width:100,height:55});
 assert.equal(spotlightRect(null,100,200),null);
 assert.equal(new Set(TOUR_STEPS.map(s=>s.id)).size,8);
});
