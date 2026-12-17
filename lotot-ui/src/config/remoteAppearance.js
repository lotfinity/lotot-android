// Declarative, bounded visual settings only. Native bridge verifies signatures.
const exact=(x,keys)=>x!==null&&typeof x==='object'&&!Array.isArray(x)&&Object.keys(x).length===keys.length&&keys.every(k=>Object.hasOwn(x,k));
const paletteKeys=['background','surface','raised'];
const vars={'background':'--bg','surface':'--surface','raised':'--surface-2'};
export function validateAppearance(p){
 if(p?.schema!==1||typeof p.revision!=='string'||!/^[a-f0-9]{64}$/.test(p.revision))return null;
 const a=p.appearance;
 if(!exact(a,['dark','light','cardRadius','headingWeight'])||!Number.isInteger(a.cardRadius)||a.cardRadius<8||a.cardRadius>16||![600,700,800].includes(a.headingWeight))return null;
 for(const mode of ['dark','light']){
  if(!exact(a[mode],paletteKeys))return null;
  for(const v of Object.values(a[mode])){
   if(typeof v!=='string'||!/^#[0-9a-fA-F]{6}$/.test(v))return null;
   const rgb=[1,3,5].map(i=>parseInt(v.slice(i,i+2),16));
   if(mode==='dark'?Math.max(...rgb)>30:Math.min(...rgb)<238)return null;
  }
 }
 return a;
}
export function applyAppearance(root,payload,theme){
 const a=validateAppearance(payload);
 for(const v of [...Object.values(vars),'--remote-card-radius','--remote-heading-weight'])root.style.removeProperty(v);
 delete root.dataset.appearanceRevision;
 if(!a)return;
 for(const k of paletteKeys)root.style.setProperty(vars[k],a[theme==='light'?'light':'dark'][k]);
 root.style.setProperty('--remote-card-radius',a.cardRadius+'px');
 root.style.setProperty('--remote-heading-weight',String(a.headingWeight));
 root.dataset.appearanceRevision=payload.revision;
}
export function watchAppearance(onChange){
 const bridge=window.LotoTNative;
 if(!bridge?.refreshRemoteAppearance||!bridge?.getRemoteAppearancePayload)return ()=>{};
 let last='';
 const refresh=()=>{try{bridge.refreshRemoteAppearance()}catch{}};
 const read=()=>{try{const raw=bridge.getRemoteAppearancePayload();if(!raw||raw===last)return;
  const p=JSON.parse(raw);
  if(p.withdrawn===true){last=raw;onChange(null);}
  else if(validateAppearance(p)){last=raw;onChange(p);}
 }catch{}};
 refresh();read();
 const r=setInterval(refresh,60000),t=setInterval(read,2000);
 const resume=()=>{if(!document.hidden)refresh()};
 document.addEventListener('visibilitychange',resume);
 return ()=>{clearInterval(r);clearInterval(t);document.removeEventListener('visibilitychange',resume)};
}
