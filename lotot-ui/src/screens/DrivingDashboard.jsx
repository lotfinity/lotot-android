import {useEffect,useRef,useState} from 'react';
import {Pin,PinOff,Lock,Unlock,BatteryMedium,Fuel} from 'lucide-react';
import {SignalCard} from '../components/TelemetryWidgets.jsx';
import {signalKey,formatValue} from '../utils/signalUtils.js';
import {VehicleBrandMark,BottomNavigation} from '../components/Navigation.jsx';
import {drivingReadings,readingSlots,toggleDrivingPin} from '../drivingReadings.js';
import {drivingSample} from '../drivingState.js';
import {t} from '../i18n.js';
import DrivingMiniMap from '../components/DrivingMiniMap.jsx';
import '../styles/driving.css';
function Gauge({speed,rpm,manufacturer}){
 const max=220, value=speed?.value, fraction=value==null?0:Math.max(0,Math.min(1,value/max));
 const arc=(a,b)=>{const p=v=>[150+110*Math.cos(v*Math.PI/180),150+110*Math.sin(v*Math.PI/180)];return 'M '+p(a).join(' ')+' A 110 110 0 '+(b-a>180?1:0)+' 1 '+p(b).join(' ');};
 return <div className="driving-gauge" dir="ltr"><svg viewBox="0 0 300 265" aria-hidden="true"><path d={arc(145,395)} stroke="currentColor" opacity=".13" strokeWidth="13" fill="none" strokeLinecap="round"/>{fraction>0&&<path d={arc(145,145+250*fraction)} stroke="var(--accent)" strokeWidth="13" fill="none" strokeLinecap="round"/>}{Array.from({length:12},(_,i)=>{const a=(145+i*250/11)*Math.PI/180;return <g key={i}><line x1={150+95*Math.cos(a)} y1={150+95*Math.sin(a)} x2={150+103*Math.cos(a)} y2={150+103*Math.sin(a)} stroke="currentColor" opacity=".55"/><text x={150+80*Math.cos(a)} y={154+80*Math.sin(a)} textAnchor="middle" fill="currentColor" fontSize="10">{i*20}</text></g>})}</svg><div className="driving-gauge-value"><div className="drive-brand"><VehicleBrandMark manufacturer={manufacturer}/></div><strong>{value==null?'—':formatValue(value,0)}</strong><small>km/h</small><span>{rpm?formatValue(rpm.value,0):'—'} RPM</span></div></div>;
}

const pinKey='lototi.driving.pins.v1';
function readPins(){try{const a=JSON.parse(localStorage.getItem(pinKey)||'[]');return Array.isArray(a)?[...new Set(a.filter(x=>typeof x==='string'))].slice(0,4):[];}catch{return [];}}
export function DrivingDashboard({ctx,mode,onExit,onMap,mapSession}){
 const [pins,setPins]=useState(readPins),[holding,setHolding]=useState(false);
 const hold=useRef(null),origin=useRef(null),rail=useRef(null);
 const [autoRotate,setAutoRotate]=useState(()=>localStorage.getItem('lototi.driving.rotate')==='1');
 const [autoDim,setAutoDim]=useState(()=>localStorage.getItem('lototi.driving.dim')==='1');
 useEffect(()=>{const sync=()=>window.LotoTNative?.drivingAutoBrightness?.(autoDim&&!document.hidden);sync();document.addEventListener('visibilitychange',sync);return()=>{document.removeEventListener('visibilitychange',sync);window.LotoTNative?.drivingAutoBrightness?.(false);};},[autoDim]);
 useEffect(()=>{if(!autoRotate||!mode.locked)return;const timer=setInterval(()=>{const el=rail.current;if(!el||document.hidden||el.scrollHeight<=el.clientHeight+2)return;const step=el.firstElementChild?.getBoundingClientRect().height+3||el.clientHeight;const next=el.scrollTop+step;el.scrollTo({top:next>=el.scrollHeight-el.clientHeight+2?0:next,behavior:'auto'});},12000);return()=>clearInterval(timer);},[autoRotate,mode.locked]);
 const togglePref=(key,value,set)=>{set(!value);try{localStorage.setItem(key,value?'0':'1');}catch{}};
 const critical=ctx.liveAlerts?.find(a=>a.level==='danger'&&a.signal?.source==='obd'&&(!a.signal.validation||a.signal.validation==='verified')&&a.signal.availability!=='stale'&&Number.isFinite(a.signal.updated_at)&&ctx.now-a.signal.updated_at<=8000&&a.signal.updated_at<=ctx.now+1500);

 const cancel=()=>{clearTimeout(hold.current);hold.current=null;origin.current=null;setHolding(false);};
 useEffect(()=>()=>clearTimeout(hold.current),[]);
 useEffect(()=>{if(!mode.locked)cancel();},[mode.locked]);
 useEffect(()=>{const stop=()=>cancel();window.addEventListener('blur',stop);document.addEventListener('visibilitychange',stop);return()=>{window.removeEventListener('blur',stop);document.removeEventListener('visibilitychange',stop);};},[]);
 const start=e=>{if(!mode.locked||!e.isPrimary||e.button!==0)return;cancel();origin.current=[e.clientX,e.clientY];setHolding(true);hold.current=setTimeout(()=>{cancel();window.LotoTNative?.drivingHaptic?.();mode.unlock();},3000);};
 const move=e=>{if(origin.current&&Math.hypot(e.clientX-origin.current[0],e.clientY-origin.current[1])>12)cancel();};
 const candidates=drivingReadings(ctx.presentation.ecu,ctx.now);
 const {fixed,rotating,slots}=readingSlots(candidates,pins);
 const toggle=key=>{if(mode.locked)return;setPins(old=>{const next=toggleDrivingPin(old,key);try{localStorage.setItem(pinKey,JSON.stringify(next));}catch{}return next;});};
 const voltage=drivingSample(ctx.signals,66,['V','v'],ctx.now,32)||ctx.presentation.ecu.find(s=>['ecu_voltage','module_voltage'].includes(s.mnemonic)&&!s.profile&&(!s.validation||s.validation==='verified')&&s.availability!=='stale'&&Number.isFinite(s.updated_at)&&ctx.now-s.updated_at<=8000&&s.updated_at<=ctx.now+1500&&s.unit==='V'&&Number.isFinite(s.value)&&s.value>=0&&s.value<=32);
 const fuel=drivingSample(ctx.signals,47,['%'],ctx.now,100)||ctx.presentation.ecu.find(s=>['fuel_level','fuel_tank_level_input'].includes(s.mnemonic)&&!s.profile&&(!s.validation||s.validation==='verified')&&s.availability!=='stale'&&Number.isFinite(s.updated_at)&&ctx.now-s.updated_at<=8000&&s.updated_at<=ctx.now+1500&&s.unit==='%'&&Number.isFinite(s.value)&&s.value>=0&&s.value<=100);
 const trip=mode.trip;
 const duration=trip.seconds==null?'—':Math.floor(trip.seconds/60)+':'+String(Math.floor(trip.seconds%60)).padStart(2,'0');
 const card=(s,key,pinned)=> <div className="drive-reading" key={key}>{s?<SignalCard signal={s} favorite={false} onToggleFavorite={()=>{}} history={ctx.history} now={ctx.now}/>:<div className="drive-missing">{t('ux.unavailable')}</div>}{!mode.locked&&(pinned||pins.length<4)&&<button className="drive-pin" onClick={()=>toggle(key)} aria-label={t(pinned?'driving.unpin':'driving.pin')}>{pinned?<PinOff/>:<Pin/>}</button>}{mode.locked&&pinned&&<Pin className="drive-pinned-icon"/>}</div>;
 return <section className="driving-overlay" aria-label={t('driving.title')} data-native-orientation={!!window.LotoTNative?.setDrivingLandscape} data-motion-locked={mode.locked} role="dialog" aria-modal="true" onPointerDown={start} onPointerMove={move} onPointerUp={cancel} onPointerCancel={cancel} onPointerLeave={cancel}>
 <div className="driving-frame">
 <header className="driving-top"><strong>LoToTi</strong><span>{t('driving.title')} · {t('driving.state.'+mode.state.kind)}</span><span>{ctx.state.label}</span>{trip.simulated&&<small>{t('driving.simulated')}</small>}<small className="driving-motion-notice">{mode.locked?t('driving.focus'):t('driving.controls_open')}</small></header>
 {critical&&<div className="drive-critical" role="alert">{t('driving.critical')} · {critical.message}</div>}
 <div className="driving-main">
 <div className="driving-card-column"><div className="drive-column-title"><strong>{t('driving.live_readings')}</strong><small><Pin size={12}/> {pins.length}/4</small></div>
 <div className="drive-reading-grid" style={{'--pins':fixed.length,'--slots':slots}}>
 {fixed.map(x=>card(x.signal,x.key,true))}
 <div ref={rail} className="drive-rotating" tabIndex={0} aria-label={t('driving.live_readings')} style={{'--slots':slots}}>{rotating.map(s=>card(s,signalKey(s),false))}{!rotating.length&&<div className="drive-missing">{t('ux.unavailable')}</div>}</div>
 </div></div>
 <div className="driving-center"><Gauge speed={mode.state.speed} rpm={mode.state.rpm} manufacturer={ctx.vehicle?.manufacturer}/><small>{t('driving.state.'+mode.state.kind)}</small>
 <div className="drive-fixed" dir="ltr"><div aria-label={t('overview.voltage')}><BatteryMedium/><b>{voltage?formatValue(voltage.value,1):'—'} <small>V</small></b></div><div aria-label={t('overview.fuel')}><Fuel/><b>{fuel?formatValue(fuel.value,1):'—'} <small>%</small></b></div></div>
 {mode.locked?<div className={'drive-unlock'+(holding?' holding':'')}><Lock size={14}/><span>{t('driving.hold_unlock')}</span></div>:<button className="drive-unlock" onClick={mode.relock} disabled={!mode.motionLocked}><Unlock size={14}/>{t('driving.relock')}</button>}
 </div>
 <aside className="driving-side"><div className="driving-trip"><strong>{t('driving.trip')}</strong><div><small>{t('driving.distance')}</small><b>{trip.km==null?'—':formatValue(trip.km,2)} km</b></div><div><small>{t('driving.fuel_used')}</small><b>{trip.litres==null?'—':formatValue(trip.litres,2)} L</b></div><div><small>{t('driving.duration')}</small><b>{duration}</b></div><small>{t('driving.sampled')}</small></div><DrivingMiniMap ctx={ctx} locked={mode.locked} onMap={onMap} session={mapSession}/></aside>
 </div>
 {!mode.locked&&<div className="drive-nav"><button aria-pressed={autoRotate} onClick={()=>togglePref('lototi.driving.rotate',autoRotate,setAutoRotate)}>{t('driving.rotate')}</button><button aria-pressed={autoDim} onClick={()=>togglePref('lototi.driving.dim',autoDim,setAutoDim)}>{t('driving.dim')}</button><BottomNavigation active="" onChange={onExit}/><button onClick={()=>onMap()}>{t('driving.map')}</button><button onClick={()=>onExit()}>{t('driving.back')}</button></div>}
 </div></section>;
}
