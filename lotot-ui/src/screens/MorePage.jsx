import GuidedCapture from '../components/GuidedCapture.jsx';
import WorkshopBeta from '../components/WorkshopBeta.jsx';
import { MaintenanceTimeline, ReplayTimeline } from '../components/MaintenanceTimeline.jsx';
import { useState, useEffect } from 'react';
import { DEMO_SCENARIOS } from '../config/appConfig.js';
import Icon from '../icons/Icon.jsx';
import { RECORDED_VEHICLES } from '../config/appConfig.js';
import { ServiceTile } from '../components/ServicesSheet.jsx';
import { VehicleBrandMark } from '../components/Navigation.jsx';
import { ageLabel } from '../utils/signalUtils.js';
import { demoScenarioName } from '../config/appConfig.js';
import { languageOption } from '../config/appConfig.js';
import { t } from '../i18n.js';
import {DiagnosticDataCredits} from '../components/DiagnosticDataCredits.jsx';
import {resolveDashboardAssets} from '../dashboardAssets.js';
import ArtworkLoader from '../components/ArtworkLoader.jsx';

export function MorePage({ ctx, driving, vehicleAssets, section, setSection, onTour }) {
  const { vehicle, openConnection, connected, connectionAction, demoCatalogTab, demoScenario, gatewayDetail, languagePreference, lastDevice, nativeAvailable, now, reopenOnboarding, selectDemoScenario, services, setAppearanceOpen, setDemoCatalogTab, setServicesOpen, startSelectedDemo, state, status } = ctx;
  const [saved,setSaved]=useState(()=>{try{const v=JSON.parse(localStorage.getItem('lotot-vehicle-notes')||'[]');return Array.isArray(v)?v.filter(x=>x&&typeof x.name==='string'):[]}catch{return []}});
  const [name,setName]=useState('');
  const [garage,setGarage]=useState({});
  useEffect(()=>{const refresh=()=>{try{setGarage(JSON.parse(window.LotoTNative?.getGarageState?.()||'{}'));}catch{setGarage({});}};refresh();const timer=setInterval(refresh,2000);return()=>clearInterval(timer);},[]);
  const [profileState,setProfileState]=useState('disabled');
  const [audiState,setAudiState]=useState('disabled');
  const [profileIdentity,setProfileIdentity]=useState('');
  const [confirmProfile,setConfirmProfile]=useState(false);
  useEffect(()=>{
    const refresh=()=>{try{setProfileState(window.LotoTNative?.getPeugeotProfileState?.()||'disabled');setProfileIdentity(window.LotoTNative?.getPeugeotProfileIdentity?.()||'');setAudiState(window.LotoTNative?.getAudiProfileState?.()||'disabled');}catch{}};
    refresh();const timer=setInterval(refresh,1000);return()=>clearInterval(timer);
  },[]);
  const profileEnabled=['waiting','checking','reading','candidate_active','probing'].includes(profileState);
  const profileAction=()=>{window.LotoTNative?.enablePeugeotProfile?.(!profileEnabled);setConfirmProfile(false);};

  const saveNotes=next=>{setSaved(next);localStorage.setItem('lotot-vehicle-notes',JSON.stringify(next));};
  const addNote=()=>{if(!name.trim())return;saveNotes([...saved,{id:Date.now(),name:name.trim().slice(0,100)}]);setName('');};
  const pack=resolveDashboardAssets(status,vehicle,ctx.presentation.assessable);
  const currentVehicle=status==='live'&&vehicle&&!vehicle.vin_synthetic;
  const vehicleName=currentVehicle?[vehicle.manufacturer,vehicle.model,vehicle.model_year].filter(Boolean).join(' '):'';
  const adapter=lastDevice?.name||connected?.name||t('ux.none_saved');
  const titleKeys={vehicle:'ux.vehicle_connection',driving:'driving.title',cloud:'settings.cloud',demo:'settings.demo',advanced:'ux.advanced_diagnostics',workshop:'workshop.title',garage:'garage.title',notes:'ux.saved_vehicles',about:'settings.about'};
  const updateAvailable=!!window.LotoTNative?.openOtaUpdates&&window.LotoTNative?.developmentUpdatesAvailable?.()!==false;
  const row=(id,icon,label,detail,action,disabled=false)=><button key={id} type="button" data-setting={id} className="settings-entry" onClick={action||(()=>setSection(id))} disabled={disabled}><span className="settings-icon"><Icon name={icon}/></span><span className="settings-copy"><strong>{label}</strong>{detail&&<small>{detail}</small>}</span><Icon name="chevron" className="settings-chevron"/></button>;
  const group=(label,children)=><section className="settings-group"><h2>{label}</h2><div className="settings-list">{children}</div></section>;
  const back=()=>setSection('');
  return <section className="app-page app-page-more settings-workspace" data-settings-section={section||'home'}>
    {section?<header className="settings-subhead"><button type="button" className="settings-back" onClick={back} aria-label={t('settings.back')}><Icon name="chevron"/></button><h1>{t(titleKeys[section]||'ux.settings')}</h1></header>:<>
      <header className="settings-heading"><h1>{t('ux.settings')}</h1></header>
      <div className="settings-vehicle-card">
        <div className="settings-car-art">{pack?<ArtworkLoader key={pack.id+':'+(vehicleAssets?.revision||'bundled')} bundled={pack.id==='audi-q3-8u'?'./vehicle-assets/audi-q3-8u/cockpit.png':pack.front} remote={vehicleAssets} alt={pack.title} icon="vehicle" className="settings-car-image" ratio="1358 / 750"/>:<Icon name="vehicle"/>}</div>
        <button type="button" className="settings-car-detail" onClick={()=>setSection('vehicle')}><span className="settings-car-copy"><small className={ctx.presentation.kind==='ecu_online'?'settings-connected':''}><i/>{state.label}</small><strong>{vehicleName||t(status==='demo'?'status.demo':status==='live'?'ux.vehicle_unknown':'ux.no_connected_vehicle')}</strong>{currentVehicle&&vehicle.engine&&<small>{vehicle.engine}</small>}<small>{adapter}</small></span><Icon name="chevron" className="settings-chevron"/></button>
      </div>
      {group(t('settings.vehicle'),[
        row('connection','obd_connected',connected?t('action.connection'):status==='lost'&&lastDevice?t('action.reconnect'):t('action.connection'),adapter,()=>status==='lost'&&lastDevice?connectionAction():openConnection()),
        driving&&row('driving','speed',t('driving.title'),t('driving.mode.'+driving.preference)),
        row('garage','vehicle',t('garage.title')),
        row('notes','vehicle',t('ux.saved_vehicles'),saved.length?String(saved.length):null),
      ])}
      {group(t('settings.preferences'),[
        row('appearance','nav_more',t('settings.appearance'),languageOption(languagePreference).labelKey?t(languageOption(languagePreference).labelKey):languageOption(languagePreference).label,()=>setAppearanceOpen(true)),
        row('privacy','health_stable',t('action.setup_privacy'),null,reopenOnboarding),
        ...(ctx.initialOnboarding?.ai_context_supported && window.LotoTNative?.openAiPrivacy?[row('ai-privacy','nav_ai',t('onboarding.ai_context_title'),null,()=>window.LotoTNative.openAiPrivacy())]:[]),
        row('cloud','cloud',t('settings.cloud'),ctx.aiConnectionLabel),
      ])}
      {group(t('settings.application'),[
        updateAvailable&&row('updates','refresh',t('ota.updates'),null,()=>window.LotoTNative.openOtaUpdates()),
        row('demo','play',t('settings.demo')),
        row('advanced','tool',t('ux.advanced_diagnostics')),
        row('workshop','tool',t('workshop.title')),
        row('tour','play',t('tour.replay'),null,onTour),
        row('about','nav_more',t('settings.about')),
      ])}
    </>}
    {section==='vehicle'&&<><div className="settings-panel">
              
              <div className="ux-vehicle-info"><small>{t('ux.vehicle_current')}</small><strong>{status==='live'&&vehicle&&!vehicle.vin_synthetic?[vehicle.manufacturer,vehicle.model,vehicle.model_year,vehicle.engine].filter(Boolean).join(' ')||t('ux.vehicle_unknown'):t('ux.no_connected_vehicle',{},'No vehicle connected')}</strong>
              {status==='live'&&vehicle?.vin&&!vehicle.vin_synthetic&&<bdi>{vehicle.vin}</bdi>}
              <small>{t('ux.adapter_remembered')}</small><button className="ux-row-button" type="button" onClick={openConnection}>{lastDevice?.name||connected?.name||t('ux.none_saved')} <Icon name="chevron"/></button></div>
            </div>{row('connection-action','obd_connected',connected?t('action.connection'):status==='lost'&&lastDevice?t('action.reconnect'):t('action.connect'),null,connectionAction,!nativeAvailable)}</>}
    {section==='driving'&&<>{driving&&<div className="settings-panel"><div className="driving-preferences">{['technical','manual','auto'].map(v=><label key={v}><input type="radio" name="driving-mode" checked={driving.preference===v} onChange={()=>driving.changePreference(v)}/><span>{t('driving.mode.'+v)}</span></label>)}<small>{t('driving.preference_note')}</small>{driving.preference!=='technical'&&<button type="button" className="ux-row-button" onClick={driving.enter}>{t('driving.open')}<Icon name="chevron"/></button>}</div></div>}</>}
    {section==='cloud'&&<>{row('ai','nav_ai',t('ai.title'),ctx.aiConnectionLabel,()=>{back();ctx.setActiveTab('ai')})}<div className="settings-panel"><section className="builtins-panel">
              <header className="builtins-header"><div><span>{t('service.integrated')}</span><h2>{t('service.sources_cloud')}</h2></div><button type="button" onClick={() => setServicesOpen(true)}><Icon name="sliders"/><span>{t('generic.configure')}</span></button></header>
              <div className="service-grid">
                <ServiceTile icon="location" title={t('service.gps_position')} service={services.gps} detail={services.gps?.last_update ? ageLabel(services.gps.last_update, now) : services.gps?.permission_granted ? t('service.ready_location') : t('service.permission_required')} onClick={() => setServicesOpen(true)}/>
                <ServiceTile icon="phone" title={t('service.phone_sensors')} service={services.sensors} detail={services.sensors?.last_update ? ageLabel(services.sensors.last_update, now) : t('service.accelerometer')} onClick={() => setServicesOpen(true)}/>
                <ServiceTile icon="cloud" title={t('service.cloud_gateway')} kind="mqtt" service={services.mqtt} detail={gatewayDetail} onClick={() => setServicesOpen(true)}/>
              </div>
              <p className="builtins-note">{t('service.note')}</p>
            </section></div></>}
    {section==='demo'&&<><div className="settings-panel"><section className="demo-lab-panel">
              <header className="demo-lab-header">
                <div><span>{t('demo.kicker')}</span><h2>{t('demo.title')}</h2><p>{t('demo.detail')}</p></div>
                <span className={`demo-runtime-badge ${status === 'demo' ? 'is-running' : ''}`}><i/>{status === 'demo' ? t('demo.running') : t('demo.ready')}</span>
              </header>
              <div className="demo-mode-tabs" role="group" aria-label={t('demo.mode_title')}>
                <button type="button" className={demoCatalogTab === 'interactive' ? 'is-active' : ''} onClick={() => {setDemoCatalogTab('interactive');selectDemoScenario('healthy');}}>{t('demo.mode_interactive')}</button>
                <button type="button" className={demoCatalogTab === 'recorded' ? 'is-active' : ''} onClick={() => {setDemoCatalogTab('recorded');selectDemoScenario(RECORDED_VEHICLES[0].id);}}>{t('demo.mode_recorded')}</button>
              </div>
              {demoCatalogTab === 'recorded' ? (
                <>
                  <p className="demo-dataset-note">{t('demo.replay_caution')} <a href="https://github.com/AbouAbdallah-Lounis/OBD-Dataset" target="_blank" rel="noopener noreferrer">DieselOBD · CC BY 4.0</a></p>
                  <div className="demo-vehicle-grid">
                    {RECORDED_VEHICLES.map((item) => (
                      <button type="button" key={item.id} className={`demo-vehicle-option ${demoScenario === item.id ? 'is-active' : ''}`} onClick={() => selectDemoScenario(item.id)}>
                        <span><VehicleBrandMark manufacturer={item.brand}/></span>
                        <div><strong>{item.nameKey ? t(item.nameKey) : item.name}</strong><small dir="ltr">{item.codes}</small></div>
                        {demoScenario === item.id && <Icon name="check"/>}
                      </button>
                    ))}
                  </div>
                </>
              ) : (
                <div className="demo-scenario-grid">
                  {DEMO_SCENARIOS.map((item) => (
                    <button type="button" key={item.id} className={demoScenario === item.id ? 'is-active' : ''} onClick={() => selectDemoScenario(item.id)}>
                      <span><Icon name={item.icon}/></span>
                      <div><strong>{t(item.labelKey)}</strong><small>{t(item.detailKey)}</small></div>
                      {item.code && <code dir="ltr">{item.code}</code>}
                    </button>
                  ))}
                </div>
              )}
              <div className="demo-lab-footer">
                <div><small>{t('demo.selected')}</small><strong>{demoScenarioName(demoScenario)}</strong></div>
                <button type="button" onClick={startSelectedDemo} disabled={!nativeAvailable}><Icon name="play"/><span>{status === 'demo' ? t('demo.apply') : t('demo.start')}</span></button>
              </div>
            </section></div></>}
    {section==='workshop'&&<WorkshopBeta ctx={ctx}/>}
    {section==='advanced'&&<>{status==='live'&&window.LotoTNative?.openEcuSelection&&row('ecu-selection','tool',t('settings.ecu_selection'),null,()=>window.LotoTNative.openEcuSelection())}{row('native-tools','tool',t('action.advanced_settings'),null,()=>window.LotoTNative?.openNativeTools?.(),!nativeAvailable)}<div className="settings-panel" data-advanced-diagnostics>
              {status==='live'&&vehicle?.calibration_id&&<div className="ux-vehicle-info"><small>{t("garage.calibration_id")} : <bdi>{vehicle.calibration_id}</bdi></small></div>}
              <details className="ux-disclosure"><summary>{t('ux.manual_profiles',{},'Manual ECU profiles')}</summary>
              {vehicle?.candidate_profile_id==='audi_q3_8u_cuwa_edc17c64'&&<div className="ux-vehicle-info">
                <strong>Audi Q3 8U · CUWA / EA288</strong>
                <small>{t("garage.audi_candidate")}</small>
                <small>{t('profile.state.'+audiState,{},audiState)}</small>
                <small>{t('garage.candidate_responses',{count:Object.values(vehicle.enhanced_support||{}).filter(s=>s==='response_valid').length,total:vehicle.audi_candidate_count||0})}</small>
                <button type="button" className="ux-row-button" disabled={!nativeAvailable||status!=='live'} onClick={()=>window.LotoTNative?.pauseAudiProfile?.(audiState!=='paused')}>{t(audiState==='paused'?'profile.start':'profile.stop')}</button>
              </div>}
              <div className="ux-vehicle-info">
                <strong>Peugeot 208 I · 2014 · 1.6 HDi</strong>
                <small>Bosch EDC17C10_BR2 · PSA-RE</small>
                <small>{t('profile.experimental')}</small>
                <small>{t('profile.state.'+profileState,{},profileState)}</small>{profileIdentity&&<small>{t("garage.ecu_hardware")} : <bdi>{profileIdentity}</bdi></small>}
                {!profileEnabled&&<label className="ux-profile-confirm"><input type="checkbox" checked={confirmProfile} onChange={e=>setConfirmProfile(e.target.checked)}/>{t('profile.confirm')}</label>}
                <button type="button" className="ux-row-button" disabled={!nativeAvailable||(!profileEnabled&&(!confirmProfile||status!=='live'))} onClick={profileAction}>{t(profileEnabled?'profile.stop':'profile.start')}</button>
              </div>
              </details>
              <GuidedCapture status={status}/>
            </div></>}
    {section==='garage'&&<><div className="settings-panel">
              {garage.status==='ready'&&Array.isArray(garage.records)?<>
                {garage.records.filter(v=>v.kind==='physical').map(v=><div className="ux-vehicle-info" key={v.id}>
                  <strong>{v.label}</strong><small>{v.detail}</small><small>{t('garage.identity_pending',{},'Identity not linked · recording off')}</small>
                  <MaintenanceTimeline vehicle={v} garage={garage}/>
                </div>)}
                <div className="ux-vehicle-info"><strong>{t('garage.replay_lab',{},'Recorded vehicle lab')}</strong><small>{t('garage.replay_notice',{},'Replay history is separate from physical vehicles.')}</small></div>
                {garage.records.filter(v=>v.kind==='replay').map(v=><div className="ux-vehicle-info" key={v.id}>
                  <strong>{v.label}</strong><small>{v.detail}</small>
                  <small>{v.recording?t('garage.recording',{},'Recording replay history'):t('garage.saved',{},'Saved replay history')}</small>
                  <small>{v.samples} {t('garage.samples',{},'samples')} · {v.events} {t('garage.events',{},'diagnostic events')}</small>
                  <ReplayTimeline vehicle={v}/>
                </div>)}
              </>:<div className="ux-vehicle-info"><small>{t('settings.garage_empty')}</small></div>}
            </div>{row('notes','vehicle',t('ux.saved_vehicles'))}</>}
    {section==='notes'&&<><div className="settings-panel settings-notes">
              <small>{t('ux.vehicle_note')}</small>
              {saved.map(v=><div className="ux-saved-vehicle" key={v.id}><span>{v.name}</span><button type="button" onClick={()=>saveNotes(saved.filter(x=>x.id!==v.id))}>{t('ux.vehicle_delete')}</button></div>)}
              <form className="ux-vehicle-form" onSubmit={e=>{e.preventDefault();addNote();}}><input value={name} maxLength={100} onChange={e=>setName(e.target.value)} placeholder={t('ux.vehicle_name')} aria-label={t('ux.vehicle_name')}/><button type="submit" disabled={!name.trim()}>{t('ux.vehicle_save')}</button></form>
            </div></>}
    {section==='about'&&<><div className="settings-panel"><strong>LoToTi</strong><p>{t('footer.copy')}</p><p>{t('settings.about_licenses')}</p></div><DiagnosticDataCredits/></>}
  </section>;
}
