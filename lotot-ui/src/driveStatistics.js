// Local day buckets; only real, fresh, standard ECU measurements enter records.
import {isKnownSoftwareEmulator} from './simulatorProvenance.js';
export const MAX_GAP=8000;
const finite=(x,min,max)=>typeof x==='number'&&Number.isFinite(x)&&x>=min&&x<=max;
export function eligibleVehicle(ctx){
 const v=ctx.vehicle||{};
 return ctx.status==='live'&&v.identity_verified===true&&v.identity_status==='identified'&&/^[A-HJ-NPR-Z0-9]{17}$/.test(v.vin||'')&&!v.vin_synthetic&&!ctx.dynamicAudiLab&&!ctx.recordedAudiReplay&&!isKnownSoftwareEmulator(ctx.status,ctx.connected||ctx.bluetooth?.connectedDevice)&&!['emulator','dataset_replay','simulation'].includes(v.source_type);
}
export function metricSample(signals,pid,now,max,units){
 return (signals||[]).filter(s=>s.source==='obd'&&!s.profile&&!s.simulated&&!s.dashboard_evidence&&!s.status_text&&s.pid===pid&&s.availability==='measured'&&(!s.validation||s.validation==='verified')&&units.includes(s.unit?.toLowerCase())&&finite(s.value,0,max)&&finite(s.updated_at,now-MAX_GAP,now)).sort((a,b)=>b.updated_at-a.updated_at)[0]||null;
}
const two=n=>String(n).padStart(2,'0');
export function dayKey(t){const d=new Date(t);return d.getFullYear()+'-'+two(d.getMonth()+1)+'-'+two(d.getDate());}
export function dateOffset(t,n){const d=new Date(t);d.setHours(12,0,0,0);d.setDate(d.getDate()+n);return d.getTime();}
export function weekStart(t){const d=new Date(t);d.setHours(0,0,0,0);d.setDate(d.getDate()-((d.getDay()+6)%7));return d.getTime();}
const blank=()=>({km:0,speedMs:0,movingMs:0,peak:null,litres:0,fuelMs:0,fuelKm:0});
export function splitInterval(a,b,fn){
 if(!a||!b||b.t<=a.t||b.t-a.t>MAX_GAP)return;
 let left=a.t;
 while(left<b.t){
  const midnight=new Date(left);midnight.setHours(24,0,0,0);
  const right=Math.min(midnight.getTime(),b.t);
  fn(dayKey(left),left,right,(left-a.t)/(b.t-a.t),(right-a.t)/(b.t-a.t));
  left=right;
 }
}
export function collectStats(days,prev,speed,rate){
 const next={...prev},updates={};
 const row=k=>updates[k]||(updates[k]={...(days[k]||blank())});
 const s=speed?{t:speed.updated_at,v:speed.value}:null;
 if(!s)next.speed=null;
 else if(!prev.speed||s.t>prev.speed.t){
  const d=row(dayKey(s.t));d.peak=Math.max(d.peak??0,s.v);
  splitInterval(prev.speed,s,(k,l,r,x,y)=>{
   const a=prev.speed.v+(s.v-prev.speed.v)*x,b=prev.speed.v+(s.v-prev.speed.v)*y;
   const z=row(k);z.km+=(a+b)*.5*(r-l)/3600000;z.speedMs+=r-l;if(a>0||b>0)z.movingMs+=r-l;
  });
  next.speed=s;
 }
 // Fuel and speed matched within 2 seconds; integrate the same covered intervals for L/100 km.
 const f=rate&&s&&Math.abs(rate.updated_at-s.t)<=2000?{t:rate.updated_at,v:rate.value,s:s.v}:null;
 if(!f)next.fuel=null;
 else if(!prev.fuel||f.t>prev.fuel.t){
  splitInterval(prev.fuel,f,(k,l,r,x,y)=>{
   const a=prev.fuel.v+(f.v-prev.fuel.v)*x,b=prev.fuel.v+(f.v-prev.fuel.v)*y;
   const sa=prev.fuel.s+(f.s-prev.fuel.s)*x,sb=prev.fuel.s+(f.s-prev.fuel.s)*y;
   const z=row(k);z.litres+=(a+b)*.5*(r-l)/3600000;z.fuelKm+=(sa+sb)*.5*(r-l)/3600000;z.fuelMs+=r-l;
  });
  next.fuel=f;
 }
 return {days:Object.keys(updates).length?{...days,...updates}:days,prev:next};
}
export function summarizeDays(days,keys){
 let total=blank(),count=0,best=null;
 for(const k of keys){const r=days[k];if(!r)continue;count++;for(const n of ['km','speedMs','movingMs','litres','fuelMs','fuelKm'])total[n]+=r[n]||0;if(r.peak!=null)total.peak=Math.max(total.peak??0,r.peak);if(r.speedMs>0&&(!best||r.km>best.km))best={date:k,km:r.km};}
 return {...total,count,best,distance:total.speedMs>0?total.km:null,fuel:total.fuelMs>0?total.litres:null,consumption:total.fuelKm>=1&&total.fuelMs>=60000?100*total.litres/total.fuelKm:null};
}
export function validDays(days,now=Date.now()){
 const result={};const low=dayKey(dateOffset(now,-365)),high=dayKey(now);
 for(const [key,r] of Object.entries(days||{})){if(!/^\d{4}-\d{2}-\d{2}$/.test(key)||key<low||key>high||!r||!['km','speedMs','movingMs','litres','fuelMs','fuelKm'].every(k=>finite(r[k],0,1e9))||!(r.peak===null||finite(r.peak,0,350)))continue;result[key]=r;}
 return result;
}

// Cost at a user-supplied price, not a purchase ledger.
export function fuelCostSummary(summary,price,average){
 const measured=price!=null&&summary.fuel!=null?summary.fuel*price:null;
 const estimated=average!=null&&summary.distance!=null?summary.distance*average/100:null;
 return {measured,estimated,estimatedCost:price!=null&&estimated!=null?price*estimated:null};
}
