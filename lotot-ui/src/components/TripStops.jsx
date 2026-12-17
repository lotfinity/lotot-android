import { t as translate } from '../i18n.js';
import {useEffect,useRef,useState} from 'react';
import {MapPin, Sparkles} from 'lucide-react';
import L from 'leaflet';
import turkey from '../data/turkey.json';
import algeria from '../data/algeria.json';
import {request} from '../trip.js';
import {shortlist,viaUrl,roadStop,ranked,tripDraft} from '../stops.js';
import './TripStops.css';

const stations=[...turkey,...algeria];
const strings={
 stops:['Fuel stops','Stations','محطات الوقود'],
 find:['Check detours','Vérifier les détours','تحقق من التحويلات'],
 checking:['Checking roads…','Calcul en cours…','جار فحص الطرق…'],
 noRange:['Range unknown. Add fuel data to check reachability.','Autonomie inconnue. Renseignez le carburant.','المدى غير معروف. أدخل بيانات الوقود للتحقق.'],
 none:['No verified route match. Try another area or filter.','Aucun trajet compatible. Changez de zone ou de filtre.','لا توجد محطة مطابقة. غيّر المنطقة أو الفلتر.'],
 fail:['Road check unavailable. Retry.','Calcul indisponible. Réessayez.','تعذّر التحقق من الطريق. أعد المحاولة.'],
 diesel:['Listed diesel only','Diesel indiqué uniquement','ديزل مسجّل فقط'],
 caution:['Check access, fuel and hours. Estimates from the start.','Vérifiez accès, carburant et horaires. Distances depuis le départ.','تحقق من المدخل والوقود وساعات العمل. المسافات من نقطة الانطلاق.'],
 privacy:['Türkiye and Algeria · OSRM checks up to 4 stops using both endpoints.','Turquie et Algérie · OSRM vérifie 4 arrêts max. avec les deux extrémités.','تركيا والجزائر · تُرسل نقطتا الرحلة إلى OSRM للتحقق من 4 محطات كحد أقصى.'],
 best:['Shortest checked detour','Détour vérifié le plus court','أقصر تحويلة ضمن النتائج'],
 blocked:['No usable range above reserve. Refuel before departure.','Réserve atteinte. Faites le plein avant de partir.','لا مدى متبقٍ فوق الاحتياطي. تزوّد بالوقود قبل المغادرة.'],
 limit:['Within estimated range','Dans l’autonomie estimée','ضمن المدى التقديري'],
 station:['Fuel station','Station-service','محطة وقود'],
 maps:['Via this stop ↗','Via cet arrêt ↗','عبر هذه المحطة ↗'],
 ai:['Ask AI','Demander à l’IA','اسأل الذكاء الاصطناعي'],
 explain:['Review the draft in chat before sending. No map coordinates or names added.','Relisez le brouillon avant envoi. Aucun nom ni coordonnée de la carte.','راجع المسودة قبل الإرسال. لا تُضاف أسماء أو إحداثيات الخريطة.'],
 draft:['Open draft','Ouvrir le brouillon','فتح المسودة'],
 busy:['Finish the current chat or draft first.','Terminez le message en cours.','أكمل الرسالة الحالية أولاً.'],
 changed:['Range changed. Check again.','Autonomie modifiée. Recalculez.','تغير المدى. أعد التحقق.'],
};
export default function TripStops({route,map,ctx,fuel,currency,onDraft}){
 const lang=document.documentElement.lang.split('-')[0];
 const t=k=>translate('tripStops.'+k,{},strings[k][{fr:1,ar:2}[lang]||0]);
 const [view,setView]=useState(''),[diesel,setDiesel]=useState(false);
 const [state,setState]=useState({}),[selected,select]=useState(0);
 const controller=useRef(),panel=useRef();
 const range=fuel.range??null;
 const stale=state.done&&((range==null)!=(state.range==null)||Math.abs(range-state.range)>Math.max(1,range*.05));
 const list=stale?[]:ranked(state.stops||[],range);
 const best=list[selected]||list[0];
 function scroll(){requestAnimationFrame(()=>panel.current?.scrollIntoView({block:'start'}))}
 function toggle(mode){setView(view===mode?'':mode);scroll()}
 useEffect(()=>()=>controller.current?.abort(),[]);
 useEffect(()=>{
   if(view!=='stops'||!best||!map.current)return;
   const m=map.current,layer=L.layerGroup().addTo(m);
   L.polyline(best.line,{color:'#41d9ff',weight:4,interactive:false}).addTo(layer);
   list.forEach((s,i)=>L.marker(s.point,{icon:L.divIcon({className:'stop-index'+(s===best?' current':''),html:String(i+1),iconSize:[26,26]})}).on('click',()=>select(i)).addTo(layer));
   m.stop();m.setView(best.point,15,{animate:false});
   return ()=>{layer.remove();if(m.getContainer()?._leaflet_id)m.fitBounds(route.line,{padding:[28,28],maxZoom:16,animate:false})};
 },[best,view,route,map,list.length]);
 async function check(){
   controller.current?.abort();
   const ctrl=controller.current=new AbortController();
   const candidates=shortlist(route,stations,range,diesel);
   const stops=[];let failures=0;
   setState({busy:true});select(0);
   for(const item of candidates){
     if(ctrl.signal.aborted)return;
     const one=new AbortController(),cancel=()=>one.abort();
     ctrl.signal.addEventListener('abort',cancel);
     const timeout=setTimeout(cancel,10000);
     try{
       const data=await request(viaUrl(route,item),one.signal);
       const stop=roadStop(route,item,data);
       if(stop)stops.push(stop);
     }catch{failures++}
     finally{clearTimeout(timeout);ctrl.signal.removeEventListener('abort',cancel)}
     if(ctrl.signal.aborted)return;
     if(failures>=2||item===candidates.at(-1))break;
     await new Promise(resolve=>setTimeout(resolve,1100));
   }
   if(!ctrl.signal.aborted){setState({done:true,stops,failures,range});scroll()}
 }
 const draft=tripDraft(route,fuel,list,currency,lang);
 const busy=ctx.aiBusy||!!ctx.aiQuestion.trim();
 const url=best&&'https://www.google.com/maps/dir/?api=1&travelmode=driving&origin='+route.line[0].join(',')+'&waypoints='+best.point.join(',')+'&destination='+route.line.at(-1).join(',');
 return <div className="trip-stops" ref={panel}>
 <div className="stop-tabs"><button aria-expanded={view==='stops'} onClick={()=>toggle('stops')}><MapPin/>{t('stops')}</button><button aria-expanded={view==='ai'} onClick={()=>toggle('ai')}><Sparkles/>{t('ai')}</button></div>
 {view==='stops'&&<>
 <small>{t('privacy')}</small>
 <label><input type="checkbox" disabled={state.busy} checked={diesel} onChange={e=>{setDiesel(e.target.checked);setState({})}}/>{t('diesel')}</label>
 <button className="trip-go" disabled={state.busy||range===0||!!fuel.invalid.length} onClick={check}>{t(state.busy?'checking':'find')}</button>
 <small role="status">{t(stale?'changed':range===0?'blocked':range==null?'noRange':state.done&&!list.length?state.failures?'fail':'none':'limit')} {range!=null&&range>0&&<bdi>{range.toFixed(1)} km</bdi>}</small>
 {list.map((s,i)=><button key={s.point.join()} className="stop-card" aria-pressed={s===best} onClick={()=>select(i)}><b>{i+1}</b><span dir="auto">{s.name||t('station')}<small dir="ltr">{s.at.toFixed(1)} km · +{s.extra.toFixed(1)} km · +{s.minutes} min {s.diesel==='yes'?' · Diesel':''}</small>{!i&&<small>{t('best')}</small>}</span></button>)}
 {best&&<><a className="trip-go" href={url}>{t('maps')}</a><small>{t('caution')}</small></>}
 <small>© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> · <a href="https://download.geofabrik.de/">Geofabrik</a> · 2026-12 · ODbL</small>
 </>}
 {view==='ai'&&<><p dir="auto">{draft}</p><small>{t(busy?'busy':'explain')}</small><button className="trip-go" disabled={busy||!!fuel.invalid.length} onClick={()=>onDraft(draft)}>{t('draft')}</button></>}
 </div>
}
