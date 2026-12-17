import {useState} from 'react';
import {TimePlot} from './TimePlot.jsx';
import {pollLabels} from '../a2uiSurface.js';
const number=v=>typeof v==='number'&&Number.isFinite(v)?Number(v.toFixed(2)).toString():'—';
const label=id=>pollLabels[id]||String(id||'Measurement');
function History({e}){
 const [range,setRange]=useState('all');
 const points=(Array.isArray(e.points)?e.points:[]).filter(p=>Number.isFinite(p.time)&&Number.isFinite(p.value)).sort((a,b)=>a.time-b.time);
 if(!points.length)return <p>No stored samples available.</p>;
 const end=points.at(-1).time, duration=Math.max(1000,range==='all'?end-points[0].time:Number(range)*1000);
 const visible=points.filter(p=>p.time>=end-duration), values=visible.map(p=>p.value);
 return <div className="tool-history"><div className="tool-history-summary"><strong>{label(e.measurement)}</strong><b>{number(visible.at(-1).value)} {points.at(-1).unit}</b></div>{values.length>1&&values.every(v=>v===values[0])&&<small className="tool-history-flat">No variation in these recorded samples</small>}<div className="tool-range">{[['all','All'],['30','30 s'],['60','60 s']].map(([v,t])=><button key={v} type="button" aria-pressed={range===v} onClick={()=>setRange(v)}>{t}</button>)}</div><TimePlot points={visible.map(p=>({t:p.time,v:p.value}))} now={end} duration={duration} unit={points.at(-1).unit} nonNegative={["rpm","speed","load","map","maf","voltage","fuel_rate","throttle"].includes(e.measurement)} referenceLabel="Seconds before latest sample"/><small>Min {number(Math.min(...values))} · Avg {number(values.reduce((a,b)=>a+b,0)/values.length)} · Max {number(Math.max(...values))}</small></div>
}
export function ToolEvidence({events,active=false}){
 const [open,setOpen]=useState(false);
 if(!Array.isArray(events)||!events.length)return null;
 const rows=[];for(const e of events){if(!e||typeof e.tool!=='string')continue;if(e.phase==='running')rows.push(e);else{const i=rows.findLastIndex(x=>x.tool===e.tool&&x.phase==='running');if(i>=0)rows[i]=e;else rows.push(e);}}
 return <section className="tool-evidence"><button className="tool-heading" type="button" aria-expanded={active||open} onClick={()=>setOpen(!open)}>{active?(rows.findLast(r=>r.phase==='running')?.label||'Checking results'):rows.some(r=>r.phase==='failed')?'Check incomplete':'View details'} · {rows.length} {rows.length===1?'step':'steps'} <span>{active||open?'−':'+'}</span></button>
 {(active||open)&&<div className="tool-steps">{rows.map((r,i)=><div className="tool-step" key={i}><div className="tool-step-title"><span className={r.phase==='running'?'tool-running-icon':undefined} aria-hidden="true">{r.phase==='running'?'◌':r.phase==='failed'?'!':'✓'}</span><strong>{r.label}</strong><small>{r.phase}</small></div>{r.evidence&&<div className="tool-data">{r.tool==="scan_dtcs"&&r.evidence.services?.map((service,i)=><small key={i}>{service.status} · {service.received?"received":"missing"} </small>)}<small>{r.evidence.source==='dataset_replay'?'Recorded replay · not a live car':r.evidence.source==='obd_session'?'Connected OBD session':String(r.evidence.source||'Unknown source').replaceAll('_',' ')}</small>{Array.isArray(r.evidence.samples)&&r.evidence.samples.map((s,j)=><div className="tool-stat" key={j}><strong>{label(s.id)}</strong><b>{number(s.average)} {s.unit}</b><small>{s.count} fresh readings · min {number(s.min)} · max {number(s.max)}</small></div>)}{Array.isArray(r.evidence.points)&&<History e={r.evidence}/>}{r.evidence.mean!==undefined&&<div className="tool-stat"><strong>{label(r.evidence.measurement)}</strong><b>{number(r.evidence.mean)} {r.evidence.unit}</b><small>{r.evidence.count} replay observations · min {number(r.evidence.minimum)} · max {number(r.evidence.maximum)}</small></div>}{r.tool==='get_live_snapshot'&&<p>{r.evidence.connected?(r.evidence.vehicle||'Connected vehicle')+' · '+r.evidence.count+' readings':'Device offline'}</p>}</div>}</div>)}</div>}
 </section>
}
