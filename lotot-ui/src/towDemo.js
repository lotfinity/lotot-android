// Fictional fleet. No real phone numbers, accounts, dispatch or tracking.
import {valid} from './trip.js';
const rows=[
 ['Omar','عمر','Kia K2700',4.8,124,.65,250,'available'],
 ['Yamine','يامين','Iveco Daily',4.7,86,1.3,40,'available'],
 ['Yanis','يانيس','Kia K2500',4.5,63,2.1,145,'available'],
 ['Karim','كريم','Iveco Daily',4.9,152,2.7,310,'busy'],
 ['Amine','أمين','Hyundai H100',4.6,97,3.4,205,'available'],
 ['Samir','سمير','Kia K2700',4.5,45,4.2,90,'offline'],
 ['Riad','رياض','Iveco Daily',4.8,108,4.8,55,'available'],
 ['Sofiane','سفيان','Kia K2500',4.7,72,5.6,170,'available']
];
export const DEMO_TOW_DB=Object.freeze(rows.map(([name,nameAr,vehicle,rating,reviews,offsetKm,bearing,status],i)=>Object.freeze({id:'tow-fixture-'+(i+1),name,nameAr,vehicle,rating,reviews,offsetKm,bearing,status,contact:{kind:'demo',handle:'tow-fixture-'+(i+1)},source:'demo',role:'tow_operator'})));
export function kmBetween(a,b){
 if(!valid(a)||!valid(b))return null;
 const rad=n=>n*Math.PI/180;const dlat=rad(b[0]-a[0]),dlon=rad(b[1]-a[1]);
 const h=Math.sin(dlat/2)**2+Math.cos(rad(a[0]))*Math.cos(rad(b[0]))*Math.sin(dlon/2)**2;
 return 6371*2*Math.asin(Math.sqrt(Math.min(1,h)));
}
// Hold a geographic anchor for local movement; re-seed only after a substantial relocation.
export function fleetAnchor(previous,fix){
 if(!valid(fix))return null;
 return valid(previous)&&kmBetween(previous,fix)<2?previous:[...fix];
}
function offset(center,km,bearing){
 const r=Math.PI/180,a=center[0]*r,b=center[1]*r,d=km/6371,t=bearing*r;
 const y=Math.asin(Math.sin(a)*Math.cos(d)+Math.cos(a)*Math.sin(d)*Math.cos(t));
 const x=b+Math.atan2(Math.sin(t)*Math.sin(d)*Math.cos(a),Math.cos(d)-Math.sin(a)*Math.sin(y));
 return [Math.max(-85,Math.min(85,y/r)),((x/r+540)%360)-180];
}
export function demoFleet(anchor,now=Date.now()){
 if(!valid(anchor))return [];
 return DEMO_TOW_DB.map((d,i)=>{
 const t=now/90000+i*1.8;
 const moving=d.status==='available';
 return {...d,point:offset(anchor,d.offsetKm+(moving?.12*Math.sin(t):0),d.bearing+(moving?5*Math.cos(t):0)),observedAt:now};
 });
}
export function nearbyTow(fix,now=Date.now(),radius=20,anchor=fix){
 if(!valid(fix))return [];
 return demoFleet(anchor,now).filter(d=>d.status==='available').map(d=>({...d,distanceKm:kmBetween(fix,d.point)})).filter(d=>d.distanceKm<=radius).sort((a,b)=>a.distanceKm-b.distanceKm);
}
export function mapBusiness(p){
 if(!p||!valid([p.latitude,p.longitude])||typeof p.title!=='string'||!p.title.trim())return null;
 const phone=String(p.phone||'').replace(/[ ()-]/g,'');
 return {id:String(p.place_id||p.title+'@'+p.latitude+','+p.longitude),name:p.title.slice(0,180),point:[p.latitude,p.longitude],category:String(p.category||'').slice(0,150),address:String(p.address||'').slice(0,300),phone:/^\+?\d{7,15}$/.test(phone)?phone:null,source:'places'};
}
