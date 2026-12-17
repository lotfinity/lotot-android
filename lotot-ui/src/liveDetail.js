import {liveSource} from './liveSources.js';
const audiModules={'7E0':'engine','7E1':'transmission','70B':'tpms','70E':'body','70F':'awd','710':'gateway','712':'steering','713':'abs','714':'cluster','715':'srs','746':'climate','767':'emergency'};
export function measurementModule(s){
 if(liveSource(s)!=='enhanced')return null;
 const address=String(s.ecu_address||'').toUpperCase();
 const profile=String(s.profile||'');
 if(profile==='EA288_CUWA_candidate'&&/^[0-9A-F]{3}$/.test(address))return {id:'vag:'+address,kind:audiModules[address]||'unknown',address};
 if(profile==='EDC17C10_BR2_candidate'&&address==='688')return {id:'psa:688',kind:'engine',address};
 return {id:'other:'+profile+':'+address,kind:'unknown',address:/^[0-9A-F]{3,8}$/.test(address)?address:''};
}
export function groupModules(signals){
 const groups=new Map();
 for(const signal of signals){
  const module=measurementModule(signal);
  if(!module)continue;
  if(!groups.has(module.id))groups.set(module.id,{...module,signals:[]});
  groups.get(module.id).signals.push(signal);
 }
 return [...groups.values()].sort((a,b)=>(a.kind==='engine'?0:a.kind==='transmission'?1:2)-(b.kind==='engine'?0:b.kind==='transmission'?1:2)||a.address.localeCompare(b.address));
}
export function windowStats(points,now,duration){
 const samples=points.filter(p=>Number.isFinite(p.t)&&Number.isFinite(p.v)&&p.t>=now-duration&&p.t<=now);
 if(!samples.length)return {count:0,min:null,max:null,mean:null};
 let min=Infinity,max=-Infinity,total=0;
 for(const {v} of samples){min=Math.min(min,v);max=Math.max(max,v);total+=v;}
 return {count:samples.length,min,max,mean:total/samples.length};
}
