import {useState} from 'react';
import {TimePlot} from './TimePlot.jsx';
import {signalKey,signalLabel,formatValue,ageLabel,isNumericReading} from '../utils/signalUtils.js';
import {liveSource} from '../liveSources.js';
import {measurementModule,windowStats} from '../liveDetail.js';
import {t} from '../i18n.js';
import Icon from '../icons/Icon.jsx';
export const moduleLabel=m=>m?t('live.module.'+m.kind):t('ux.source_unknown');
export function sensorSourceLabel(s){
 const source=liveSource(s);
 if(source==='standard')return 'OBD-II';
 if(source==='phone')return t('ux.phone_data')+' · '+t('source.'+s.source,{},s.source);
 if(source==='enhanced')return t('ux.enhanced_sensors');
 return t('ux.source_unknown');
}
export function SensorDetail({signal,points,now,onBack,favorite,onFavorite,pinned}){
 const [duration,setDuration]=useState(60000);
 const module=measurementModule(signal);
 const source=liveSource(signal);
 const stats=windowStats(points,now,duration);
 const fresh=Number(signal.updated_at)>0&&Number(signal.updated_at)<=now&&now-Number(signal.updated_at)<=30000&&signal.availability!=='stale';
 const numeric=!signal.status_text&&isNumericReading(signal.value);
 const hex=(v,n)=>Number.isInteger(v)&&v>=0?v.toString(16).toUpperCase().padStart(n,'0'):'';
 const request=source==='standard'&&Number.isInteger(signal.pid)?'PID '+hex(signal.pid,2):source==='enhanced'&&signal.profile==='EA288_CUWA_candidate'&&Number.isInteger(signal.pid)?'UDS 22 '+hex(signal.pid,4):source==='enhanced'&&signal.lid!=null?'21 '+hex(signal.lid,2):'';
 return <section className="sensor-detail">
  <div className="sensor-detail-nav"><button className="ux-row-button" type="button" onClick={onBack}>{t('live.back_readings')} <Icon name="chevron"/></button><button className={'sensor-detail-favorite'+(favorite?' is-favorite':'')} type="button" aria-label={t(favorite?'explorer.remove_favorite':'explorer.add_favorite')} onClick={()=>onFavorite(signalKey(signal))}><Icon name="star"/></button></div>
  <div className="sensor-detail-hero"><small>{sensorSourceLabel(signal)}{module?' · '+moduleLabel(module):''}</small><h2>{signalLabel(signal)}</h2><b dir="ltr">{fresh?formatValue(signal.value):'—'} <small>{signal.unit_status==='unconfirmed'?t('profile.unit_unconfirmed'):signal.unit}</small></b><p>{fresh?ageLabel(signal.updated_at,now):t('ux.stale')}</p>{signal.validation==='response_valid_formula_unverified'&&<small>{t('profile.candidate_value')}</small>}</div>
  {numeric&&<><div className="ux-segments" role="group">{[30000,60000,300000].map(ms=><button key={ms} type="button" aria-pressed={duration===ms} onClick={()=>setDuration(ms)}>{ms===300000?'5 min':ms/1000+' s'}</button>)}</div>
  <TimePlot points={points} now={now} duration={duration} unit={signal.unit}/>
  <div className="sensor-detail-stats">{[['minimum',stats.min],['maximum',stats.max],['average',stats.mean]].map(([key,value])=><div key={key}><small>{t('live.'+key)}</small><strong dir="ltr">{formatValue(value)}</strong></div>)}</div>
  <small className="ux-graph-hint">{stats.count} {t('ux.samples')} · {t('live.sample_average')}</small></>}
  {pinned&&<button type="button" className="ux-row-button" disabled={!pinned.isPinned(signal)&&pinned.pins.length>=6} onClick={()=>pinned.toggle(signal)}>{t(pinned.isPinned(signal)?'stats.unpin':'stats.pin')} · {pinned.pins.length}/6 <Icon name="star"/></button>}
  <div className="sensor-detail-origin"><strong>{t('live.measurement_source')}</strong><span>{sensorSourceLabel(signal)}</span>{module&&<span>{moduleLabel(module)} <bdi>{module.address}</bdi></span>}{request&&<code dir="ltr">{request}</code>}<small>{signal.mnemonic}</small></div>
 </section>;
}
