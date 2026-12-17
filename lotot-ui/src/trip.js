export function currentPosition(gps,now){
 const f=gps?.fix;
 if(!gps?.enabled||!gps.permission_granted||!f||!Number.isFinite(f.observedAt)||now-f.observedAt>30000||now<f.observedAt)return null;
 const p=[f.latitude,f.longitude];return valid(p)?p:null;
}
export const valid=p=>Array.isArray(p)&&p.length===2&&p.every(Number.isFinite)&&Math.abs(p[0])<=85&&Math.abs(p[1])<=180;
export function gpsFix(signals,now){
 const [lat,lon]=['GPS_LATITUDE','GPS_LONGITUDE'].map(id=>signals.find(s=>s.mnemonic===id&&s.source==='gps'&&!s.simulated));
 if(!lat||!lon||lat.updated_at!==lon.updated_at||!Number.isFinite(lat.updated_at)||now-lat.updated_at>30000||now<lat.updated_at)return null;
 const p=[lat.value,lon.value];return valid(p)?p:null;
}
export function places(data){
 const results=[];
 for(const item of data.features||[]){
 const p=item.properties||{},point=item.geometry?.coordinates?.slice().reverse();
 if(!valid(point))continue;
 const name=[...new Set([p.name,p.street,p.housenumber,p.district,p.city,p.country].filter(Boolean))].join(', ');
 if(name&&!results.some(r=>r.name===name))results.push({name,point});
 }
 return results.slice(0,6);
}
export function parseRoute(data){
 const r=data.routes?.[0],line=r?.geometry?.coordinates?.map(([x,y])=>[y,x]);
 if(data.code!=='Ok'||!line||line.length<2||!line.every(valid)||![r.distance,r.duration].every(x=>Number.isFinite(x)&&x>=0))throw Error('route');
 return {line,km:r.distance/1000,minutes:Math.max(1,Math.round(r.duration/60))};
}
export function routeUrl(a,b){
 if(!valid(a)||!valid(b))throw Error('coordinates');
 return 'https://router.project-osrm.org/route/v1/driving/'+[a,b].map(([y,x])=>x.toFixed(5)+','+y.toFixed(5)).join(';')+'?overview=full&geometries=geojson';
}
export async function request(url,signal){
 const response=await fetch(url,{signal,credentials:'omit',referrerPolicy:'no-referrer'});
 if(!response.ok)throw Error('network');
 return response.json();
}
