import {PilotWelcome} from '../components/PilotWelcome.jsx';
import {PinnedOverview} from '../components/PinnedOverview.jsx';
import {ParkedContext} from '../components/ParkedContext.jsx';
import {resolveDashboardAssets} from '../dashboardAssets.js';
import VisualVehicleDashboard from '../components/VisualVehicleDashboard.jsx';
import { DiagnosticJourney } from '../components/DiagnosticJourney.jsx';
import { CriticalMetrics } from '../components/TelemetryWidgets.jsx';
import { DriveOverview } from '../components/OverviewWidgets.jsx';
import { HealthOverview } from '../components/OverviewWidgets.jsx';
import Icon from '../icons/Icon.jsx';
import { VehicleBrandMark } from '../components/Navigation.jsx';
import { t } from '../i18n.js';

function VehicleIdentity({vehicle,status,compact=false,engineTitle}){
  const name=[vehicle?.manufacturer,vehicle?.model,vehicle?.model_year].filter(Boolean).join(' ') || t('ux.vehicle_unknown');
  const verified=vehicle?.identity_verified===true;
  const label=status==='demo'?t('status.demo'):verified?t('identity.verified'):vehicle?.identity_status==='reading'||vehicle?.identity_status==='pending'||status==='connecting'?t('identity.reading'):t('identity.unverified');
  return <div className="overview-identity-content">
    <div className="identity-heading"><VehicleBrandMark manufacturer={vehicle?.manufacturer} fallback="vehicle"/><div>{!compact&&<small>{t('identity.title')}</small>}<h2>{name}</h2>{compact&&engineTitle&&<small>{engineTitle}</small>}</div><span className={verified?'identity-ok':'identity-pending'}>{label}</span></div>
    <details className="overview-identity-details"><summary>{t('identity.details')}</summary>
      <div className="identity-vin"><small>VIN</small><bdi>{vehicle?.vin||'—'}</bdi></div>
      <div className="identity-vin"><small>{t('dashboard.calibration')}</small><bdi>{vehicle?.calibration_id||'—'}</bdi></div>
      <div className="identity-fields"><span>{t('identity.engine')}</span><b>{vehicle?.engine||t('identity.unknown')}</b><span>{t('identity.profile')}</span><b>{vehicle?.profile_id||'—'}</b></div>
      {Object.entries(vehicle?.modules||{}).map(([address,module])=><div className="identity-module" key={address}><strong>{address} · {module.name||'ECU'}</strong>{Object.entries(module).filter(([k])=>k!=='name').map(([key,value])=><div key={key}><small>{key.replaceAll('_',' ')}</small><bdi>{value}</bdi></div>)}</div>)}
    </details>
  </div>;
}

export function OverviewPage({ ctx, vehicleAssets, driving, showMap, onStats, stats, pinned, savePilot }) {
  const { vehicle, presentation, openConnection, connected, connectionAction, demoScenario, journey, runJourneyAction, diagnosticReportedCount, healthIcon, historyOf, lastCapturedAt, lastDevice, liveAlerts, nativeAvailable, navigationGuide, now, overviewOpening, readings, setActiveTab, signals, state, status, valueOf } = ctx;
  const parked=driving?.state.kind==='stationary_off';
  const visual=resolveDashboardAssets(status,vehicle,presentation.assessable);
  const openSystem=category=>{ctx.setQuery('');ctx.setCategory(category);setActiveTab('live');};
  const currentValue = (...names) => {
    if (!presentation.assessable) return null;
    return names.map(n=>presentation.ecu.find(s=>s.mnemonic===n)?.value).find(v=>v!=null) ?? null;
  };
  const currentReadings = {vehicle_speed:currentValue('vehicle_speed'),engine_rpm:currentValue('engine_speed'),engine_load:currentValue('engine_load_calculated'),module_voltage:currentValue('ecu_voltage','module_voltage'),maf:currentValue('mass_airflow')};
  const readingsLink=<button type="button" className="overview-readings-link" onClick={()=>setActiveTab('live')}><Icon name="sensor_pressure"/><span>{t('connection.live_signals',{count:presentation.ecu.length})}</span><small>{t('nav.action.view_readings')}</small><Icon name="chevron"/></button>;
  return (
<section className="app-page app-page-overview">
            {ctx.pilot&&<PilotWelcome pilot={ctx.pilot} onSave={savePilot}/>}
            {['live','connecting','demo'].includes(status) && !visual && <section className="identity-card overview-identity" aria-label={t('identity.title')}>
              <VehicleIdentity vehicle={vehicle} status={status}/>
            </section>}
            {visual?<VisualVehicleDashboard key={visual.id+":"+(vehicleAssets?.revision||"bundled")} pack={visual} vehicleAssets={vehicleAssets} vehicle={vehicle} signals={presentation.ecu} parked={parked} readingsLink={readingsLink} identity={<VehicleIdentity vehicle={vehicle} status={status} compact engineTitle={visual.engine?.title}/>} onOpenData={openSystem}/>:parked?null:<DriveOverview dataAvailable={presentation.assessable} readings={currentReadings} valueOf={currentValue} historyOf={presentation.assessable ? historyOf : () => []}/>}
            {!visual&&readingsLink}
            {parked&&driving&&<ParkedContext ctx={ctx} mode={driving} onMap={showMap}/>}
            {driving&&<div className="driving-status-row"><small>{t('driving.state.'+driving.state.kind)}</small>{driving.preference!=='technical'&&<button type="button" className="ux-row-button" onClick={driving.enter}>{t('driving.open')}<Icon name="chevron"/></button>}</div>}
            <button type="button" className="compact-health-link" onClick={() => setActiveTab('health')}>
              <Icon name={presentation.assessable ? healthIcon : 'obd_disconnected'}/>
              <span><strong>{presentation.assessable ? (liveAlerts.length || diagnosticReportedCount>0 || ctx.diagnosticMil===true || ctx.diagnosticMil===1 || ctx.diagnosticDtcs?.length) ? t('health.watch') : t('ux.health_limited') : t('ux.no_vehicle_health')}</strong><small>{presentation.ecu.length} ECU · {liveAlerts.length} {t('page.health.active_kicker')}</small></span><Icon name="chevron"/>
            </button>
            {!visual&&<CriticalMetrics readings={currentReadings} valueOf={currentValue}/>}
            <button type="button" className="stats-overview-link" onClick={onStats}><Icon name="speed"/><span><strong>{t('stats.title')}</strong><small>{t('stats.subtitle')}</small></span><Icon name="chevron"/></button>
            <PinnedOverview ctx={ctx} pinned={pinned} onBrowse={()=>setActiveTab('live')}/>
            <details className="ux-disclosure"><summary>{t('ux.show_journey')}</summary><DiagnosticJourney journey={journey} isDemo={status === 'demo'} onAction={runJourneyAction}/></details>
          </section>
  );
}
