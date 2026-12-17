import test from 'node:test';import assert from 'node:assert/strict';
import {collectStats,dayKey,eligibleVehicle,metricSample,summarizeDays,splitInterval,weekStart,fuelCostSummary} from './driveStatistics.js';
const sample=(t,value)=>({updated_at:t,value});
test('deduplicate timestamps; never bridge gaps; preserve zero and observed peak',()=>{
 let t=new Date(2026,11,15,12).getTime(),r=collectStats({}, {},sample(t,60),sample(t,6));
 r=collectStats(r.days,r.prev,sample(t+6000,60),sample(t+6000,6));
 const sum=summarizeDays(r.days,[dayKey(t)]);assert.ok(Math.abs(sum.distance-.1)<1e-9);assert.ok(Math.abs(sum.fuel-.01)<1e-9);assert.equal(sum.peak,60);assert.equal(sum.consumption,null);
 let same=collectStats(r.days,r.prev,sample(t+6000,60),sample(t+6000,6));assert.equal(same.days,r.days);
 let gap=collectStats(r.days,r.prev,sample(t+30000,100),sample(t+30000,10));assert.equal(summarizeDays(gap.days,[dayKey(t)]).distance,sum.distance);
});
test('split midnight precisely and sum same paired fuel distance',()=>{
 let t=new Date(2026,11,15,23,59,58).getTime(),r=collectStats({}, {},sample(t,36),sample(t,3.6));
 r=collectStats(r.days,r.prev,sample(t+4000,36),sample(t+4000,3.6));
 assert.equal(Object.keys(r.days).length,2);
 for(const d of Object.values(r.days)){assert.ok(Math.abs(d.km-.02)<1e-10);assert.ok(Math.abs(d.litres-.002)<1e-10);}
 assert.equal(new Date(weekStart(t)).getDay(),1);
});
test('known simulated and unverified sources cannot enter real history',()=>{
 const ctx={status:'live',vehicle:{identity_verified:true,identity_status:'identified',vin:'WAUZZZ8U0FA000000'}};
 assert.ok(eligibleVehicle(ctx));assert.equal(eligibleVehicle({...ctx,status:'demo'}),false);assert.equal(eligibleVehicle({...ctx,dynamicAudiLab:true}),false);
 const now=10000,s={source:'obd',pid:13,value:0,unit:'km/h',availability:'measured',updated_at:now};
 assert.equal(metricSample([s],13,now,350,['km/h']),s);
 assert.equal(metricSample([{...s,profile:'candidate'}],13,now,350,['km/h']),null);
});

test('fuel price and manual estimates never substitute for measured consumption',()=>{
 assert.deepEqual(fuelCostSummary({distance:120,fuel:6},45,7),{measured:270,estimated:8.4,estimatedCost:378});
 assert.deepEqual(fuelCostSummary({distance:120,fuel:null},45,7),{measured:null,estimated:8.4,estimatedCost:378});
 assert.deepEqual(fuelCostSummary({distance:null,fuel:null},45,7),{measured:null,estimated:null,estimatedCost:null});
});
test('weekly aggregation sums covered intervals and identifies longest day',()=>{
 const base={speedMs:3600000,movingMs:3600000,fuelMs:3600000,litres:6,fuelKm:100,peak:100};
 const days={'2026-12-14':{...base,km:100},'2026-12-15':{...base,km:150,peak:120}};
 const r=summarizeDays(days,Object.keys(days));assert.equal(r.distance,250);assert.equal(r.fuel,12);assert.equal(r.consumption,6);assert.equal(r.peak,120);assert.deepEqual(r.best,{date:'2026-12-15',km:150});
});
