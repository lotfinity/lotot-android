import {useState} from 'react';
import {SignalCard} from '../components/TelemetryWidgets.jsx';
import {categoryFor,signalKey,formatValue} from '../utils/signalUtils.js';
import {t} from '../i18n.js';
import Icon from '../icons/Icon.jsx';
import '../styles/driving.css';
const primary=['engine_speed','engine_coolant_temperature','ecu_voltage','module_voltage','intake_manifold_pressure','fuel_tank_level_input','fuel_level','engine_oil_temperature'];
const tabs=[['essentials','vehicle'],['engine','engine'],['temperature','sensor_coolant'],['electrical','sensor_voltage'],['fuel','sensor_fuel'],['air','sensor_airflow'],['pressure','sensor_pressure']];
function Gauge({speed,rpm}){
 const max=220, value=speed?.value, fraction=value==null?0:Math.min(1,value/max);
 const arc=(a,b)=>{const p=v=>[150+110*Math.cos(v*Math.PI/180),150+110*Math.sin(v*Math.PI/180)];return 'M '+p(a).join(' ')+' A 110 110 0 '+(b-a>180?1:0)+' 1 '+p(b).join(' ');};
 return <div className="driving-gauge" dir="ltr"><svg viewBox="0 0 300 265" aria-hidden="true"><path d={arc(145,395)} stroke="currentColor" opacity=".13" strokeWidth="13" fill="none" strokeLinecap="round"/>{fraction>0&&<path d={arc(145,145+250*fraction)} stroke="var(--accent)" strokeWidth="13" fill="none" strokeLinecap="round"/>}{Array.from({length:12},(_,i)=>{const a=(145+i*250/11)*Math.PI/180;return <g key={i}><line x1={150+95*Math.cos(a)} y1={150+95*Math.sin(a)} x2={150+103*Math.cos(a)} y2={150+103*Math.sin(a)} stroke="currentColor" opacity=".55"/><text x={150+80*Math.cos(a)} y={154+80*Math.sin(a)} textAnchor="middle" fill="currentColor" fontSize="10">{i*20}</text></g>})}</svg><div className="driving-gauge-value"><strong>{value==null?'—':formatValue(value,0)}</strong><small>km/h</small><span>{rpm?formatValue(rpm.value,0):'—'} RPM</span></div></div>;
}
export function DrivingDashboard({ctx,mode,onExit,onMap}){
 const [tab,setTab]=useState('essentials');
 const candidates=ctx.presentation.ecu.filter(s=>!mode.locked||(primary.includes(s.mnemonic)&&Number.isFinite(s.updated_at)&&ctx.now-s.updated_at<=8000&&s.updated_at<=ctx.now+1500)).filter(s=>!s.profile&&(!s.validation||s.validation==='verified')&&!s.status_text&&typeof s.value==='number'&&Number.isFinite(s.value));
 const visibleTab=mode.locked?'essentials':tab;
 const sorted=visibleTab==='essentials'?primary.map(n=>candidates.find(s=>s.mnemonic===n)).filter(Boolean):candidates.filter(s=>categoryFor(s)===visibleTab);
 const trip=mode.trip;
 const duration=trip.seconds==null?'—':Math.floor(trip.seconds/60)+':'+String(Math.floor(trip.seconds%60)).padStart(2,'0');
 return <section className="driving-overlay" aria-label={t('driving.title')} data-native-orientation={!!window.LotoTNative?.setDrivingLandscape} data-motion-locked={mode.locked} role="dialog" aria-modal="true">
 <div className="driving-frame">
 <header className="driving-top"><strong>LoToTi</strong><span>{t('driving.title')} · {t('driving.state.'+mode.state.kind)}</span><span>{ctx.state.label}</span>{trip.simulated&&<small>{t('driving.simulated')}</small>}{mode.locked?<small className="driving-motion-notice">{t('driving.motion_lock')}</small>:<button onClick={()=>onExit()}><Icon name="close"/>{t('driving.back')}</button>}</header>
 <div className="driving-main">
 {!mode.locked&&<nav className="driving-rail" aria-label={t('explorer.categories')}>{tabs.map(([id,icon])=><button key={id} aria-label={t(id==='essentials'?'driving.essentials':'category.'+id)} aria-pressed={tab===id} onClick={()=>setTab(id)}><Icon name={icon}/></button>)}</nav>}
 <div className="driving-card-column"><small>{t(visibleTab==='essentials'?'driving.essentials':'category.'+visibleTab)}</small><div className="driving-cards" inert={mode.locked?'':undefined}>{sorted.map(s=><SignalCard key={signalKey(s)} signal={s} favorite={ctx.favorites.includes(signalKey(s))} onToggleFavorite={ctx.toggleFavorite} history={ctx.history} now={ctx.now}/>)}{!sorted.length&&<p>{t('ux.unavailable')}</p>}</div></div>
 <div className="driving-center"><Gauge speed={mode.state.speed} rpm={mode.state.rpm}/><small>{t('driving.state.'+mode.state.kind)}</small></div>
 <aside className="driving-side"><div className="driving-trip"><strong>{t('driving.trip')}</strong><div><small>{t('driving.distance')}</small><b>{trip.km==null?'—':formatValue(trip.km,2)} km</b></div><div><small>{t('driving.fuel_used')}</small><b>{trip.litres==null?'—':formatValue(trip.litres,2)} L</b></div><div><small>{t('driving.duration')}</small><b>{duration}</b></div><small>{t('driving.sampled')}</small></div>{!mode.locked&&<><button onClick={onMap}><Icon name="location"/>{t('driving.map')}</button><button onClick={()=>onExit('health')}><Icon name="health_stable"/>{t('nav.health')}<b>{ctx.diagnosticReportedCount||ctx.liveAlerts.length||''}</b></button><button onClick={()=>onExit('ai')}><Icon name="nav_ai"/>{t('nav.ai')}</button></>}</aside>
 </div>
 </div></section>;
}
