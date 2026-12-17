import {valid,parseRoute} from './trip.js';
const rad=Math.PI/180;
function delta(a,b){
 return [(b[1]-a[1])*111.32*Math.cos((a[0]+b[0])*rad/2),(b[0]-a[0])*111.2];
}
const distance=(a,b)=>Math.hypot(...delta(a,b));

// Sample the route every ~400 metres. Bucket the station list to avoid
// comparing every point on a long trip with every station in both countries.
export function shortlist(route,rows,range,diesel=false){
 const {line,km}=route;
 if(!line?.length||km<=0||range===0)return [];
 const limit=Math.min(km,range??km);
 const target=range==null?km*.5:Math.min(km*.8,range*.8);
 const buckets=new Map();
 const hash=(x,y)=>x*100000+y;
 for(const row of rows){
   if(diesel&&row[3]!=='yes')continue;
   const key=hash(Math.floor(row[0]*20),Math.floor(row[1]*20));
   if(!buckets.has(key))buckets.set(key,[]);
   buckets.get(key).push(row);
 }
 const lengths=line.map((p,i)=>i?distance(line[i-1],p):0);
 const total=lengths.reduce((a,b)=>a+b,0);
 if(!total)return [];
 const candidates=new Map();
 let along=0,next=0;
 for(let i=1;i<line.length&&along*km/total<=limit;i++){
   const prev=line[i-1],end=line[i],len=lengths[i];
   if(!len)continue;
   while(next<=along+len&&next*km/total<=limit){
     const t=(next-along)/len,p=prev.map((x,j)=>x+(end[j]-x)*t);
     const x=Math.floor(p[0]*20),y=Math.floor(p[1]*20);
     for(let dx=-1;dx<=1;dx++)for(let dy=-1;dy<=1;dy++){
       for(const row of buckets.get(hash(x+dx,y+dy))||[]){
         const off=distance(p,row);
         if(off>2.5||off>=(candidates.get(row)?.off??Infinity))continue;
         const at=next*km/total;
         candidates.set(row,{point:row.slice(0,2),name:row[2],diesel:row[3],always:row[4],at,off,
           score:off*2+Math.abs(at-target)*.08});
       }
     }
     next+=.4;
   }
   along+=len;
 }
 const selected=[];
 for(const item of [...candidates.values()].sort((a,b)=>a.score-b.score)){
   if(selected.every(s=>distance(item.point,s.point)>.15))selected.push(item);
   if(selected.length===4)break;
 }
 return selected;
}

export function viaUrl(route,station){
 const points=[route.line[0],station.point,route.line.at(-1)];
 if(!points.every(valid))throw Error('position');
 return 'https://router.project-osrm.org/route/v1/driving/'+points.map(([y,x])=>x.toFixed(5)+','+y.toFixed(5)).join(';')+'?overview=simplified&geometries=geojson';
}

export function roadStop(route,station,data){
 const via=parseRoute(data),legs=data.routes[0].legs;
 const snap=data.waypoints?.[1]?.location?.slice().reverse();
 if(!valid(snap)||distance(snap,station.point)>.18||legs?.length!==2||
    !legs.every(l=>Number.isFinite(l.distance)&&l.distance>=0))return null;
 const at=legs[0].distance/1000,extra=Math.max(0,via.km-route.km);
 if(extra>15||at>route.km+5||Math.abs(at-station.at)>15)return null;
 return {...station,at,extra,minutes:Math.max(0,via.minutes-route.minutes),line:via.line};
}

export function ranked(stops,range){
 return stops.filter(s=>s&&(range==null||s.at<=range))
  .sort((a,b)=>a.extra-b.extra||a.minutes-b.minutes||a.score-b.score).slice(0,3);
}

// Explicit allowlist. No addresses, station labels, coordinates or VIN.
export function tripDraft(route,fuel,stops,currency,language){
 const ask={fr:'Analyse ce trajet et propose un plan de ravitaillement prudent.',ar:'حلل هذه الرحلة واقترح خطة للتزود بالوقود مع مراعاة الاحتياطي.',en:'Review this trip and suggest a fuel plan respecting my reserve.'};
 const entries=[ask[language]||ask.en,'Planning estimates only',route.km.toFixed(1)+' km',route.minutes+' min'];
 for(const [value,unit] of [[fuel.avg,'L/100 km'],[fuel.available,'L available'],[fuel.needed,'L trip'],[fuel.reserve,'L reserve'],[fuel.range,'km usable range'],[fuel.add,'L extra required'],[fuel.cost,['TRY','DZD','EUR','USD','GBP','MAD','TND'].includes(currency)?currency:'']]){
   if(Number.isFinite(value)&&unit)entries.push(value.toFixed(2)+' '+unit);
 }
 stops.forEach((s,i)=>entries.push('Option '+(i+1)+' at '+s.at.toFixed(1)+' km, detour '+s.extra.toFixed(1)+' km'));
 entries.push('Station access, stock and hours unverified. Do not infer missing values.');
 return entries.join(' · ');
}
