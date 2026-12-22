import { useEffect, useMemo, useState } from 'react';
import { Search, Cpu, ArrowLeft, ListFilter } from 'lucide-react';
import { t } from '../i18n.js';
import { formatValue } from '../utils/signalUtils.js';
import {preferredCatalogProfile} from '../pilotPreferences.js';
import { profileStatus, profileReading, profileMatches } from '../profileCatalog.js';

const names={audi_q3_cuwa:'Audi Q3 · EA288 / DQ500',peugeot_208_edc17c10_br2:'Peugeot 208 · EDC17C10_BR2'};
const labels={identity_observed:'Identity observed (not matched)',identity_matched:'Identity matched',identity_mismatch:'Identity mismatch — polling blocked',identity_unavailable:'Identity unavailable',untested:'Untested',layout:'Layout only',unmatched:'Module not matched',responding:'Response / formula unverified',retry:'Retry',unavailable:'Unavailable in this session',offline:'Not connected',unverified:'Record response / field unverified'};
export function ProfileCatalog({ctx,onBack}){
 const [rows,setRows]=useState([]),[err,setErr]=useState(''),[profile,setProfile]=useState('auto'),[module,setModule]=useState('all'),[filter,setFilter]=useState('enabled'),[query,setQuery]=useState('');
 const {vehicle,signals,status}=ctx;
 const [ota,setOta]=useState(null);
 useEffect(()=>{const b=window.LotoTNative;if(!b?.getProfileOtaStatus)return;const read=()=>{try{setOta(JSON.parse(b.getProfileOtaStatus()))}catch{}};read();const timer=setInterval(read,2000);return()=>clearInterval(timer)},[]);
 const [selection,setSelection]=useState([]),[selectionMessage,setSelectionMessage]=useState('');
 useEffect(()=>{try{if(!window.LotoTNative?.getDiagnosticProfileCatalog){setErr('Native profile catalog is unavailable in this environment.');return} const d=JSON.parse(window.LotoTNative.getDiagnosticProfileCatalog());if(!Array.isArray(d)||!d.length)throw Error('Empty catalog');setRows(d)}catch{setErr('Unable to load the diagnostic profile catalog.')}},[]);
 const matched=vehicle?.profile_match_status==='calibration_matched'?'audi_q3_cuwa':vehicle?.profile_match_status==='field_calibration_candidate'?'peugeot_208_edc17c10_br2':'';
 const active=profile==='auto'?(matched||preferredCatalogProfile(ctx.pilot)||'audi_q3_cuwa'):profile;
 useEffect(()=>{try{const selected=JSON.parse(window.LotoTNative?.getProfileSensorSelection?.(active)||'[]');setSelection(status==='live'&&matched===active&&Array.isArray(selected)?selected:[])}catch{setSelection([])}setSelectionMessage('')},[active,status,matched]);
 const canSelect=status==='live'&&matched===active;
 const apply=keys=>{try{const ok=window.LotoTNative?.selectProfileSensors?.(active,JSON.stringify(keys));setSelectionMessage(ok?(keys.length?'Selected requests applied for this connection.':'Default discovery restored.'):'Selection unavailable or a diagnostic batch is active; retry after it finishes.');if(ok)setSelection(keys)}catch{setSelectionMessage('Selection failed.')}};
 const profileRows=rows.filter(x=>x.profile===active);
 const modules=[...new Set(profileRows.map(x=>x.module))];
 const mapped=useMemo(()=>profileRows.map(row=>{const reading=profileReading(row,signals,status,matched);return {...row,reading,state:profileStatus(row,vehicle,status,matched,reading)}}),[rows,active,signals,status,matched,vehicle]);
 const visible=mapped.filter(x=>(module==='all'||x.module===module)&&(filter==='all'||(filter==='enabled'&&x.enabled)||(filter==='responding'&&x.state==='responding'))&&profileMatches(x,query));
 const enabled=profileRows.filter(r=>r.enabled).length;
 const responding=mapped.filter(r=>r.state==='responding').length;
 return <section className="data-panel profile-workspace">
 <button className="ux-row-button" type="button" onClick={onBack}><ArrowLeft size={16}/> Live measurements</button>
 <div className="profile-heading"><div><small>DIAGNOSTIC WORKSPACE</small><h2>Vehicle profiles</h2><p>Module catalog · read-only definitions</p></div><Cpu size={25}/></div>
 {ota&&<div className="profile-note"><strong>Signed profile updates</strong><br/>{ota.status==='staged_restart_required'?'Update staged. Disconnect adapter and reopen the app to activate.':ota.status==='withdrawn_restart_required'?'Withdrawal staged. Disconnect adapter and reopen the app to restore original definitions.':ota.status==='active'?'Signed profile active':ota.status==='refresh_failed_keep_active'?'Refresh unavailable; existing definitions retained.':'Original definitions active'}<br/><button type="button" disabled={ota.busy} onClick={()=>window.LotoTNative?.refreshProfileOta?.()}>Check profile updates</button></div>}
 <label className="profile-select">Vehicle profile<select value={profile} onChange={e=>{setProfile(e.target.value);setModule('all')}}><option value="auto">Automatic (matched vehicle)</option>{Object.entries(names).map(([k,n])=><option key={k} value={k}>{n}</option>)}</select></label>
 <div className="profile-note">{status==='live'&&matched===active?'Calibration matched; measurements still require validation.':'Reference browsing only. Selecting a profile does not activate an ECU.'}</div>
 <div className="profile-metrics"><div><b>{profileRows.length}</b><small>Definitions</small></div><div><b>{enabled}</b><small>Polling candidates</small></div><div><b>{responding}</b><small>Current readings</small></div></div>
 <div className="profile-modules">{['all',...modules].map(m=><button type="button" key={m} aria-pressed={module===m} onClick={()=>setModule(m)}>{m==='all'?'All modules':m} <small>{m==='all'?profileRows.length:profileRows.filter(r=>r.module===m).length}</small></button>)}</div>
 <label className="search-box"><Search size={16}/><input placeholder="Search sensors, request, header…" value={query} onChange={e=>setQuery(e.target.value)}/></label>
 <label className="profile-select"><ListFilter size={16}/><select value={filter} onChange={e=>setFilter(e.target.value)}><option value="enabled">Field polling candidates</option><option value="all">All definitions</option><option value="responding">Current readings</option></select></label>
 {canSelect&&<div className="profile-modules"><button type="button" disabled={!selection.length} onClick={()=>apply(selection)}>Poll selected ({selection.length})</button><button type="button" onClick={()=>apply([])}>Restore default polling</button></div>}
 {selectionMessage&&<p className="profile-note">{selectionMessage}</p>}
 <small className="profile-count">{visible.length} matching definitions</small>
 {err&&<p className="profile-note">{err}</p>}
 {visible.map(r=><article className="profile-sensor" key={r.profile+':'+r.key}><div>{canSelect&&r.enabled&&<input type="checkbox" aria-label={'Select '+r.label} checked={selection.includes(r.key)} onChange={()=>setSelection(old=>old.includes(r.key)?old.filter(k=>k!==r.key):[...old,r.key])}/>}<strong>{r.label}</strong><small>{r.module} · {r.header} → {r.request}</small><small>{r.provenance}</small>{r.strategy==='uds_identity_probe'&&vehicle?.additional_module_identities?.[r.header]&&<small>Identity payload: {vehicle.additional_module_identities[r.header]}</small>}</div><div className="profile-sensor-state">{r.reading&&<b dir="ltr">{formatValue(r.reading.value)} {r.unit}</b>}<span data-state={r.state}>{r.state==='review_held'?t('profile.review_held'):(labels[r.state]||r.state)}</span></div></article>)}
 {!visible.length&&!err&&<p className="profile-note">No matching definitions.</p>}
 <p className="profile-note">Additional modules require explicit selection and an exact module identity match before measurements are polled. Discovery probes only read part identification; no extended session is entered. Layout-only entries are not enabled for calibration-gated field polling. Local developer profiles are private field-test candidates, not certified measurements. Large Audi packs default to a bounded high-priority polling group; select other measurements here. A positive response does not validate a formula. Peugeot selection polls whole shared records; default polling resumes on reconnect.</p>
 </section>
}

