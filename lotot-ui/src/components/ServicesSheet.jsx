import { EMPTY_BUILTINS } from '../config/appConfig.js';
import Icon from '../icons/Icon.jsx';
import { NavigationCue } from './Navigation.jsx';
import React from 'react';
import { signalKey } from '../utils/signalUtils.js';
import { signalLabel } from '../utils/signalUtils.js';
import { t } from '../i18n.js';
import { useEffect } from 'react';
import { useState } from 'react';

export function serviceLabel(service, kind) {
  if (!service?.enabled) return t('generic.disabled');
  if (service.status === 'active' || service.status === 'online') return t('generic.active');
  if (service.status === 'up_to_date') return t('generic.up_to_date');
  if (service.status === 'syncing') return t('generic.syncing');
  if (service.status === 'queued') return t('generic.offline_stored');
  if (service.status === 'permission') return t('generic.permission');
  if (service.status === 'configuration') return t('generic.configuration');
  if (service.status === 'error' || service.status === 'unavailable') return t('generic.error');
  if (service.status === 'connecting') return t('generic.connection');
  return kind === 'mqtt' ? t('generic.waiting_stream') : t('generic.waiting');
}

export function ServiceTile({ icon, title, service, kind, detail, onClick }) {
  const healthy = ['active', 'online', 'up_to_date'].includes(service?.status);
  const warning = ['permission', 'configuration', 'error', 'unavailable', 'queued'].includes(service?.status);
  return (
    <button type="button" className={`service-tile ${healthy ? 'is-active' : ''} ${warning ? 'is-warning' : ''}`} onClick={onClick}>
      <span className="service-icon"><Icon name={icon}/></span>
      <span className="service-copy"><small>{title}</small><strong>{serviceLabel(service, kind)}</strong><em>{detail}</em></span>
      <NavigationCue compact/>
    </button>
  );
}

export function SwitchRow({ checked, onChange, title, description, disabled = false }) {
  return (
    <label className={`switch-row ${disabled ? 'is-disabled' : ''}`}>
      <span><strong>{title}</strong><small>{description}</small></span>
      <input type="checkbox" checked={checked} onChange={(event) => onChange(event.target.checked)} disabled={disabled}/>
      <i/>
    </label>
  );
}

export function ServicesSheet({ open, onClose, services, signals, onSave, onRequestLocation, onPublishNow }) {
  const [gpsEnabled, setGpsEnabled] = useState(false);
  const [sensorsEnabled, setSensorsEnabled] = useState(true);
  const [mqtt, setMqtt] = useState({ ...EMPTY_BUILTINS.mqtt.config, enabled: false, password: '' });
  const [dirty, setDirty] = useState(false);
  const initializedForOpen = React.useRef(false);

  useEffect(() => {
    if (!open) {
      initializedForOpen.current = false;
      return;
    }
    if (initializedForOpen.current) return;
    initializedForOpen.current = true;
    setGpsEnabled(Boolean(services.gps?.enabled));
    setSensorsEnabled(Boolean(services.sensors?.enabled));
    setMqtt({
      ...EMPTY_BUILTINS.mqtt.config,
      ...(services.mqtt?.config || {}),
      enabled: Boolean(services.mqtt?.enabled),
      password: '',
    });
    setDirty(false);
  }, [open, services]);

  if (!open) return null;
  const selected = Array.isArray(mqtt.selected_signals) ? mqtt.selected_signals : [];
  const updateMqtt = (key, value) => {
    setDirty(true);
    setMqtt((current) => ({ ...current, [key]: value }));
  };
  const updateGpsEnabled = (value) => {
    setDirty(true);
    setGpsEnabled(value);
  };
  const updateSensorsEnabled = (value) => {
    setDirty(true);
    setSensorsEnabled(value);
  };
  const toggleSignal = (mnemonic) => updateMqtt('selected_signals', selected.includes(mnemonic)
    ? selected.filter((item) => item !== mnemonic)
    : [...selected, mnemonic]);
  const save = () => {
    const mqttPayload = {
      enabled: Boolean(mqtt.enabled),
      protocol: mqtt.protocol,
      host: mqtt.host.trim(),
      port: Number(mqtt.port) || 1883,
      username: mqtt.username,
      device_uid: mqtt.device_uid.trim(),
      client_id: mqtt.client_id,
      qos: Number(mqtt.qos) || 0,
      retain: Boolean(mqtt.retain),
      include_gps: Boolean(mqtt.include_gps),
      include_sensors: Boolean(mqtt.include_sensors),
      interval_seconds: Math.max(1, Number(mqtt.interval_seconds) || 5),
      selected_signals: selected,
    };
    if (mqtt.password) mqttPayload.password = mqtt.password;
    onSave({ gps_enabled: gpsEnabled, sensors_enabled: sensorsEnabled, mqtt: mqttPayload });
    setDirty(false);
  };

  const queued = Number(services.mqtt?.queue_depth || 0);
  const gatewayDetail = queued
    ? t('service.local_saved', { count: queued })
    : t('service.local_empty');

  return (
    <div className="sheet-backdrop services-backdrop" role="presentation" onClick={onClose}>
      <section className="connection-sheet services-sheet" role="dialog" aria-modal="true" aria-label={t('service.dialog')} onClick={(event) => event.stopPropagation()}>
        <div className="sheet-handle"/>
        <header className="sheet-header">
          <div><span>{t('service.native_title')}</span><h2>{t('service.sources_sync')}</h2></div>
          <button className="icon-button" type="button" onClick={onClose} aria-label={t('generic.close')}><Icon name="close"/></button>
        </header>

        <section className="service-config-block">
          <div className="service-config-title"><span><Icon name="location"/></span><div><strong>{t('service.gps_integrated')}</strong><small>{t('service.gps_detail')}</small></div></div>
          <SwitchRow checked={gpsEnabled} onChange={updateGpsEnabled} title={t('service.enable_position')} description={t('service.enable_position_detail')} disabled={!services.gps?.available}/>
          {gpsEnabled && !services.gps?.permission_granted && <button className="permission-button" type="button" onClick={onRequestLocation}><Icon name="location"/><span>{t('service.allow_location')}</span></button>}
          {services.gps?.error && <p className="inline-service-error">{services.gps.error}</p>}
        </section>

        <section className="service-config-block">
          <div className="service-config-title"><span><Icon name="phone"/></span><div><strong>{t('service.phone_title')}</strong><small>{t('service.phone_detail')}</small></div></div>
          <SwitchRow checked={sensorsEnabled} onChange={updateSensorsEnabled} title={t('service.enable_accelerometer')} description={t('service.accelerometer_detail')} disabled={!services.sensors?.available}/>
        </section>

        <section className="service-config-block mqtt-config-block">
          <div className="service-config-title"><span><Icon name="cloud"/></span><div><strong>{t('service.gateway_title')}</strong><small>{t('service.gateway_detail')}</small></div></div>
          <div className={`gateway-runtime ${services.mqtt?.status || 'disabled'}`}>
            <span><Icon name="nav_health"/></span>
            <div><small>{t('service.background_gateway')}</small><strong>{services.foreground ? t('service.running') : t('service.starting')}</strong><em>{gatewayDetail}</em></div>
            <b>{services.mqtt?.status === 'syncing' ? `${Math.max(0, (services.mqtt.syncing_total || 0) - (services.mqtt.syncing_remaining || 0))}/${services.mqtt.syncing_total || 0}` : queued}</b>
          </div>
          <p className="gateway-security"><Icon name="health_stable"/><span>{t('service.security', { count: services.mqtt?.queue_capacity || 10000 })}</span></p>
          {services.mqtt?.queue_held > 0 && <p className="inline-service-error" role="status">{t('service.queue_held', { count: services.mqtt.queue_held })}</p>}
          {services.mqtt?.queue_dropped > 0 && <p className="inline-service-error" role="status">{t('service.queue_dropped', { count: services.mqtt.queue_dropped })}</p>}
          {services.timed_out && <p className="inline-service-error" role="status">{t('service.sync_paused')}</p>}
          <SwitchRow checked={Boolean(mqtt.enabled)} onChange={(value) => updateMqtt('enabled', value)} title={t('service.enable_mqtt')} description={t('service.enable_mqtt_detail')}/>
          <div className="mqtt-form">
            <label><span>{t('service.protocol')}</span><select value={mqtt.protocol} onChange={(event) => updateMqtt('protocol', event.target.value)}><option value="tcp://">TCP</option><option value="ssl://">SSL/TLS</option><option value="ws://">WebSocket</option><option value="wss://">{t('service.secure_websocket')}</option></select></label>
            <label className="is-wide"><span>{t('service.server')}</span><input value={mqtt.host} onChange={(event) => updateMqtt('host', event.target.value)} placeholder="mqtt.example.com"/></label>
            <label><span>{t('service.port')}</span><input type="number" value={mqtt.port} onChange={(event) => updateMqtt('port', event.target.value)} inputMode="numeric"/></label>
            <label><span>{t('service.interval')}</span><div className="input-unit"><input type="number" min="1" value={mqtt.interval_seconds} onChange={(event) => updateMqtt('interval_seconds', event.target.value)}/><em>s</em></div></label>
            <label className="is-wide"><span>{t('service.device_uid')}</span><input value={mqtt.device_uid} onChange={(event) => updateMqtt('device_uid', event.target.value)} placeholder="demo-obd-001" autoCapitalize="none"/><small className="field-hint">{t('service.topic')}: LotoT/devices/{mqtt.device_uid?.trim() || 'android-xxxxxx'}/snapshot</small></label>
            <label className="is-wide"><span>{t('service.client_id')}</span><input value={mqtt.client_id} onChange={(event) => updateMqtt('client_id', event.target.value)} placeholder={t('service.generated')}/></label>
            <label><span>{t('service.username')}</span><input value={mqtt.username} onChange={(event) => updateMqtt('username', event.target.value)} autoCapitalize="none"/></label>
            <label><span>{t('service.password')}</span><input type="password" value={mqtt.password} onChange={(event) => updateMqtt('password', event.target.value)} placeholder={mqtt.password_set ? t('service.saved_leave_blank') : t('service.optional')}/></label>
            <label><span>QoS</span><select value={mqtt.qos} onChange={(event) => updateMqtt('qos', event.target.value)}><option value="0">0 · {t('service.qos_fast')}</option><option value="1">1 · {t('service.qos_confirmed')}</option><option value="2">2 · {t('service.qos_exactly_once')}</option></select></label>
            <SwitchRow checked={Boolean(mqtt.retain)} onChange={(value) => updateMqtt('retain', value)} title={t('service.retained')} description={t('service.retained_detail')}/>
            <SwitchRow checked={Boolean(mqtt.include_gps)} onChange={(value) => updateMqtt('include_gps', value)} title={t('service.mqtt_share_gps')} description={t('service.mqtt_share_gps_detail')} disabled={!services.gps?.enabled}/>
            <SwitchRow checked={Boolean(mqtt.include_sensors)} onChange={(value) => updateMqtt('include_sensors', value)} title={t('service.mqtt_share_sensors')} description={t('service.mqtt_share_sensors_detail')} disabled={!services.sensors?.enabled}/>
          </div>

          <div className="signal-publish-head"><div><strong>{t('service.published_signals')}</strong><small>{selected.length ? t('service.selected', { count: selected.length }) : t('service.all_live')}</small></div><button type="button" onClick={() => updateMqtt('selected_signals', [])}>{t('service.publish_all')}</button></div>
          <div className="publish-signal-list">
            {signals.map((signal) => {
              const mnemonic = signal.mnemonic || signalKey(signal);
              const active = !selected.length || selected.includes(mnemonic);
              return <button type="button" key={signalKey(signal)} className={active ? 'is-selected' : ''} onClick={() => toggleSignal(mnemonic)}><i/><span>{signalLabel(signal)}</span><code dir="ltr">{mnemonic}</code></button>;
            })}
            {!signals.length && <p>{t('service.signals_later')}</p>}
          </div>
          {services.mqtt?.error && <p className="inline-service-error">{services.mqtt.error}</p>}
          <button className="mqtt-test-button" type="button" onClick={onPublishNow} disabled={!services.mqtt?.enabled}><Icon name="cloud"/><span>{t('service.publish_test')}</span><em>{serviceLabel(services.mqtt, 'mqtt')}</em></button>
        </section>

        <div className={`services-actions ${dirty ? 'is-dirty' : ''}`}><button type="button" className="secondary" onClick={onClose}>{t('generic.cancel')}</button><button type="button" className="primary" onClick={save} disabled={!dirty}>{dirty ? t('generic.save_changes') : t('generic.saved')}</button></div>
      </section>
    </div>
  );
}
