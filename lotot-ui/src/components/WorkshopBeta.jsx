import { useEffect, useMemo, useState } from 'react';
import { t } from '../i18n.js';
import { workshopSessionKey, workshopProvenance, workshopSnapshot, workshopReport, compareWorkshopReading } from '../workshopReport.js';
import { displayNumber } from '../workshopModel.js';

const readingLabel = (r, signals = []) => {
  const s = signals.find(x => x.key === r.id || x.mnemonic === r.id);
  const clean = s?.label || s?.description || r.id.replace(/^\d+\.\d+\./, '').replaceAll('_', ' ');
  return clean;
};
const formatReadingValue = (r) => `${displayNumber(r.value)}${r.unit ? ' ' + r.unit : ''}${r.unit_status === 'unconfirmed' ? ' (?)' : ''}`;

export default function WorkshopBeta({ctx}) {
  const [consent,setConsent]=useState(false),[started,setStarted]=useState(0),[startedKey,setStartedKey]=useState('');
  const [comparisons,setComparisons]=useState([]),[selected,setSelected]=useState(''),[ref,setRef]=useState(''),[message,setMessage]=useState('');
  const key=workshopSessionKey(ctx);
  useEffect(()=>{setConsent(false);setStarted(0);setComparisons([]);setSelected('');setRef('');setMessage('');},[key]);
  const now=Number(ctx.now)||Date.now();
  const activeStart=startedKey===key?started:0;
  const snapshot=useMemo(()=>workshopSnapshot(ctx,activeStart,now),[ctx,activeStart,now]);
  const provenance=workshopProvenance(ctx);
  const canStart=ctx.status==='live'&&!!ctx.connected&&consent;
  const selectedRow=snapshot.readings.find(r=>r.source+':'+r.id===selected);
  const start=()=>{setStartedKey(key);setStarted(Date.now());setComparisons([]);setSelected('');setRef('');setMessage('');};
  const stop=()=>{setStartedKey('');setStarted(0);setConsent(false);setComparisons([]);setSelected('');setRef('');setMessage('');};
  const record=()=>{const c=compareWorkshopReading(selectedRow,ref);if(c){setComparisons(prev=>[...prev,c].slice(-50));setRef('');}};
  const copy=async()=>{const r=workshopReport(ctx,activeStart,comparisons,Date.now());if(!consent||!r)return;const raw=JSON.stringify(r,null,2);
    try{
      if(window.LotoTNative?.copyText){window.LotoTNative.copyText(raw);setMessage(t('workshop.copy_requested'));}
      else if(navigator.clipboard?.writeText){await navigator.clipboard.writeText(raw);setMessage(t('workshop.copied'));}
      else setMessage(t('workshop.copy_failed'));
    }catch{setMessage(t('workshop.copy_failed'));}};
  return <section className="settings-panel workshop-beta" aria-label={t('workshop.title')}>
    <div className="identity-heading"><div><small>{t('workshop.beta')}</small><strong>{t('workshop.title')}</strong></div></div>
    <p>{t('workshop.description')}</p>
    <div className="profile-note">{t('workshop.source.'+provenance)}</div>
    <label className="ux-profile-confirm"><input type="checkbox" checked={consent} onChange={e=>{if(!e.target.checked)stop();else setConsent(true);}}/>{t('workshop.consent')}</label>
    {!started?<button type="button" className="connection-primary" disabled={!canStart} onClick={start}>{t('workshop.start')}</button>:<>
      <div className="profile-metrics"><div><b>{snapshot.counts.standard}</b><small>{t('workshop.standard')}</small></div><div><b>{snapshot.counts.enhanced}</b><small>{t('workshop.enhanced')}</small></div><div><b>{comparisons.length}</b><small>{t('workshop.comparisons')}</small></div></div>
      <p>{snapshot.readings.length?t('workshop.observed'):t('workshop.wait')}</p>
      <p>{t('workshop.scan.'+snapshot.scan.state,{count:snapshot.scan.codes.length})}</p>
      <label className="profile-select"><span>{t('workshop.sensor')}</span><select value={selected} onChange={e=>{setSelected(e.target.value);setRef('');}}><option value="">{t('workshop.select')}</option>{snapshot.readings.map(r=><option key={r.source+':'+r.id} value={r.source+':'+r.id}>{readingLabel(r,ctx.signals)} · {formatReadingValue(r)}</option>)}</select></label>
      {selectedRow&&<><p dir="ltr">{formatReadingValue(selectedRow)}</p><label className="workshop-reference"><span>{t('workshop.reference',{unit:selectedRow.unit})}</span><input type="number" inputMode="decimal" step="any" value={ref} onChange={e=>setRef(e.target.value)}/></label><button type="button" className="ux-row-button" disabled={!compareWorkshopReading(selectedRow,ref)} onClick={record}>{t('workshop.add_comparison')}</button></>}
      {comparisons.slice(-5).map((c,i)=><div className="profile-note" key={i}><bdi>{readingLabel(c,ctx.signals)}: {displayNumber(c.lototi_value)} / {displayNumber(c.reference_value)}{c.unit ? ' ' + c.unit : ''} (Δ {displayNumber(c.difference)})</bdi></div>)}
      <button type="button" className="connection-primary" disabled={!consent||!snapshot.readings.length} onClick={copy}>{t('workshop.copy_report')}</button>
      <button type="button" className="ux-row-button" onClick={stop}>{t('workshop.stop')}</button>
    </>}
    {message&&<p role="status">{message}</p>}
    <p className="profile-note">{t('workshop.limit')}</p>
  </section>;
}
