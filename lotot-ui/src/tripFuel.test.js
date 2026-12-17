import test from 'node:test';
import assert from 'node:assert/strict';
import {forecast,decimal,drivingAverage,fuelData} from './tripFuel.js';
const missing={level:null,drive:null};
const series=(v,start=0,count=25)=>Array.from({length:count},(_,i)=>({t:start+i*5000,v}));
test('manual route and reserve in litres',()=>{
 const x=forecast(250,{avg:'6,4',tank:'50',reserve:'5',price:'45.5'},{level:50});
 assert.equal(x.needed,16);assert.equal(x.available,25);assert.equal(x.cost,728);
 assert.equal(x.range,312.5);assert.equal(x.balance,9);assert.equal(x.add,0);
});
test('percentage is unusable without capacity, litres override gauge',()=>{
 assert.equal(forecast(100,{avg:'5'},{level:50}).range,null);
 assert.equal(forecast(100,{avg:'5',litres:'0'},{level:50}).add,5);
 assert.equal(forecast(100,{avg:'5',tank:'50'},{level:0}).range,0);
});
test('shortfall including reserve and impossible single tank leg',()=>{
 const x=forecast(1000,{avg:'7',tank:'60',litres:'40',reserve:'4'},missing);
 assert.equal(x.add,34);assert.equal(x.stop,true);
 assert.equal(forecast(100,{avg:'7',litres:'8',reserve:'3'},missing).add,2);
});
test('unknowns do not become zero; invalid fields do not fall back',()=>{
 const x=forecast(50,{},missing);
 for(const k of ['add','needed','range','balance','cost'])assert.equal(x[k],null);
 assert.deepEqual(forecast(10,{tank:'50',litres:'70'},missing).invalid,['litres']);
 assert.deepEqual(forecast(10,{avg:'0'},{drive:{avg:5}}).invalid,['avg']);
 assert.equal(decimal('٦٫٥',100),6.5);assert.equal(decimal('-1',100),null);
});
test('stationary, sparse, stale and short traces rejected',()=>{
 for(const speed of [series(0),series(15),series(80,0,5),series(90).filter((_,i)=>i%5===0)])
 assert.equal(drivingAverage(speed,series(.7),120000),null);
 assert.equal(drivingAverage(series(60),series(4),155001),null);
});
test('asynchronous speed and litres/hour integrated over the same window',()=>{
 const x=drivingAverage(series(60),series(3.6,2000),123000);
 assert.ok(Math.abs(x.avg-6)<1e-8);assert.equal(x.seconds,118);
 const y=forecast(200,{litres:'10'},{drive:x});assert.ok(Math.abs(y.add-2)<1e-8);
});
test('only fresh measured fuel percentage is accepted',()=>{
 const base={source:'obd',pid:47,value:75,availability:'measured',updated_at:1000,unit:'%'};
 const read=(s={},ctx={})=>fuelData({status:'live',signals:[{...base,...s}],...ctx},2000).level;
 assert.equal(read(),75);
 for(const s of [{updated_at:-30000},{value:101},{unit:'l'},{validation:'candidate'},{simulated:true}])assert.equal(read(s),null);
 for(const c of [{status:'offline'},{recordedAudiReplay:true},{softwareEmulator:true}])assert.equal(read({},c),null);
});
