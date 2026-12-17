// Artwork slots only. No remote match rules, URLs, markup, hotspot or diagnostic changes.
const keys=new Set(['audi-q3-8u/front','audi-q3-8u/engine','peugeot-208-1.6hdi/front','peugeot-208-1.6hdi/engine']);
export function validateVehicleAssets(payload){
 if(payload?.schema!==1||typeof payload.revision!=='string'||!/^[a-f0-9]{64}$/.test(payload.revision))return null;
 const a=payload.assets;
 if(!a||typeof a!=='object'||Array.isArray(a)||!Object.keys(a).length||Object.keys(a).length>4)return null;
 const result=Object.create(null);
 for(const [k,v] of Object.entries(a)){
  if(!keys.has(k)||typeof v!=='string'||v.length>200000||v.length%4!==0||!/^[A-Za-z0-9+/]+={0,2}$/.test(v))return null;
  try{const header=atob(v.slice(0,16));if(header.slice(0,4)!=='RIFF'||header.slice(8,12)!=='WEBP')return null;}catch{return null;}
  result[k]='data:image/webp;base64,'+v;
 }
 return {revision:payload.revision,images:result};
}
export function vehicleAssetSource(pack,bundled){
 const key=bundled?.match(/^\.\/vehicle-assets\/(.+)\.png$/)?.[1];
 return key&&keys.has(key)&&pack?.images?.[key]||bundled;
}
export function watchVehicleAssets(onChange){
 const b=window.LotoTNative;
 if(!b?.refreshVehicleAssets||!b?.getVehicleAssetsGeneration||!b?.getVehicleAssetsPayload)return ()=>{};
 let last=-1;
 const read=()=>{try{
  const gen=b.getVehicleAssetsGeneration();if(gen===last)return;
  const raw=b.getVehicleAssetsPayload();if(!raw)return;
  const p=JSON.parse(raw);
  if(p.withdrawn===true){last=gen;onChange(null);}
  else {const pack=validateVehicleAssets(p);if(pack){last=gen;onChange(pack);}}
 }catch{}};
 const refresh=()=>{try{b.refreshVehicleAssets()}catch{}};
 refresh();read();
 const r=setInterval(refresh,60000),t=setInterval(read,2000);
 const resume=()=>{if(!document.hidden)refresh()};
 document.addEventListener('visibilitychange',resume);
 return ()=>{clearInterval(r);clearInterval(t);document.removeEventListener('visibilitychange',resume)};
}
