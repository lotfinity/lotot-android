import {useState,useEffect} from 'react';
import {t} from '../i18n.js';
const categories={oil:'Oil change',filter:'Filters',brakes:'Brakes',tyres:'Tyres',battery:'Battery',repair:'Repair / replacement',inspection:'Inspection',other:'Other service'};
const label=k=>t('maintenance.category.'+k,{},categories[k]||k);
const today=()=>{const d=new Date();return [d.getFullYear(),String(d.getMonth()+1).padStart(2,'0'),String(d.getDate()).padStart(2,'0')].join('-');};
const empty=()=>({date:today(),category:'oil',odometer:'',note:''});
export function MaintenanceTimeline({vehicle,garage}){
 const [open,setOpen]=useState(false),[form,setForm]=useState(empty),[pending,setPending]=useState(null),[message,setMessage]=useState('');
 const edit=(k,v)=>setForm(x=>({...x,[k]:v}));
 useEffect(()=>{
  if(!pending)return;
  const ack=garage.maintenance_result;
  if(ack?.id===pending.id){
   setPending(null);
   if(ack.status==='saved'){setMessage(t('maintenance.saved',{},'Service record saved.'));setForm(empty());setOpen(false);}
   else setMessage(t('maintenance.unconfirmed',{},'Save not confirmed. Check the timeline before retrying.'));
  }
 },[garage,pending]);
 useEffect(()=>{
  if(!pending)return;
  const timer=setTimeout(()=>{setPending(null);setMessage(t('maintenance.unconfirmed',{},'Save not confirmed. Check the timeline before retrying.'));},50000);
  return()=>clearTimeout(timer);
 },[pending]);
 const submit=e=>{
  e.preventDefault();
  if(pending||garage.maintenance_pending||!window.LotoTNative?.saveGarageMaintenance)return;
  const odo=form.odometer===''?null:Number(form.odometer);
  if(odo!==null&&(!Number.isInteger(odo)||odo<0||odo>3000000))return;
  const id=Array.from(crypto.getRandomValues(new Uint8Array(16)),n=>n.toString(16).padStart(2,'0')).join('');
  const entry={id,record_id:vehicle.id,date:form.date,category:form.category,odometer:odo,note:form.note.trim()};
  setPending(entry);setMessage('');
  window.LotoTNative.saveGarageMaintenance(JSON.stringify(entry));
 };
 const items=Array.isArray(vehicle.maintenance)?vehicle.maintenance:[];
 return <div style={{display:'grid',gap:8,width:'100%'}}>
  <small>{t('maintenance.title',{},'Maintenance history')} · {vehicle.maintenance_count??0}</small>
  <small>{t('maintenance.manual',{},'Owner-entered service records · not ECU measurements')}</small>
  {items.length===0&&<small>{t('maintenance.empty',{},'No service records yet.')}</small>}
  {items.map(x=><div key={x.id} style={{borderInlineStart:'2px solid var(--line)',paddingInlineStart:10,display:'grid',gap:3}}>
   <strong>{label(x.category)}</strong><small>{x.date}{x.odometer!=null?' · '+Number(x.odometer).toLocaleString()+' km':''}</small>
   {x.note&&<small style={{overflowWrap:'anywhere'}}>{x.note}</small>}
  </div>)}
  {(vehicle.maintenance_count||0)>items.length&&<small>{t('maintenance.latest',{},'Showing the latest 10 records.')}</small>}
  {message&&<small role="status">{message}</small>}
  <button type="button" className="ux-row-button" onClick={()=>setOpen(!open)} disabled={!!pending||!!garage.maintenance_pending}>{open?t('maintenance.cancel',{},'Cancel'):t('maintenance.add',{},'Add service record')}</button>
  {open&&<form onSubmit={submit} style={{display:'grid',gap:8}} data-maintenance-form={vehicle.id}>
   <label>{t('maintenance.date',{},'Service date')}<input type="date" required value={form.date} max={today()} min="1900-01-01" onChange={e=>edit('date',e.target.value)} /></label>
   <label>{t('maintenance.category',{},'Service type')}<select value={form.category} onChange={e=>edit('category',e.target.value)}>{Object.keys(categories).map(k=><option key={k} value={k}>{label(k)}</option>)}</select></label>
   <label>{t('maintenance.odometer',{},'Odometer (km, optional)')}<input type="number" min="0" max="3000000" step="1" inputMode="numeric" value={form.odometer} onChange={e=>edit('odometer',e.target.value)} /></label>
   <label>{t('maintenance.notes',{},'Notes / replaced parts (optional)')}<textarea maxLength={400} rows={2} value={form.note} onChange={e=>edit('note',e.target.value)} /></label>
   <button type="submit" className="ux-row-button" disabled={!!pending||!!garage.maintenance_pending}>{pending?t('maintenance.saving',{},'Saving…'):t('maintenance.save',{},'Save service record')}</button>
  </form>}
 </div>;
}
export function ReplayTimeline({vehicle}){
 const items=Array.isArray(vehicle.timeline)?vehicle.timeline:[];
 return <div style={{display:'grid',gap:6}}>
  <small>{t('maintenance.replay_timeline',{},'Recorded diagnostic timeline')}</small>
  {items.length===0&&<small>{t('maintenance.no_events',{},'No stored diagnostic events.')}</small>}
  {items.map((x,i)=><div key={x.kind+':'+x.time+':'+i} style={{borderInlineStart:'2px solid var(--line)',paddingInlineStart:10,display:'grid',gap:3}}>
    <strong>{x.kind==='scan'?t('maintenance.scan',{},'Fault scan'):t('maintenance.rail',{},'Candidate rail measurement')}</strong>
    <small>{new Date(x.time).toLocaleString()} · {x.evidence?.outcome||'unknown'}</small>
    {x.kind==='scan'&&<small>{(x.evidence?.dtcs||[]).map(d=>[d.module,d.code,d.status].filter(Boolean).join(' ')).join(' · ')||t('maintenance.no_codes',{},'No codes in returned evidence; check coverage.')}</small>}
    {x.kind==='scan'&&<small>{(x.evidence?.services||[]).filter(s=>s.received).length}/{(x.evidence?.services||[]).length} {t('maintenance.coverage',{},'responses received')}</small>}
    {x.kind==='rail'&&<small>{(x.evidence?.observations||[]).map(o=>o.id.replace('rail_','')+': '+o.value+' '+o.unit).join(' · ')} · {t('maintenance.candidate',{},'Unverified formulas')}</small>}
  </div>)}
 </div>;
}
