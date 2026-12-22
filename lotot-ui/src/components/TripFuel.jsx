import { t as translate } from '../i18n.js';
import {useState,useEffect} from 'react';
import TripStops from './TripStops.jsx';
import {Fuel,ChevronDown,ChevronUp} from 'lucide-react';
import {fuelData,forecast} from '../tripFuel.js';
import {isKnownSoftwareEmulator} from '../simulatorProvenance.js';
import './TripFuel.css';
import {tripPilotDefaults} from '../pilotPreferences.js';

const words={
 title:['Trip fuel','Carburant du trajet','وقود الرحلة'],
 setup:['Estimate','Estimer','تقدير'],
 avg:['Average · L/100 km','Moyenne · L/100 km','المعدل · لتر/100 كم'],
 tank:['Tank size · L','Réservoir · L','سعة الخزان · لتر'],
 litres:['Fuel left · L','Restant · L','الوقود الحالي · لتر'],
 price:['Price per litre','Prix par litre','سعر اللتر'],
 reserve:['Keep in reserve · L','Réserve · L','الاحتياطي · لتر'],
 money:['Currency','Devise','العملة'],
 needed:['Trip','Trajet','الاستهلاك'],
 range:['Range after reserve','Autonomie hors réserve','المدى دون الاحتياطي'],
 cost:['Cost','Coût','التكلفة'],
 arrival:['Left on arrival','À l’arrivée','المتبقي عند الوصول'],
 add:['Additional fuel needed','Carburant à ajouter','الوقود الإضافي المطلوب'],
 stop:['Plan a fuel stop even with a full tank.','Prévoir un arrêt même avec le plein.','خطط للتزود بالوقود حتى مع خزان ممتلئ.'],
 ok:['Estimated to cover the route','Autonomie estimée suffisante','الوقود يكفي حسب التقدير'],
 low:['Below your reserve on arrival','Sous la réserve à l’arrivée','المتبقي أقل من الاحتياطي عند الوصول'],
 exact:['No fuel margin','Aucune marge','بدون هامش وقود'],
 invalid:['Check highlighted values and tank size.','Vérifiez les valeurs et la capacité.','راجع القيم المحددة وسعة الخزان.'],
 unknown:['Enter average consumption or drive for at least 1 km and 60 s with speed and fuel flow.','Saisissez la moyenne ou roulez au moins 1 km et 60 s avec vitesse et débit.','أدخل المعدل أو قد لمسافة 1 كم و60 ثانية على الأقل مع بيانات السرعة وتدفق الوقود.'],
 missing:['Enter litres left, or tank size with a recent gauge.','Indiquez les litres restants ou la capacité avec une jauge récente.','أدخل اللترات المتبقية أو سعة الخزان مع قراءة حديثة.'],
 gauge:['OBD gauge','Jauge OBD','مؤشر OBD'],
 history:['Recent driving','Conduite récente','القيادة الأخيرة'],
 manual:['Manual','Manuel','يدوي'],
 note:['Estimates only. Traffic and terrain can change consumption. Manual values override OBD for this session.','Estimation variable selon le trafic et le relief. Les valeurs saisies remplacent les données OBD pour cette session.','تقدير يتغير حسب المرور والتضاريس. القيم اليدوية تتجاوز قراءات OBD لهذه الجلسة.'],
 reset:['Reset inputs','Réinitialiser','مسح القيم'],
 optional:['Optional','Facultatif','اختياري'],
};
const fmt=(v,n=1)=>v==null?'—':v>0&&v<10**(-n)?'< '+(10**(-n)).toFixed(n):v.toFixed(n);
export default function TripFuel({ctx,session,km,clock,route,map,onDraft}){
 // Reconnects may remove the identity briefly. Only a different known car
 // invalidates the trip inputs. Never store the VIN in persistent storage.
 const vehicle=ctx.status==='live'&&ctx.vehicle?.identity_verified?ctx.vehicle.vin:null;
 const [open,setOpen]=useState(false);
 const [entry,setEntry]=useState(()=>session.fuel||{values:tripPilotDefaults(ctx.pilot)});
 const changed=vehicle&&entry.vehicle&&vehicle!==entry.vehicle;
 const v=changed?tripPilotDefaults(ctx.pilot):entry.values;
 useEffect(()=>{
   if(vehicle&&vehicle!==entry.vehicle){
     const next={vehicle,values:entry.vehicle?tripPilotDefaults(ctx.pilot):entry.values};
     session.fuel=next;
     setEntry(next);
   }
 },[vehicle,entry,session]);
 function update(values){
   const next={vehicle:vehicle||entry.vehicle,values};
   session.fuel=next;
   setEntry(next);
 }
 const lang=document.documentElement.lang.split('-')[0];
 const tr=k=>translate('tripFuel.'+k,{},words[k][{fr:1,ar:2}[lang]||0]);
 const data=fuelData({...ctx,softwareEmulator:isKnownSoftwareEmulator(ctx.status,ctx.bluetooth.connectedDevice)},Math.max(Date.now(),clock));
 const f=forecast(km,v,data);
 const currency=v.money||'TRY';
 const hint={avg:data.drive?fmt(data.drive.avg):'—',litres:data.level!=null&&v.tank&&f.available!=null?fmt(f.available):tr('manual'),reserve:'0',price:tr('optional')};
 const field=k=><label key={k}>{tr(k)}<input dir="ltr" inputMode="decimal" autoComplete="off" maxLength={10} placeholder={hint[k]||'—'} value={v[k]??''} aria-invalid={f.invalid.includes(k)} onChange={e=>update({...v,[k]:e.target.value.trim()})}/></label>;
 return <><section className="trip-fuel">
 <button className="fuel-toggle" aria-expanded={open} onClick={e=>{setOpen(!open);const el=e.currentTarget;if(!open)requestAnimationFrame(()=>el.scrollIntoView({block:'start'}))}}>
 <Fuel/><strong>{tr('title')}</strong><bdi>{f.needed==null?tr('setup'):'≈ '+fmt(f.needed)+' L'+(f.cost!=null?' · '+fmt(f.cost,2)+' '+currency:'')}</bdi>{open?<ChevronUp/>:<ChevronDown/>}</button>
 {!open&&f.add>0&&<small className="fuel-short">{tr('add')} <bdi>{(Math.ceil(f.add*10-1e-9)/10).toFixed(1)} L</bdi></small>}
 {open&&<div className="fuel-body">
 {f.invalid.length?<p role="alert">{tr('invalid')}</p>:<>
 {f.needed!=null&&<div className="fuel-grid stats">
 {[[ 'needed',f.needed,'L'],['cost',f.cost,currency],['range',f.range,'km'],['arrival',f.balance,'L']].map(([key,n,u])=><div key={key}>{tr(key)}<bdi>{n==null||n<0?'—':fmt(n,key==='cost'?2:1)+' '+u}</bdi></div>)}
 </div>}
 <p className={f.add>0||f.stop||f.balance===0?'caution':''} role="status">
 {f.needed==null?tr('unknown'):f.balance==null?tr('missing'):f.balance<0?'':f.add>0?tr('low'):tr(f.balance===0?'exact':'ok')}
 {f.add>0&&<> {tr('add')} <bdi>{(Math.ceil(f.add*10-1e-9)/10).toFixed(1)} L</bdi></>}
 {f.stop&&<> {tr('stop')}</>}
 </p></>}
 <small>{tr('gauge')} <bdi>{data.level==null?'—':fmt(data.level)+'%'}</bdi> · {v.avg?tr('manual'):tr('history')} <bdi>{v.avg?fmt(f.avg)+' L/100 km':data.drive?fmt(data.drive.avg)+' L/100 km · '+fmt(data.drive.km)+' km':'—'}</bdi></small>
 <div className="fuel-grid">{['avg','tank','litres','reserve','price'].map(field)}
 <label>{tr('money')}<select value={currency} onChange={e=>update({...v,money:e.target.value})}>{['TRY','DZD','EUR','USD','GBP','MAD','TND'].map(c=><option key={c}>{c}</option>)}</select></label></div>
 <small>{tr('note')}</small><button onClick={()=>update({})}>{tr('reset')}</button>
 </div>}
 </section><TripStops {...{route,map,ctx,currency,onDraft}} fuel={f}/></>
}
