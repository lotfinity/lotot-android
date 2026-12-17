import {useState} from 'react';
import {t} from '../i18n.js';
import {formatValue,signalLabel} from '../utils/signalUtils.js';
import ArtworkLoader from './ArtworkLoader.jsx';
import {visualDashboardReading} from '../dashboardAssets.js';
import Icon from '../icons/Icon.jsx';

const metrics=[
  {label:'drive.speed',icon:'speed',names:['vehicle_speed'],unit:'km/h',digits:0},
  {label:'drive.rpm',icon:'rpm',names:['engine_speed'],unit:'rpm',digits:0},
  {label:'overview.coolant',icon:'sensor_coolant',names:['engine_coolant_temperature','coolant_temp'],unit:'°C',digits:0},
  {label:'overview.voltage',icon:'sensor_voltage',names:['ecu_voltage','module_voltage'],unit:'V',digits:1},
  {label:'overview.fuel',icon:'sensor_fuel',names:['fuel_level','fuel_tank_level_input'],unit:'%',digits:0},
  {label:'overview.oil',icon:'sensor_oil',names:['engine_oil_temperature'],unit:'°C',digits:0},
];
// Keep the six-card grid balanced when the engine is stopped, without
// restoring driving-only instruments to the parked dashboard.
const parkedMetrics=[
  ...metrics.slice(2),
  {label:'overview.intake',icon:'sensor_intake',names:['intake_manifold_pressure','intake_pressure'],unit:'kPa',digits:0},
  {label:'overview.airflow',icon:'sensor_airflow',names:['mass_airflow','maf'],unit:'g/s',digits:1},
];
function Value({reading,unit,digits}) {
  return reading?<bdi className="visual-reading"><strong>{formatValue(reading.value,digits??null)}</strong><small>{reading.unit||unit||''}</small>{reading.visualProvenance&&<small className="visual-equivalent-mark" title={reading.visualProvenance==='candidate'?t('profile.candidate_value'):'VAG UDS'}>{reading.visualProvenance==='candidate'?'VAG*':'VAG'}</small>}</bdi>:<span className="visual-unavailable"><strong>—</strong><small>{t('ux.unavailable')}</small></span>;
}
export default function VisualVehicleDashboard({pack,vehicle,signals,onOpenData,vehicleAssets,identity,readingsLink,parked=false}) {
  const [selected,setSelected]=useState('core');
  const [engineOpen,setEngineOpen]=useState(false);
  const conceptArtwork=import.meta.env.DEV && pack.id==='audi-q3-8u' ? '/src/dev/audi-q3-diagonal-hd.png' : null;
  const groupIcons={core:'engine',cooling:'sensor_coolant',air:'sensor_airflow',pressure:'sensor_pressure',electrical:'sensor_voltage'};
  const group=pack.engine?.hotspots.find(h=>h.id===selected)||pack.engine?.hotspots[0];
  return <div className="visual-dashboard" data-dashboard-pack={pack.id}>
    <section className="visual-card visual-hero cockpit-hero" aria-label={t('dashboard.vehicle_visual')}>
      <div className="cockpit-scene">
        {identity}
        <ArtworkLoader className={'visual-car-stage cockpit-car'+(conceptArtwork?' cockpit-concept-art':'')} ratio={conceptArtwork?'1358 / 750':'1536 / 1024'} bundled={conceptArtwork||pack.front} remote={vehicleAssets} alt={pack.title} icon="vehicle"/>
      </div>
      <div className="visual-source-row"><span className="visual-source">{t(pack.recorded?'dashboard.recorded':pack.provisional?'dashboard.profile_candidate':'drive.live')}</span></div>
      <div className="visual-metrics">{(parked?parkedMetrics:metrics).map(m=><div key={m.label}><span className="visual-metric-label"><Icon name={m.icon}/>{t(m.label)}</span><Value reading={visualDashboardReading(signals,m.names,vehicle)} unit={m.unit} digits={m.digits}/></div>)}</div>
      {signals.some(s=>s.dashboard_evidence==='reference_candidate_oil')&&visualDashboardReading(signals,['engine_oil_temperature'],vehicle)?.visualProvenance==='candidate'&&<small className="visual-note">* {t('profile.candidate_value')}</small>}{readingsLink}
    </section>
    {pack.engine&&<section className="visual-card visual-engine cockpit-engine" aria-label={t('dashboard.engine_visual')}>
      <header className="cockpit-engine-header"><button className="cockpit-engine-toggle" type="button" aria-expanded={engineOpen} onClick={()=>setEngineOpen(v=>!v)}><Icon name="engine"/><span><strong>{t('dashboard.engine_visual')}</strong><small>{pack.engine.title}</small></span><span className={'cockpit-chevron'+(engineOpen?' open':'')}><Icon name="chevron"/></span></button></header>
      {!engineOpen&&!parked&&<div className="cockpit-groups">{pack.engine.hotspots.map(h=><button key={h.id} type="button" aria-label={t(h.label)} aria-pressed={h.id===group.id} onClick={()=>setSelected(h.id)}><Icon name={groupIcons[h.id]||'engine'}/></button>)}</div>}
      {engineOpen&&<><p className="visual-note">{t(pack.engine.referenceKey)}</p>
      <ArtworkLoader className="visual-engine-stage" ratio={pack.engine.aspectRatio} bundled={pack.engine.image} remote={vehicleAssets} alt={t('dashboard.engine_visual')} icon="engine">
        {pack.engine.hotspots.map(h=><button key={h.id} type="button" className={'visual-hotspot'+(h.id===group.id?' selected':'')} style={{left:h.x+'%',top:h.y+'%'}} aria-label={t(h.label)} aria-pressed={h.id===group.id} onClick={()=>setSelected(h.id)}><Icon name={groupIcons[h.id]||'engine'}/></button>)}
      </ArtworkLoader></>}
      {(!parked||engineOpen)&&<div className={"visual-system-detail"+(!engineOpen?" cockpit-compact-detail":"")}><h3><Icon name={groupIcons[group.id]||'engine'}/>{t(group.label)}</h3>{group.signals.map(names=>{const r=visualDashboardReading(signals,names,vehicle);return <div key={names[0]}><span>{r?signalLabel(r):t('signal.'+names[0],{},names[0])}</span><Value reading={r}/></div>})}<button className="visual-open-data" type="button" onClick={()=>onOpenData(group.category)}>{t('nav.action.view_readings')} <Icon name="chevron"/></button></div>}
    </section>}
  </div>;
}
