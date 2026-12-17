import {t} from '../i18n.js';
import {MapPin} from 'lucide-react';
import React from 'react';
import {mapBusiness} from '../towDemo.js';
import {pollLabels} from '../a2uiSurface.js';
export function ChatLinks({text,suppressMaps=false}){
 const links=[];
 for(const raw of text.match(/https?:\/\/[^\s<>"`]+/gi)||[]){
  try{
   const u=new URL(raw.replace(/[.,;)\]]+$/,''));
   if(u.username||u.password)continue;
   const map=(['www.google.com','google.com','maps.google.com'].includes(u.hostname)&&u.pathname.startsWith('/maps'))||u.hostname==='maps.app.goo.gl';
   if(map&&suppressMaps)continue;
   links.push({url:u.href,label:map?'Open Maps':u.hostname,map,query:map?u.searchParams.get('query'):null});
  }catch{}
 }
 const phone=text.match(/(?:phone|tel\.?|telephone|téléphone|call|telefon|هاتف)\s*[:.]?\s*(\+?[0-9][0-9 ()-]{6,20}[0-9])/i)?.[1];
 if(phone&&/^\+?\d{7,15}$/.test(phone.replace(/[ ()-]/g,'')))links.push({url:'tel:'+phone.replace(/[ ()-]/g,''),label:'Call '+phone});
 if(!links.length)return null;
 return <div className="chat-links">{links.slice(0,5).map((l,i)=><a key={i} href={l.url} dir="auto"><strong>{l.label} ↗</strong>{l.query&&<small>{l.query.slice(0,140)}</small>}</a>)}</div>
}
function PlaceCards({e,openMap}){
 const places=Array.isArray(e.places)?e.places:[];
 const targets=places.map(mapBusiness).filter(Boolean);
 return <section className="places-results" aria-label={t('chat.places_title',{count:places.length})}><header className="places-sticky-header"><strong>{t('chat.places_title',{count:places.length})}</strong>{targets.length>0&&openMap&&<button type="button" className="places-show-map" onClick={()=>openMap(targets,null,'all')}><MapPin size={15}/>{t('chat.places_map')}</button>}</header>{e.partial&&<small>{t('chat.places_partial')}</small>}
 {places.map((p,i)=>{
 const phone=String(p.phone||'').replace(/[ ()-]/g,'');const dial=/^\+?\d{7,15}$/.test(phone);
 const target=mapBusiness(p);
 return <article key={i} className="place-card"><strong dir="auto">{p.title}</strong><small dir="auto">{p.category} · {Number.isFinite(p.distance_km)?p.distance_km+' km straight-line':''}</small><small dir="auto">{p.address}</small><small>{p.review_count>0&&Number.isFinite(p.review_rating)?'★ '+p.review_rating+' ('+p.review_count+')':'No rating available'}{p.status?' · '+p.status:''}</small><div className="place-actions">{dial&&<a href={'tel:'+phone}>Call</a>}{target&&openMap&&<><button onClick={()=>openMap(targets,target,'route')}>Navigate</button><button onClick={()=>openMap(targets,target,'pin')}>Map</button></>}</div></article>
 })}{!places.length&&<small>No matching listings found.</small>}<small>{t('chat.places_source')}</small></section>
}
export function ResultCards({events=[],ask,latest,openMap}){
 const done=events.filter(e=>e?.phase==='completed'&&e.evidence);
 const places=done.findLast(e=>e.tool==='search_nearby_places')?.evidence;
 const scan=done.findLast(e=>e.tool==='scan_dtcs')?.evidence;
 const codes=Array.isArray(scan?.dtcs)?scan.dtcs:[];
 const measures=done.flatMap(({evidence:e})=>e.samples?.filter(s=>s.count>0)|| (e.points?.length?[{id:e.measurement,average:e.points.at(-1).value,unit:e.points.at(-1).unit,history:true}]:[]));
 const failed=events.some(e=>e?.phase==='failed');
 if(!places&&!scan&&!measures.length&&!failed)return null;
 return <div className="result-cards">
 {places&&<PlaceCards e={places} openMap={openMap}/>}
 {failed&&<p role="status">A tool step failed. Open details to check which results are missing.</p>}
 {scan&&<div className="scan-summary">{codes.map(({code,status},i)=><span key={i} data-status={status}><bdi>{code}</bdi> {status}</span>)}{!codes.length&&scan.outcome==='completed'&&<span>No codes returned by this scan</span>}</div>}
 {measures.length>0&&<div className="measure-summary">{measures.slice(0,6).map((m,i)=><span key={i}>{pollLabels[m.id]||m.id}<small>{m.history?'Last recorded':'Sample average'}</small><b>{Number.isFinite(m.average)?+m.average.toFixed(2):'—'} {m.unit}</b></span>)}</div>}
 {latest&&<div className="next-actions">{scan&&<button onClick={()=>ask('Run a fresh read-only fault scan. Do not clear anything.')}>Scan again</button>}
 {codes.length>0&&<button onClick={()=>ask('Explain the codes from that scan in plain language and suggest the next check.')}>Explain codes</button>}
 {(measures.length>0||scan)&&<button onClick={()=>ask('Compare the last results with earlier comparable readings in this chat. Say if no baseline is available.')}>Compare readings</button>}</div>}
 </div>
}
