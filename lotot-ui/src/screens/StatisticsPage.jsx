import {useState} from 'react';
import {t} from '../i18n.js';
import {dayKey,dateOffset,weekStart,summarizeDays,fuelCostSummary} from '../driveStatistics.js';
import {decimal} from '../tripFuel.js';
import Icon from '../icons/Icon.jsx';
const currencies=['TRY','DZD','EUR','USD','GBP','MAD','TND'];
const prefsKey='lototi.stats.fuel.v1';
function readPrefs(){try{const p=JSON.parse(localStorage.getItem(prefsKey)||'{}');return {price:String(p.price||''),average:String(p.average||''),currency:currencies.includes(p.currency)?p.currency:'TRY'};}catch{return {price:'',average:'',currency:'TRY'};}}
const fmt=(n,d=1)=>n==null?'—':Number(n).toFixed(d);
function elapsed(ms){return ms>0?(ms<60000?Math.floor(ms/1000)+' s':Math.floor(ms/3600000)+' h '+Math.floor(ms/60000)%60+' min'):'—';}
function Stat({label,value,unit}){return <div className="stats-cell"><small>{label}</small><strong dir="ltr">{value}<small>{value==='—'?'':' '+unit}</small></strong></div>}
export default function StatisticsPage({stats,now,onBack}){
 const [period,setPeriod]=useState('week'),[prefs,setPrefs]=useState(readPrefs),[saveError,setSaveError]=useState(false);
 const update=(k,v)=>{const next={...prefs,[k]:v};setPrefs(next);try{localStorage.setItem(prefsKey,JSON.stringify(next));setSaveError(false);}catch{setSaveError(true);}};
 const today=dayKey(now),start=dayKey(weekStart(now));
 const week=Object.keys(stats.days).filter(k=>k>=start&&k<=today);
 const keys=period==='today'?[today]:period==='week'?week:Object.keys(stats.days);
 const total=summarizeDays(stats.days,keys),all=summarizeDays(stats.days,Object.keys(stats.days));
 const price=decimal(prefs.price,100000,true),avg=decimal(prefs.average,100);
 const {measured:cost,estimated:estimate,estimatedCost}=fuelCostSummary(total,price,avg);
 const dates=Array.from({length:7},(_,i)=>dayKey(dateOffset(now,i-6))),max=Math.max(1,...dates.map(k=>stats.days[k]?.km||0));
 return <section className="app-page statistics-page">
 <button className="ux-row-button" type="button" onClick={onBack}>{t('stats.back')} <Icon name="chevron"/></button>
 <div className="stats-header"><div><small>{t('driving.sampled')}</small><h2>{t('stats.title')}</h2><p>{stats.vehicleName||t('ux.vehicle_unknown')}</p></div><Icon name="speed"/></div>
 <section className="stats-panel"><div className="stats-record"><div><strong>{t(stats.recording?'stats.recording':'stats.paused')}</strong><small>{t(stats.eligible?'stats.record_note':'stats.connect_real')}</small></div><button type="button" className="stats-record-button" disabled={!stats.recording&&!stats.canStart} onClick={stats.toggle}>{t(stats.recording?'stats.stop':'stats.start')}</button></div><small>{t('stats.foreground')}</small>{(stats.storageError||saveError)&&<p role="alert">{t('stats.storage_error')}</p>}</section>
 <div className="ux-segments" role="group">{['today','week','history'].map(p=><button key={p} type="button" aria-pressed={period===p} onClick={()=>setPeriod(p)}>{t('stats.'+p)}</button>)}</div>
 <section className="stats-grid">
 <Stat label={t('driving.distance')} value={fmt(total.distance,2)} unit="km"/>
 <Stat label={t('driving.fuel_used')} value={fmt(total.fuel,2)} unit="L"/>
 <Stat label={t('stats.consumption')} value={fmt(total.consumption,1)} unit="L/100 km"/>
 <Stat label={t('stats.peak_speed')} value={fmt(total.peak,0)} unit="km/h"/>
 <Stat label={t('stats.moving_time')} value={elapsed(total.movingMs)} unit=""/>
 <Stat label={t('stats.observed_time')} value={elapsed(total.speedMs)} unit=""/>
 <Stat label={t('stats.fuel_observed')} value={elapsed(total.fuelMs)} unit=""/>
 </section>
 <section className="stats-panel"><h3>{t('stats.last_seven')}</h3><div className="stats-days">{dates.map(k=>{const r=stats.days[k],observed=r?.speedMs>0;return <div key={k}><bdi>{k.slice(5)}</bdi><div className="stats-day-track">{observed&&<span style={{width:Math.max(r.km>0?2:0,r.km/max*100)+'%'}}/>}</div><bdi>{observed?fmt(r.km,1)+' km':'—'}</bdi></div>})}</div></section>
 <section className="stats-panel"><h3>{t('stats.records')}</h3><div className="stats-grid"><Stat label={t('stats.longest_day')} value={fmt(all.best?.km,2)} unit="km"/><Stat label={t('stats.peak_speed')} value={fmt(all.peak,0)} unit="km/h"/></div>{all.best&&<small><bdi>{all.best.date}</bdi></small>}<small>{t('stats.retention')}</small></section>
 <section className="stats-panel"><h3>{t('stats.fuel_cost')}</h3><div className="stats-inputs"><label>{t('tripFuel.price')}<input dir="ltr" inputMode="decimal" maxLength={10} value={prefs.price} aria-invalid={!!prefs.price&&price==null} onChange={e=>update('price',e.target.value)}/></label><label>{t('tripFuel.money')}<select value={prefs.currency} onChange={e=>update('currency',e.target.value)}>{currencies.map(c=><option key={c}>{c}</option>)}</select></label></div>
 <Stat label={t('stats.sampled_cost')} value={fmt(cost,2)} unit={prefs.currency}/>
 <small>{t('stats.cost_note')}</small>
 <label className="stats-manual">{t('stats.manual_avg')}<input dir="ltr" inputMode="decimal" maxLength={8} value={prefs.average} aria-invalid={!!prefs.average&&avg==null} onChange={e=>update('average',e.target.value)}/></label>
 <div className="stats-grid"><Stat label={t('stats.estimated_fuel')} value={fmt(estimate,2)} unit="L"/><Stat label={t('stats.estimated_cost')} value={fmt(estimatedCost,2)} unit={prefs.currency}/></div><small>{t('stats.estimate_note')}</small>
 </section>
 <p className="stats-footnote">{t('stats.coverage_note')}</p>
 </section>;
}
