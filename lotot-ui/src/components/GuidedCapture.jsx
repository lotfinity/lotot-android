import { t } from '../i18n.js';
import React,{useEffect,useState} from 'react';
const phases=[
 ['ignition','Turn ignition ON — engine OFF','ignition_confirmed'],
 ['start_engine_idle','Start engine now — keep vehicle stationary','engine_started'],
 ['remain_idle','Keep engine idling in P / neutral','idle_confirmed'],
 ['optional_ac_on','Optional: switch A/C ON; otherwise skip','ac_on'],
 ['optional_ac_off','Optional: switch A/C OFF; otherwise skip','ac_off'],
 ['engine_off_stop','Stop engine when safe','engine_stopped']
];
export default function GuidedCapture({status}){
 const [s,setS]=useState({status:'idle'});const [error,setError]=useState('');
 const refresh=()=>{try{setS(JSON.parse(window.LotoTNative?.getGuidedCapture?.()||'{}'))}catch{}};
 useEffect(()=>{refresh();const timer=setInterval(refresh,500);return()=>clearInterval(timer)},[]);
 const active=s.status==='recording';const elapsed=Math.floor((s.elapsed_ms||0)/1000);
 const phase=phases.find(p=>p[0]===s.phase)||phases[0];
 const supported=Object.values(s.support||{}).filter(x=>x==='response_valid').length;
 return <section className="identity-card" aria-label={t('capture.title')}>
 <div className="identity-heading"><div><small>{t('capture.kicker')}</small><strong>{t('capture.title')}</strong></div><span>{active?'REC '+Math.floor(elapsed/60)+':'+String(elapsed%60).padStart(2,'0'):s.status==='completed'?t('capture.saved'):t('capture.state.'+s.status,{},s.status)}</span></div>
 {active?<><progress max={180} value={elapsed} style={{width:'100%'}}/><p><strong>{t('capture.phase.'+phase[0],{},phase[1])}</strong></p>
 <p>{t('capture.responses',{count:supported})}</p>
 <button type="button" className="connection-primary" onClick={()=>window.LotoTNative?.markGuidedAction?.(phase[2])}>{t('capture.confirm')}</button>
 <button type="button" onClick={()=>window.LotoTNative?.markGuidedAction?.('skipped')}>{t('capture.skip')}</button>
 <button type="button" onClick={()=>{window.LotoTNative?.stopGuidedCapture?.();refresh()}}>{t('capture.stop')}</button></>:
 <><p>{t('capture.instructions')}</p>
 <button type="button" className="connection-primary" disabled={status!=='live'||!window.LotoTNative?.startGuidedCapture} onClick={()=>{if(!window.LotoTNative?.startGuidedCapture?.())setError(t('capture.failed'));else setError('');refresh()}}>{t('capture.start')}</button>
 {s.file&&<small>{t('capture.file',{file:s.file})}</small>}</>}
 {error&&<p>{error}</p>}
 </section>;
}
