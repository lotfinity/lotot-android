import {signalKey,signalLabel,formatValue} from '../utils/signalUtils.js';
import {t} from '../i18n.js';
import Icon from '../icons/Icon.jsx';
export function PinnedOverview({ctx,pinned,onBrowse}){
 if(!pinned.pins.length)return <button type="button" className="ux-row-button overview-pin-link" onClick={onBrowse}>{t('stats.pin_hint')} <Icon name="chevron"/></button>;
 return <section className="stats-panel overview-pins"><div className="stats-heading"><h3>{t('stats.pinned')}</h3><button type="button" onClick={onBrowse}>{t('nav.action.view_readings')}</button></div><div className="stats-grid">{pinned.pins.map(pin=>{
 const row=ctx.signals.find(s=>signalKey(s)===pin.key&&s.source===pin.source&&s.profile===pin.profile);
 const fresh=row&&Number(row.updated_at)>0&&Date.now()-row.updated_at>=0&&Date.now()-row.updated_at<=30000&&row.availability!=='stale'&&(row.source!=='obd'||['live','demo'].includes(ctx.status));
 return <div className="stats-cell" key={pin.key}><small>{signalLabel(row||pin)}</small><strong dir="ltr">{fresh?formatValue(row.value):'—'} <small>{pin.unit}</small></strong>{row?.profile&&<small>{t('ux.enhanced_sensors')}{row.validation==='response_valid_formula_unverified'?' · '+t('profile.candidate_value'):''}</small>}<button type="button" className="pin-remove" aria-label={t('stats.unpin')} onClick={()=>pinned.toggle(pin)}><Icon name="close"/></button></div>;
 })}</div></section>;
}
