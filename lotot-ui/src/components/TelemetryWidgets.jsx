import { CATEGORIES } from '../config/appConfig.js';
import Icon from '../icons/Icon.jsx';
import { TEMPERATURE_PROFILES } from '../utils/signalUtils.js';
import { ageLabel } from '../utils/signalUtils.js';
import { assessSignal } from '../utils/signalUtils.js';
import { categoryFor } from '../utils/signalUtils.js';
import { clamp } from '../utils/signalUtils.js';
import { formatValue } from '../utils/signalUtils.js';
import { isNumericReading } from '../utils/signalUtils.js';
import { signalKey } from '../utils/signalUtils.js';
import { signalLabel } from '../utils/signalUtils.js';
import { t } from '../i18n.js';
import { temperatureProfile } from '../utils/signalUtils.js';
import { toneForFuel } from '../utils/signalUtils.js';
import { toneForTemperature } from '../utils/signalUtils.js';
import { toneForVoltage } from '../utils/signalUtils.js';
import { toneLabel } from '../utils/signalUtils.js';

export function RingGauge({ label, value, unit, max, decimals = 0, icon }) {
  const available = isNumericReading(value);
  const progress = available ? clamp(value, 0, max) / max * 100 : 0;
  return (
    <article className={`metric-card ${available ? '' : 'is-unavailable'}`}>
      <div className="metric-head"><span>{label}</span><Icon name={icon}/></div>
      <div className="metric-ring" style={{ '--value': `${progress}%` }}>
        <div dir="ltr"><strong>{formatValue(value, decimals)}</strong><small>{unit}</small></div>
      </div>
    </article>
  );
}

export function QuickMetric({ label, value, unit, icon }) {
  return (
    <article className={`quick-metric ${isNumericReading(value) ? '' : 'is-unavailable'}`}>
      <span><Icon name={icon}/></span>
      <div><small>{label}</small><strong dir="ltr">{formatValue(value)} <em>{unit}</em></strong></div>
    </article>
  );
}

export function Sparkline({ values = [], tone = 'accent' }) {
  const numeric = values.filter(isNumericReading).map(Number);
  if (numeric.length < 2) return <div className="sparkline-placeholder"/>;
  const min = Math.min(...numeric);
  const max = Math.max(...numeric);
  const spread = max - min || 1;
  const points = numeric.map((value, index) => {
    const x = numeric.length === 1 ? 50 : index / (numeric.length - 1) * 100;
    const y = 28 - ((value - min) / spread * 24);
    return `${x},${y}`;
  }).join(' ');
  return <svg className={`sparkline sparkline-${tone}`} viewBox="0 0 100 32" preserveAspectRatio="none"><polyline points={points}/></svg>;
}

export function TemperatureBand({ signal, historyValues }) {
  const profile = temperatureProfile(signal);
  const value = isNumericReading(signal.value) ? Number(signal.value) : null;
  const position = value === null ? 0 : (clamp(value, profile.min, profile.max) - profile.min) / (profile.max - profile.min) * 100;
  const normalStart = (profile.normalMin - profile.min) / (profile.max - profile.min) * 100;
  const normalEnd = (profile.normalMax - profile.min) / (profile.max - profile.min) * 100;
  const warningEnd = (profile.warningMax - profile.min) / (profile.max - profile.min) * 100;
  const tone = toneForTemperature(value, profile);
  return (
    <div className={`temperature-chart tone-${tone}`}>
      <div className="temperature-status"><span>{toneLabel(tone)}</span><small>{t('temperature.normal_range', { min: profile.normalMin, max: profile.normalMax })}</small></div>
      <div className="temperature-track" style={{ '--marker': `${position}%`, '--normal-start': `${normalStart}%`, '--normal-end': `${normalEnd}%`, '--warning-end': `${warningEnd}%` }}>
        <i className="normal-zone"/><b className="temperature-marker"/>
      </div>
      <div className="temperature-labels" dir="ltr"><span>{profile.min}°</span><span>{t('temperature.normal_mark', { value: profile.normalMax })}</span><span>{t('temperature.high_mark', { value: profile.warningMax })}</span><span>{profile.max}°</span></div>
      <Sparkline values={historyValues} tone={tone === 'danger' ? 'danger' : tone === 'warning' ? 'warning' : 'temperature'}/>
    </div>
  );
}

export function VoltageBand({ signal, historyValues }) {
  const value = isNumericReading(signal.value) ? Number(signal.value) : null;
  const min = 10; const max = 16;
  const position = value === null ? 0 : (clamp(value, min, max) - min) / (max - min) * 100;
  const tone = value === null ? 'unknown' : value < 11.8 || value > 15.2 ? 'danger' : value < 12.3 || value > 14.8 ? 'warning' : 'normal';
  return <div className={`voltage-chart tone-${tone}`}><div className="voltage-track" style={{ '--marker': `${position}%` }}><b/></div><div className="voltage-labels" dir="ltr"><span>10 V</span><span>12.3–14.8 V · {t('generic.normal')}</span><span>16 V</span></div><Sparkline values={historyValues} tone={tone === 'danger' ? 'danger' : tone === 'warning' ? 'warning' : 'electrical'}/></div>;
}

export function RangeChart({ signal, historyValues, category }) {
  const value = isNumericReading(signal.value) ? Number(signal.value) : null;
  const unit = signal.unit || '';
  const percentLike = unit === '%' || /level|load|throttle|pedal|trim|torque/.test(signal.mnemonic || '');
  const min = percentLike ? (/trim/.test(signal.mnemonic || '') ? -100 : 0) : isNumericReading(signal.min) ? Number(signal.min) : Math.min(0, value || 0);
  const max = percentLike ? 100 : isNumericReading(signal.max) && Number(signal.max) > min ? Number(signal.max) : Math.max(1, value || 1);
  const progress = value === null ? 0 : (clamp(value, min, max) - min) / (max - min) * 100;
  return <div className={`range-chart range-${category}`}><div className="range-track"><i style={{ width: `${progress}%` }}/><b style={{ left: `${progress}%` }}/></div><div className="range-labels" dir="ltr"><span>{formatValue(min)}</span><span>{formatValue(max)} {unit}</span></div><Sparkline values={historyValues} tone={category}/></div>;
}

export function SignalVisualization({ signal, historyValues }) {
  const category = categoryFor(signal);
  if (category === 'temperature') return <TemperatureBand signal={signal} historyValues={historyValues}/>;
  if (category === 'electrical' && /voltage/.test(signal.mnemonic || '')) return <VoltageBand signal={signal} historyValues={historyValues}/>;
  if (['fuel', 'pressure', 'air'].includes(category) || signal.unit === '%') return <RangeChart signal={signal} historyValues={historyValues} category={category}/>;
  return <Sparkline values={historyValues} tone={category}/>;
}

export function SignalCard({ signal, favorite, onToggleFavorite, history, now, onOpen }) {
  const key = signalKey(signal);
  const numeric = isNumericReading(signal.value);
  const historyValues = history[key] || [];
  const previous = historyValues.length > 1 ? Number(historyValues[historyValues.length - 2]) : null;
  const current = numeric ? Number(signal.value) : null;
  const trend = previous === null || current === null || Math.abs(current - previous) < 0.0001
    ? 'steady'
    : current > previous ? 'up' : 'down';
  const assessment = signal.validation === "response_valid_formula_unverified" ? null : assessSignal(signal);
  const category = categoryFor(signal);
  const categoryLabel = t(CATEGORIES.find((item) => item.id === category)?.labelKey || 'category.other');
  const sourceLabel = signal.profile ? (signal.lid!=null?'PSA · '+Number(signal.lid).toString(16).toUpperCase():signal.profile==='EA288_CUWA_candidate'?'VAG · '+String(signal.ecu_address||''):'Enhanced')+' · '+t('profile.candidate_value') : signal.source
    ? `${signal.source === 'gps' ? t('source.gps') : signal.source === 'motion' ? t('source.motion') : signal.source} · ${signal.mnemonic || t('source.sensor')}`
    : `PID ${Number(signal.pid || 0).toString(16).toUpperCase().padStart(2, '0')} · ${signal.mnemonic || t('source.sensor')}`;

  return (
    <article className={`signal-card category-${category} ${assessment ? `has-${assessment.level}` : ''}`}>
      <header>
        <div><span>{categoryLabel}</span>{onOpen?<h3><button type="button" className="sensor-card-open" onClick={onOpen}>{signalLabel(signal)}</button></h3>:<h3>{signalLabel(signal)}</h3>}</div>
        <button type="button" className={favorite ? 'favorite-button is-active' : 'favorite-button'} onClick={() => onToggleFavorite(key)} aria-label={favorite ? t('explorer.remove_favorite') : t('explorer.add_favorite')}>
          <Icon name="star"/>
        </button>
      </header>
      <div className="signal-value-row">
        <div className="signal-value" dir="ltr"><strong>{formatValue(signal.value)}</strong><span>{signal.unit_status==='unconfirmed'?t('profile.unit_unconfirmed'):signal.unit||''}</span></div>
        <span className={`trend trend-${trend}`}>{trend === 'up' ? '↑' : trend === 'down' ? '↓' : '—'}</span>
      </div>
      {assessment && <div className={`signal-assessment ${assessment.level}`}>{assessment.message}</div>}
      <SignalVisualization signal={signal} historyValues={historyValues}/>
      <footer><code dir="ltr">{sourceLabel}</code><span><Icon name="clock"/><bdi dir="ltr">{ageLabel(signal.updated_at, now)}</bdi></span></footer>
    </article>
  );
}

export function OverviewMetric({ label, value, unit, icon, tone = 'neutral', detail, normalRange }) {
  return (
    <article className={`overview-metric tone-${tone}${isNumericReading(value) ? '' : ' is-unavailable'}`}>
      <div className="overview-metric-top"><small>{label}</small><span className="overview-metric-icon"><Icon name={icon}/></span></div>
      <strong className="overview-metric-reading" dir="ltr"><span>{formatValue(value)}</span><em>{unit}</em></strong>
      {normalRange ? <p className="overview-metric-detail">{t('generic.normal')} <bdi dir="ltr">{normalRange}</bdi></p> :
        detail ? <p className="overview-metric-detail">{detail}</p> : null}
    </article>
  );
}

export function CriticalMetrics({ readings, valueOf }) {
  const pressure = valueOf('fuel_pressure');
  const maf = readings.maf ?? valueOf('mass_airflow');
  return (
    <section className="critical-overview">
      <OverviewMetric label={t('overview.coolant')} value={valueOf('engine_coolant_temperature', 'coolant_temp')} unit="°C" icon="sensor_coolant" tone={toneForTemperature(valueOf('engine_coolant_temperature', 'coolant_temp'), TEMPERATURE_PROFILES.engine_coolant_temperature)} normalRange="70–105 °C"/>
      <OverviewMetric label={t('overview.oil')} value={valueOf('engine_oil_temperature')} unit="°C" icon="sensor_oil" tone={toneForTemperature(valueOf('engine_oil_temperature'), TEMPERATURE_PROFILES.engine_oil_temperature)} normalRange="70–110 °C"/>
      <OverviewMetric label={t('overview.voltage')} value={readings.module_voltage ?? valueOf('ecu_voltage')} unit="V" icon="sensor_voltage" tone={toneForVoltage(readings.module_voltage ?? valueOf('ecu_voltage'))} normalRange="12.3–14.8 V"/>
      <OverviewMetric label={t('overview.fuel')} value={valueOf('fuel_level', 'fuel_tank_level_input')} unit="%" icon="sensor_fuel" tone={toneForFuel(valueOf('fuel_level', 'fuel_tank_level_input'))} detail={isNumericReading(valueOf('engine_fuel_rate')) ? `${formatValue(valueOf('engine_fuel_rate'), 1)} L/h` : null}/>
      <OverviewMetric label={t('overview.intake')} value={valueOf('intake_manifold_pressure')} unit="kPa" icon="sensor_intake" detail={isNumericReading(valueOf('intake_air_temperature')) ? `${formatValue(valueOf('intake_air_temperature'), 0)} °C` : null}/>
      {isNumericReading(pressure) ?
        <OverviewMetric label={t('overview.pressure')} value={pressure} unit="kPa" icon="sensor_pressure"/> :
        <OverviewMetric label={t('overview.airflow')} value={maf} unit="g/s" icon="sensor_pressure"/>}
    </section>
  );
}
