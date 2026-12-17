export const MAX_HISTORY_MS=300000;
export const MAX_POINTS=1800;
export function appendTimedHistory(previous, signals, now, keyOf) {
 const next={};
 for(const [key,series] of Object.entries(previous)) {
  const kept=series.filter(p=>p.t>=now-MAX_HISTORY_MS&&p.t<=now);
  if(kept.length) next[key]=kept;
 }
 for(const s of signals){
  if(s.value===null||s.value===undefined||s.value===''||!Number.isFinite(Number(s.value))) continue;
  const t=Number(s.updated_at);
  if(!Number.isFinite(t)||t<=0||t>now||t<now-MAX_HISTORY_MS)continue;
  const key=keyOf(s), series=next[key]||[];
  if(series.length&&t<=series[series.length-1].t)continue;
  next[key]=[...series,{t,v:Number(s.value)}].slice(-MAX_POINTS);
 }
 return next;
}
export function timeGeometry(points, end, duration, gapMs=15000, nonNegative=false) {
 const start=end-duration, samples=points.filter(p=>p.t>=start&&p.t<=end&&Number.isFinite(p.v));
 const lo=samples.length?Math.min(...samples.map(p=>p.v)):0, hi=samples.length?Math.max(...samples.map(p=>p.v)):1;
 const pad=hi===lo?Math.max(Math.abs(lo)*.02,.01):(hi-lo)*.08;
 const min=nonNegative&&lo>=0?Math.max(0,lo-pad):lo-pad,max=hi+pad;
 const x=t=>44+(t-start)/duration*246, y=v=>12+(max-v)/(max-min)*104;
 const segments=[];let current=[];
 for(const p of samples){if(current.length&&p.t-current[current.length-1].t>gapMs){segments.push(current);current=[];}current.push(p);}
 if(current.length)segments.push(current);
 return {min,max,samples,segments:segments.map(s=>s.map(p=>({x:x(p.t),y:y(p.v)})))};
}
