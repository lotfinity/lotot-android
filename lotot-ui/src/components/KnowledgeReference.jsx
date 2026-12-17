import { t } from '../i18n.js';
import {useEffect,useState} from 'react';
import {knowledgeForCode} from '../config/diagnosticKnowledge.js';
export function ReferenceDetails({items}){
 return items.map(d=><div className="profile-note" key={d.code+'-'+d.ecu_part}><small>{t('knowledge.reference')} · {t('knowledge.'+d.match)}</small><strong>{d.description}</strong><p>{d.limitation}</p>{d.checks.map((c,i)=><small key={i}>{c}</small>)}<small>{t('knowledge.source')}: <bdi>{d.source_url}</bdi></small><small>{t('knowledge.english')}</small><small>{d.source_detail}</small></div>);
}
export function KnowledgeReference({dtcs,vehicle}){
 const [status,setStatus]=useState({}),[code,setCode]=useState('');
 const [query,setQuery]=useState('');
 useEffect(()=>{
  const b=window.LotoTNative;if(!b?.getKnowledgeOtaStatus)return;
  const read=()=>{try{const next=JSON.parse(b.getKnowledgeOtaStatus());setStatus(old=>JSON.stringify(old)===JSON.stringify(next)?old:next)}catch{}};
  b.refreshKnowledgeOta?.();read();const id=setInterval(read,2000);return()=>clearInterval(id);
 },[]);
 const bridge=window.LotoTNative;if(!bridge?.getKnowledgeOtaStatus)return null;
 const generic=knowledgeForCode({code:query},{},bridge);
 const observed=dtcs.flatMap(d=>knowledgeForCode(d,vehicle,bridge)).slice(0,8);
 return <section className="data-panel"><header className="data-panel-header"><div><span>{t('knowledge.library')}</span><h2>{t('knowledge.title')}</h2></div><button type="button" disabled={status.busy} onClick={()=>bridge.refreshKnowledgeOta()}>{t('knowledge.refresh')}</button></header>
 <small>{t('knowledge.not_scan')} {t('knowledge.'+(status.state==='offline_cached'?'offline':status.revision?'available':'fallback'))}</small>
 <form onSubmit={e=>{e.preventDefault();setQuery(code.trim().toUpperCase())}}><label>{t('knowledge.code')} <input value={code} maxLength={5} onChange={e=>setCode(e.target.value)} placeholder="P0401"/></label><button type="submit" disabled={!/^[PBCU][0-9A-F]{4}$/i.test(code.trim())}>{t('knowledge.lookup')}</button></form>
 {query&&<><small>{t('knowledge.manual',{code:query})}</small>{generic.length?<ReferenceDetails items={generic}/>:<p>{t('knowledge.none')}</p>}</>}
 {observed.length>0&&<><h3>{t('knowledge.scanned')}</h3><ReferenceDetails items={observed}/></>}
 </section>;
}
