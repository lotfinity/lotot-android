import {useState} from 'react';
import {PILOT_PROFILES,cleanPilot} from '../pilotPreferences.js';
import {t} from '../i18n.js';
export function PilotWelcome({pilot,onSave}){
 const [draft,setDraft]=useState(pilot),[error,setError]=useState(false);
 if(!pilot)return null;
 const update=(k,v)=>setDraft(p=>({...p,[k]:v}));
 return <section className="stats-panel pilot-welcome">
 <div><small>{t('pilot.private')}</small><h2>{t('pilot.hello',{name:pilot.name})}</h2>{PILOT_PROFILES[pilot.profile]&&<p><small>{t('pilot.expected')}: <bdi>{PILOT_PROFILES[pilot.profile]}</bdi></small></p>}</div>
 <details><summary>{t('pilot.settings')}</summary>
 <form onSubmit={e=>{e.preventDefault();const cleaned=cleanPilot(draft);setError(!cleaned||!onSave(cleaned));}}>
 <label>{t('pilot.name')}<input value={draft.name} onChange={e=>update('name',e.target.value)} maxLength={80} required/></label>
 <label>{t('pilot.expected')}<select value={draft.profile} onChange={e=>update('profile',e.target.value)}>{Object.entries(PILOT_PROFILES).map(([k,v])=><option value={k} key={k}>{v||t('pilot.auto')}</option>)}</select></label>
 <label>{t('pilot.fuel')}<select value={draft.fuel} onChange={e=>update('fuel',e.target.value)}>{['','diesel','petrol','hybrid','electric','lpg'].map(k=><option key={k} value={k}>{t('pilot.fuel_'+(k||'unknown'))}</option>)}</select></label>
 <small>{t('pilot.identity_note')}</small>
 <button className="ux-row-button" type="submit">{t('pilot.save')}</button>
 {error&&<small role="alert">{t('pilot.save_failed')}</small>}
 </form></details></section>;
}
