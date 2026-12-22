import { DeviceRow } from './ConnectionSheet.jsx';
import { currentEcuObservations } from '../connectionVerification.js';
import Icon from '../icons/Icon.jsx';
import { t } from '../i18n.js';
import { useEffect } from 'react';
import { useState } from 'react';

export function OnboardingFlow({ pilot, savePilot, services, bluetooth, status, signals, initialPermissionState, canClose, onClose, onComplete }) {
  const [step, setStep] = useState('welcome');
  const [fuelPrice,setFuelPrice]=useState(pilot?.price||'');
  const [priceError,setPriceError]=useState(false);
  const needsFuel=!!pilot?.currency&&!!pilot?.fuel&&pilot.fuel!=='electric'&&!pilot.price;
  const saveFuel=()=>{
    if(!needsFuel||!fuelPrice.trim())return true;
    const price=fuelPrice.trim().replace(',','.');
    if(!/^[0-9]{1,5}(\.[0-9]{1,3})?$/.test(price)||Number(price)<=0||!savePilot?.({...pilot,price})){setPriceError(true);return false;}
    setPriceError(false);return true;
  };

  const [aiSharing, setAiSharing] = useState(() => {try{return JSON.parse(window.LotoTNative?.getOnboardingState?.()||'{}').ai_context_choice===1;}catch{return false;}});
  const supportsAiSharing = typeof window.LotoTNative?.setAiDataSharing === 'function' && initialPermissionState?.ai_context_supported === true;
  const [gpsEnabled, setGpsEnabled] = useState(Boolean(services.gps?.enabled));
  const [sensorsEnabled, setSensorsEnabled] = useState(Boolean(services.sensors?.enabled));
  const [mqttEnabled, setMqttEnabled] = useState(Boolean(services.mqtt?.enabled));
  const [mqttShareGps, setMqttShareGps] = useState(Boolean(services.mqtt?.config?.include_gps));
  const [mqttShareSensors, setMqttShareSensors] = useState(Boolean(services.mqtt?.config?.include_sensors));
  const [notificationsEnabled, setNotificationsEnabled] = useState(initialPermissionState?.notification_granted !== false);
  const [method, setMethod] = useState(null);
  const [networkHost, setNetworkHost] = useState('');
  const [networkPort, setNetworkPort] = useState('23');
  const [attemptedMethod, setAttemptedMethod] = useState(null);
  const [attemptStarted, setAttemptStarted] = useState(0);
  const devices = [...(bluetooth.devices || [])].sort((a, b) => {
    if (a.paired !== b.paired) return a.paired ? -1 : 1;
    return (b.rssi ?? -999) - (a.rssi ?? -999);
  });
  const connected = status === 'live';
  const demo = status === 'demo';
  const currentReadings = currentEcuObservations(status,signals,attemptStarted);
  const hasLiveData = currentReadings.length > 0;
  const verified = demo || (connected && hasLiveData);
  const stepIndex = step === 'welcome' ? 0 : step === 'features' ? 1 : step === 'connect' ? 2 : 3;

  useEffect(() => {
    if (!verified || step !== 'verify') return undefined;
    const timer = window.setTimeout(onComplete, 1250);
    return () => window.clearTimeout(timer);
  }, [verified, step, onComplete]);

  const applyCapabilities = () => {
    if(supportsAiSharing)window.LotoTNative.setAiDataSharing(aiSharing);
    window.LotoTNative?.configureBuiltins?.(JSON.stringify({
      gps_enabled: gpsEnabled,
      sensors_enabled: sensorsEnabled,
      mqtt: {
        enabled: mqttEnabled,
        include_gps: mqttEnabled && gpsEnabled && mqttShareGps,
        include_sensors: mqttEnabled && sensorsEnabled && mqttShareSensors,
      },
    }));
    if (notificationsEnabled) window.LotoTNative?.requestNotificationPermission?.();
    setStep('connect');
  };

  const chooseMethod = (next) => {
    setMethod(next);
    if (next === 'classic' || next === 'ble') window.LotoTNative?.scanBluetooth?.(next);
  };

  const connectBluetooth = (device) => {
    setAttemptStarted(Date.now());
    setAttemptedMethod(method);
    setStep('verify');
    window.LotoTNative?.connectBluetooth?.(device.address, device.medium || method);
  };

  const startSelectedMethod = () => {
    setAttemptStarted(Date.now());
    setAttemptedMethod(method);
    setStep('verify');
    if (method === 'demo') window.LotoTNative?.startDemo?.();
    else if (method === 'usb') window.LotoTNative?.startUsbConnection?.();
    else if (method === 'network') window.LotoTNative?.connectNetwork?.(networkHost.trim(), Number(networkPort) || 23);
  };

  const exploreDemo = () => {
    if (typeof window.LotoTNative?.startDemo !== 'function') return;
    // A quick demo never enables optional GPS, phone sensors or cloud sharing.
    window.LotoTNative?.configureBuiltins?.(JSON.stringify({
      gps_enabled: false, sensors_enabled: false,
      mqtt: { enabled: false, include_gps: false, include_sensors: false },
    }));
    setMethod('demo');
    setAttemptedMethod('demo');
    setStep('verify');
    window.LotoTNative.startDemo();
  };

  const backToConnections = () => {
    setStep('connect');
    setAttemptStarted(0);
    setAttemptedMethod(null);
    if (method === 'classic' || method === 'ble') window.LotoTNative?.scanBluetooth?.(method);
  };

  return (
    <main className="onboarding-shell">
      <div className="onboarding-orb onboarding-orb-one"/><div className="onboarding-orb onboarding-orb-two"/>
      <header className="onboarding-topbar">
        <div className="onboarding-brand"><img src="./app-icon.png" alt=""/><span>LoToTi</span></div>
        <div className="onboarding-progress" aria-label={t('onboarding.progress')}>
          {[0,1,2,3].map((index) => <i key={index} className={index <= stepIndex ? 'is-active' : ''}/>) }
        </div>
        {canClose ? <button type="button" className="onboarding-close" onClick={onClose} aria-label={t('generic.close')}><Icon name="close"/></button> : <span className="onboarding-top-spacer"/>}
      </header>

      {step === 'welcome' && (
        <section className="onboarding-stage onboarding-welcome">
          <div className="onboarding-hero-icon"><img src="./app-icon.png" alt=""/></div>
          {pilot?.name&&<p className="pilot-first-hello">{t('pilot.hello',{name:pilot.name})}</p>}
          <span className="onboarding-kicker">{t('onboarding.welcome_kicker')}</span>
          <h1>{t('onboarding.welcome_title')}</h1>
          <p>{t('onboarding.welcome_body')}</p>
          <div className="onboarding-promise-grid">
            <article><span><Icon name="health_stable"/></span><strong>{t('onboarding.promise_control')}</strong><small>{t('onboarding.promise_control_detail')}</small></article>
            <article><span><Icon name="vehicle"/></span><strong>{t('onboarding.promise_vehicle')}</strong><small>{t('onboarding.promise_vehicle_detail')}</small></article>
            <article><span><Icon name="nav_live"/></span><strong>{t('onboarding.promise_demo')}</strong><small>{t('onboarding.promise_demo_detail')}</small></article>
          </div>
          {needsFuel&&<label className="pilot-fuel-setup"><strong>{t(pilot.fuel==='diesel'?'pilot.diesel_price':'pilot.fuel_price_setup')} ({pilot.currency}/L)</strong><input type="text" inputMode="decimal" value={fuelPrice} onChange={e=>{setFuelPrice(e.target.value);setPriceError(false);}} placeholder="0,00"/><small>{t('pilot.price_optional')}</small>{priceError&&<small role="alert">{t('pilot.price_invalid')}</small>}</label>}
          <div className="onboarding-entry-actions">
            <button className="onboarding-primary" type="button" onClick={() => {if(saveFuel())setStep('features');}}>{t('onboarding.start')}<Icon name="chevron"/></button>
            <button className="onboarding-demo-shortcut" type="button" onClick={()=>{if(saveFuel())exploreDemo();}} disabled={typeof window.LotoTNative?.startDemo !== 'function'}>{t('onboarding.try_demo')}<Icon name="play"/></button>
          </div>
          <small className="onboarding-legal">{t('onboarding.change_later')}</small>
        </section>
      )}

      {step === 'features' && (
        <section className="onboarding-stage">
          <div className="onboarding-heading"><span>{t('onboarding.features_kicker')}</span><h1>{t('onboarding.features_title')}</h1><p>{t('onboarding.features_body')}</p></div>
          <div className="capability-list">
            <article className="capability-card is-core"><span className="capability-icon"><Icon name="vehicle"/></span><div><strong>{t('onboarding.core_title')}</strong><small>{t('onboarding.core_detail')}</small></div><b>{t('onboarding.required')}</b></article>
            <CapabilityChoice icon="location" checked={gpsEnabled} onChange={(v) => { setGpsEnabled(v); if (!v) setMqttShareGps(false); }} title={t('onboarding.gps_title')} detail={t('onboarding.gps_detail')}/>
            <CapabilityChoice icon="phone" checked={sensorsEnabled} onChange={(v) => { setSensorsEnabled(v); if (!v) setMqttShareSensors(false); }} title={t('onboarding.sensors_title')} detail={t('onboarding.sensors_detail')}/>
            <CapabilityChoice icon="cloud" checked={mqttEnabled} onChange={setMqttEnabled} title={t('onboarding.mqtt_title')} detail={t('onboarding.mqtt_detail')}/>
            {mqttEnabled && <div className="mqtt-sharing-choices">
              <span>{t('onboarding.mqtt_sharing')}</span>
              <CapabilityChoice compact icon="location" checked={mqttShareGps} onChange={setMqttShareGps} disabled={!gpsEnabled} title={t('onboarding.share_gps')} detail={t('onboarding.share_gps_detail')}/>
              <CapabilityChoice compact icon="phone" checked={mqttShareSensors} onChange={setMqttShareSensors} disabled={!sensorsEnabled} title={t('onboarding.share_sensors')} detail={t('onboarding.share_sensors_detail')}/>
            </div>}
            {supportsAiSharing && <CapabilityChoice icon="nav_ai" checked={aiSharing} onChange={setAiSharing} title={t('onboarding.ai_context_title')} detail={t('onboarding.ai_context_detail')}/>}
            <CapabilityChoice icon="activity" checked={notificationsEnabled} onChange={setNotificationsEnabled} title={t('onboarding.notifications_title')} detail={t('onboarding.notifications_detail')}/>
          </div>
          <div className="onboarding-actions"><button type="button" className="onboarding-secondary" onClick={() => setStep('welcome')}>{t('onboarding.back')}</button><button type="button" className="onboarding-primary" onClick={applyCapabilities}>{t('onboarding.continue')}<Icon name="chevron"/></button></div>
        </section>
      )}

      {step === 'connect' && (
        <section className="onboarding-stage">
          <div className="onboarding-heading"><span>{t('onboarding.connection_kicker')}</span><h1>{t('onboarding.connection_title')}</h1><p>{t('onboarding.connection_body')}</p></div>
          <div className="connection-method-grid">
            <ConnectionMethod icon="bluetooth" active={method === 'classic'} title={t('connection.bluetooth_classic')} detail={t('onboarding.classic_detail')} onClick={() => chooseMethod('classic')}/>
            <ConnectionMethod icon="bluetooth" active={method === 'ble'} title={t('connection.bluetooth_le')} detail={t('onboarding.ble_detail')} onClick={() => chooseMethod('ble')}/>
            <ConnectionMethod icon="usb" active={method === 'usb'} title="USB" detail={t('onboarding.usb_detail')} onClick={() => chooseMethod('usb')}/>
            <ConnectionMethod icon="wifi" active={method === 'network'} title={t('onboarding.network_title')} detail={t('onboarding.network_detail')} onClick={() => chooseMethod('network')}/>
            <ConnectionMethod icon="play" active={method === 'demo'} title={t('onboarding.demo_title')} detail={t('onboarding.demo_detail')} onClick={() => chooseMethod('demo')}/>
          </div>

          {(method === 'classic' || method === 'ble') && <div className="onboarding-device-panel">
            <header><div><strong>{method === 'ble' ? t('connection.bluetooth_le') : t('connection.bluetooth_classic')}</strong><small>{t('connection.device_count', { count: devices.length })}</small></div><button type="button" onClick={() => window.LotoTNative?.scanBluetooth?.(method)} disabled={bluetooth.scanning}><Icon name="refresh"/>{bluetooth.scanning ? t('connection.searching') : t('connection.refresh')}</button></header>
            {bluetooth.error && <div className="connection-error">{bluetooth.error}</div>}
            <div className="onboarding-device-list">
              {devices.map((device) => <DeviceRow key={`${device.medium}:${device.address}`} device={device} connected={bluetooth.connectedDevice} selected={bluetooth.selectedDevice} connecting={bluetooth.status === 'connecting'} onConnect={connectBluetooth}/>)}
              {!devices.length && <div className="onboarding-empty"><span className={bluetooth.scanning ? 'scanner-orbit is-scanning' : 'scanner-orbit'}><Icon name="bluetooth"/></span><strong>{bluetooth.scanning ? t('connection.searching_adapters') : t('connection.none')}</strong><small>{t('connection.none_help')}</small></div>}
            </div>
          </div>}

          {method === 'network' && <div className="network-onboarding-form"><label><span>{t('onboarding.network_host')}</span><input value={networkHost} onChange={(e) => setNetworkHost(e.target.value)} placeholder="192.168.0.10" inputMode="decimal" autoCapitalize="none"/></label><label><span>{t('service.port')}</span><input value={networkPort} onChange={(e) => setNetworkPort(e.target.value)} type="number" min="1" max="65535" inputMode="numeric"/></label></div>}
          {method && !['classic','ble'].includes(method) && <button className="onboarding-connect-button" type="button" disabled={method === 'network' && !networkHost.trim()} onClick={startSelectedMethod}><Icon name={method === 'usb' ? 'usb' : method === 'network' ? 'wifi' : 'play'}/><span>{method === 'demo' ? t('onboarding.start_demo') : t('onboarding.connect_now')}</span></button>}

          <div className="onboarding-actions"><button type="button" className="onboarding-secondary" onClick={() => setStep('features')}>{t('onboarding.back')}</button></div>
        </section>
      )}

      {step === 'verify' && (
        <section className="onboarding-stage onboarding-verify">
          <div className={`verification-emblem ${verified ? 'is-ready' : ''}`}><Icon name={verified ? 'health_stable' : 'activity'}/><i/></div>
          <span className="onboarding-kicker">{t('onboarding.verify_kicker')}</span>
          <h1>{verified ? t('onboarding.ready_title') : t('onboarding.verify_title')}</h1>
          <p>{verified ? t('onboarding.ready_body') : t('onboarding.verify_body')}</p>
          <div className="verification-list">
            <VerificationRow done={connected || demo} active={status === 'connecting'} title={t('onboarding.verify_transport')} detail={t(`onboarding.method_${attemptedMethod || method || 'demo'}`)}/>
            <VerificationRow done={connected || demo} active={status === 'connecting'} title={t('onboarding.verify_adapter')} detail={demo ? t('onboarding.demo_engine') : t('onboarding.elm_handshake')}/>
            <VerificationRow done={demo || hasLiveData} active={connected && !hasLiveData} title={t('onboarding.verify_ecu')} detail={t('onboarding.verify_ecu_detail')}/>
            <VerificationRow done={verified} active={(connected || demo) && !verified} title={t('onboarding.verify_data')} detail={hasLiveData ? t('onboarding.signals_received', { count: currentReadings.length }) : t('onboarding.waiting_signals')}/>
          </div>
          {bluetooth.error && <div className="connection-error verification-error">{bluetooth.error}</div>}
          {verified ? <button className="onboarding-primary onboarding-enter" type="button" onClick={onComplete}>{t('onboarding.enter_dashboard')}<Icon name="chevron"/></button> : <div className="verification-actions"><button type="button" className="onboarding-secondary" onClick={backToConnections}>{t('onboarding.change_method')}</button><button type="button" className="onboarding-ghost" onClick={() => { setAttemptedMethod('demo'); window.LotoTNative?.startDemo?.(); }}>{t('onboarding.try_demo')}</button></div>}
        </section>
      )}
    </main>
  );
}

export function CapabilityChoice({ icon, checked, onChange, title, detail, disabled = false, compact = false }) {
  return <label className={`capability-card is-choice ${checked ? 'is-selected' : ''} ${disabled ? 'is-disabled' : ''} ${compact ? 'is-compact' : ''}`}><span className="capability-icon"><Icon name={icon}/></span><div><strong>{title}</strong><small>{detail}</small></div><input type="checkbox" checked={checked} disabled={disabled} onChange={(e) => onChange(e.target.checked)}/><i className="capability-switch"/></label>;
}

export function ConnectionMethod({ icon, active, title, detail, onClick }) {
  return <button type="button" className={`connection-method ${active ? 'is-active' : ''}`} onClick={onClick}><span><Icon name={icon}/></span><div><strong>{title}</strong><small>{detail}</small></div><i>{active ? '✓' : '›'}</i></button>;
}

export function VerificationRow({ done, active, title, detail }) {
  return <article className={`verification-row ${done ? 'is-done' : ''} ${active ? 'is-active' : ''}`}><span>{done ? '✓' : active ? '…' : ''}</span><div><strong>{title}</strong><small>{detail}</small></div></article>;
}
