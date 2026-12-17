import test from 'node:test';
import assert from 'node:assert/strict';
import {vehicleOperatingState,autoDrivingStep,integrateSample,drivingPreference,drivingExitAllowed} from './drivingState.js';
const sig=(pid,value,t=10000)=>({pid,value,unit:pid===12?'rpm':'km/h',updated_at:t,source:'obd'});
const state=(r,s,t=10000)=>vehicleOperatingState('live',[sig(12,r,t),sig(13,s,t)],t);
test('distinguishes stationary off, cranking, idle and moving',()=>{assert.equal(state(0,0).kind,'stationary_off');assert.equal(state(220,0).kind,'starting');assert.equal(state(830,0).kind,'idle');assert.equal(state(1800,50).kind,'moving');});
test('missing stale invalid or phone telemetry never implies ignition off',()=>{assert.equal(vehicleOperatingState('lost',[sig(12,0),sig(13,0)],10000).kind,'unknown');assert.equal(vehicleOperatingState('live',[sig(12,0,1000),sig(13,0)],10000).kind,'unknown');assert.equal(vehicleOperatingState('live',[sig(12,0),{...sig(13,0),source:'gps'}],10000).kind,'unknown');assert.equal(state(0,50).kind,'unknown');});
test('requires sustained independent samples, no reopen after manual exit until stopped',()=>{let p=autoDrivingStep(null,state(1800,50),10000,true,true);p=autoDrivingStep(p,state(1800,50),12000,true,true);assert.equal(p.opened,false);p=autoDrivingStep(p,state(1800,50,13000),13000,true,true);assert.equal(p.opened,true);p=autoDrivingStep(p,state(0,0,14000),14000,true,true);p=autoDrivingStep(p,state(0,0,35000),35000,true,true);assert.equal(p.opened,false);});
test('technical preference and unavailable foreground block entry',()=>{assert.equal(autoDrivingStep(null,state(1800,50),10000,false,true).opened,false);assert.equal(autoDrivingStep(null,state(1800,50),10000,true,false).opened,false);});
test('integrates samples once without bridging missing telemetry',()=>{let p=integrateSample(null,sig(13,60,1000));p=integrateSample(p,sig(13,60,7000));assert.equal(p.total,.1);assert.equal(integrateSample(p,sig(13,60,7000)).total,.1);p=integrateSample(p,null);assert.equal(integrateSample(p,sig(13,60,9000)).total,.1);});

test('accepts subsecond clock tick lag but rejects implausible future samples',()=>{assert.equal(vehicleOperatingState('live',[sig(12,800,10500),sig(13,20,10600)],10000).kind,'moving');assert.equal(vehicleOperatingState('live',[sig(12,800,15000),sig(13,20,15000)],10000).kind,'unknown');});

test('auto default preserves explicit user preference',()=>{
  assert.equal(drivingPreference(null),'auto');assert.equal(drivingPreference('manual'),'manual');assert.equal(drivingPreference('technical'),'technical');
});
test('creeping, coasting and missing RPM trigger on two newer verified speed samples',()=>{
  for(const rpm of [0,220,830,null]){
    const sample=t=>vehicleOperatingState('live',[...(rpm===null?[]:[sig(12,rpm,t)]),sig(13,1,t)],t);
    let p=autoDrivingStep(null,sample(10000),10000,true,true);
    p=autoDrivingStep(p,sample(10000),11000,true,true);assert.equal(p.opened,false);
    p=autoDrivingStep(p,sample(11000),11000,true,true);assert.equal(p.opened,true);
  }
});
test('locked through transient stops and unknown data; parked exit rearms next motion',()=>{
  let p=autoDrivingStep(null,state(830,2,10000),10000,true,true);
  p=autoDrivingStep(p,state(830,2,11000),11000,true,true);
  assert.equal(drivingExitAllowed(state(830,2,11000),p,11000,'live'),false);
  p=autoDrivingStep(p,state(830,0,12000),12000,true,true);
  p=autoDrivingStep(p,state(830,0,20000),20000,true,true);
  assert.equal(p.opened,true);assert.equal(drivingExitAllowed(state(830,0,20000),p,20000,'live'),false);
  const unknown=vehicleOperatingState('live',[],21000);
  p=autoDrivingStep(p,unknown,21000,true,true);
  assert.equal(drivingExitAllowed(unknown,p,21000,'live'),false);
  assert.equal(drivingExitAllowed(unknown,p,21000,'lost'),true);
  p=autoDrivingStep(p,state(830,0,22000),22000,true,true);
  p=autoDrivingStep(p,state(830,0,32000),32000,true,true);
  assert.equal(drivingExitAllowed(state(830,0,32000),p,32000,'live'),true);
  // User closes at a verified stop, then moves again.
  p=autoDrivingStep(null,state(830,1,33000),33000,true,true);
  p=autoDrivingStep(p,state(830,1,34000),34000,true,true);
  assert.equal(p.opened,true);
});
test('fresh speed requires ECU source, distinct newer timestamps, foreground',()=>{
  const x=t=>vehicleOperatingState('live',[{...sig(13,30,t),source:'gps'}],t);
  let p=autoDrivingStep(null,x(10000),10000,true,true);p=autoDrivingStep(p,x(12000),12000,true,true);assert.equal(p.opened,false);
  p=autoDrivingStep(null,state(800,3,11000),11000,true,true);
  p=autoDrivingStep(p,state(800,3,10000),12000,true,true);assert.equal(p.opened,false);
  p=autoDrivingStep(p,state(800,3,13000),13000,true,false);assert.equal(p.opened,false);
});
