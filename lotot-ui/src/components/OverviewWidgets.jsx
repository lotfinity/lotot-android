import Icon from '../icons/Icon.jsx';
import { Sparkline } from './TelemetryWidgets.jsx';
import { ageLabel } from '../utils/signalUtils.js';
import { clamp } from '../utils/signalUtils.js';
import { formatValue } from '../utils/signalUtils.js';
import { isNumericReading } from '../utils/signalUtils.js';
import { t } from '../i18n.js';

export function DriveOverview({ readings, valueOf, historyOf, dataAvailable = true }) {
  const speed = readings.vehicle_speed;
  const rpm = readings.engine_rpm;
  const load = readings.engine_load;
  const throttle = valueOf('accelerator_pedal_position', 'throttle_position_rel', 'throttle_position_abs');
  const torque = valueOf('engine_torque');
  const speedProgress = isNumericReading(speed) ? clamp(speed, 0, 240) / 240 * 100 : 0;
  const rpmProgress = isNumericReading(rpm) ? clamp(rpm, 0, 7000) / 7000 * 100 : 0;
  return (
    <section className="drive-overview">
      <header><div><span>{t('drive.title')}</span><strong>{t(dataAvailable ? 'drive.live' : 'ux.unavailable')}</strong></div><Icon name="speed"/></header>
      <div className="drive-main-values">
        <div className="speed-value"><strong>{formatValue(speed, 0)}</strong><span>km/h</span></div>
        <div className="rpm-value"><small>{t('drive.rpm')}</small><strong>{formatValue(rpm, 0)}</strong><span>rpm</span></div>
      </div>
      <div className="drive-bars">
        <div><span>{t('drive.speed')}</span><i><b style={{ width: `${speedProgress}%` }}/></i></div>
        <div><span>RPM</span><i className="rpm-scale"><b style={{ width: `${rpmProgress}%` }}/></i></div>
      </div>
      <Sparkline values={historyOf('vehicle_speed')} tone="driving"/>
      <footer><span><small>{t('drive.load')}</small><strong>{formatValue(load, 0)}%</strong></span><span><small>{t('drive.accelerator')}</small><strong>{formatValue(throttle, 0)}%</strong></span><span><small>{t('drive.torque')}</small><strong>{formatValue(torque, 0)}%</strong></span></footer>
    </section>
  );
}

export function HealthOverview({ alerts, signals, lastCapturedAt, now, showPrimary = true, onOpen, discovery = false, opening = false }) {
  const dangerCount = alerts.filter((item) => item.level === 'danger').length;
  const warningCount = alerts.filter((item) => item.level === 'warning').length;
  const tone = dangerCount ? 'danger' : warningCount ? 'warning' : signals.length ? 'normal' : 'unknown';
  const primary = alerts.find((item) => item.level === 'danger') || alerts[0];
  const title = dangerCount ? t('health.action') : warningCount ? t('health.watch') : signals.length ? t('health.stable') : t('health.waiting');
  const healthIcon = tone === 'danger' ? 'health_critical' : tone === 'warning' ? 'health_warning' : 'health_stable';
  return (
    <button type="button" onClick={onOpen} className={`health-overview tone-${tone} nav-route${discovery ? ' is-discoverable' : ''}${opening ? ' nav-intro nav-intro-3' : ''}`}
      aria-label={`${t('nav.action.view_faults')}: ${dangerCount} ${t('health.critical')}, ${warningCount} ${t('health.follow')}`}>
      <header><span><Icon name={healthIcon}/></span><i/></header>
      <strong>{title}</strong>
      <p>{(showPrimary && primary?.message) || (signals.length ? t('health.signals', { count: signals.length }) : t('health.connect'))}</p>
      <div className="health-counts"><span><b>{dangerCount}</b><small>{t('health.critical')}</small></span><span><b>{warningCount}</b><small>{t('health.follow')}</small></span></div>
      <footer className="health-overview-footer">
        <small>{signals.length ? t('service.updated', { age: ageLabel(lastCapturedAt, now) }) : '—'}</small>
        <span className="health-overview-open">{t('nav.action.open')}<Icon name="chevron"/></span>
      </footer>
    </button>
  );
}
