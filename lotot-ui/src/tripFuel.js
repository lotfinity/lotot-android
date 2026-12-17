// Quantities in L, km, hours and currency units. Null is unknown, never zero.
export function decimal(value, max, zero = false) {
  const s = String(value ?? '').trim().replace(/[٠-٩]/g, d => d.charCodeAt(0)-1632)
    .replace(/[۰-۹]/g, d => d.charCodeAt(0)-1776).replace(/[,٫]/g,'.');
  if (!/^\d+(\.\d+)?$/.test(s)) return null;
  const n=Number(s);
  return (zero ? n>=0 : n>0) && n<=max ? n : null;
}

const within=(x,max)=>Number.isFinite(x)&&x>=0&&x<=max;
function current(ctx,pid,unit,max,now) {
  if(ctx.status!=='live'||ctx.recordedAudiReplay||ctx.softwareEmulator)return;
  return ctx.signals.find(s=>s.source==='obd' && !s.simulated && s.pid===pid &&
    s.availability==='measured' && (!s.validation||s.validation==='verified') &&
    s.unit?.toLowerCase()===unit && within(s.value,max) && within(now-s.updated_at,30000));
}

// Integrate only the common, continuous part of the two sampled series.
// Linear interpolation clips both ends to the exact shared time window.
export function drivingAverage(speeds,rates,now) {
  if(!speeds?.length||!rates?.length)return null;
  const end=Math.min(speeds.at(-1).t,rates.at(-1).t);
  if(!within(now-end,30000))return null;
  let start=Math.max(speeds[0].t,rates[0].t,end-300000);
  for(const points of [speeds,rates]){
    for(let i=1;i<points.length;i++){
      const gap=points[i].t-points[i-1].t;
      if(gap<=0)return null;
      if(gap>12000 && points[i-1].t<end)start=Math.max(start,points[i].t);
    }
  }
  if(end-start<60000)return null;
  function integral(points,limit){
    let total=0;
    for(let i=1;i<points.length;i++){
      const a=points[i-1],b=points[i],left=Math.max(a.t,start),right=Math.min(b.t,end);
      if(right<=left)continue;
      if(!within(a.v,limit)||!within(b.v,limit))return NaN;
      const at=t=>a.v+(b.v-a.v)*(t-a.t)/(b.t-a.t);
      total+=(at(left)+at(right))*.5*(right-left)/3600000;
    }
    return total;
  }
  const km=integral(speeds,350),litres=integral(rates,300);
  const avg=100*litres/km;
  return km>=1 && avg>0 && avg<=100 ? {avg,km,seconds:(end-start)/1000} : null;
}

export function fuelData(ctx,now){
  const level=current(ctx,47,'%',100,now);
  const speed=current(ctx,13,'km/h',350,now);
  const rate=current(ctx,94,'l/h',300,now);
  const history=s=>s&&ctx.timedHistory['ecu:'+s.key];
  return {level:level?.value??null,drive:drivingAverage(history(speed),history(rate),now)};
}

export function forecast(km,values,data){
  const invalid=[];
  const get=(key,max,zero=false)=>{
    const raw=values[key];
    if(!String(raw??'').trim())return null;
    const n=decimal(raw,max,zero);
    if(n===null)invalid.push(key);
    return n;
  };
  const avg=values.avg?get('avg',100):data.drive?.avg??null;
  const capacity=get('tank',500);
  const manual=!!values.litres;
  const available=manual?get('litres',500,true):capacity!==null&&data.level!==null?capacity*data.level/100:null;
  const price=get('price',100000);
  const reserve=values.reserve?get('reserve',500,true):0;
  if(capacity!==null&&available>capacity)invalid.push('litres');
  if(capacity!==null&&reserve>capacity)invalid.push('reserve');
  if(invalid.length||!within(km,100000))return {invalid};
  const needed=avg===null?null:km*avg/100;
  const cost=needed===null||price===null?null:needed*price;
  const range=available===null||avg===null?null:Math.max(0,available-reserve)*100/avg;
  const balance=available===null||needed===null?null:available-needed;
  const add=balance===null?null:Math.max(0,reserve-balance);
  return {invalid,avg,available,needed,cost,range,balance,add,reserve,
    stop:capacity!==null&&needed!==null&&needed+reserve>capacity};
}
