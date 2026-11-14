import { t } from '../i18n.js';

export const isNumericReading = (value) => value !== null
  && value !== undefined
  && value !== ''
  && Number.isFinite(Number(value));

export const clamp = (value, min, max) => Math.max(min, Math.min(max, isNumericReading(value) ? Number(value) : min));

export const mediumLabel = (medium) => medium === 'ble' ? t('connection.bluetooth_le') : t('connection.bluetooth_classic');

export const signalKey = (signal) => signal?.key || signal?.mnemonic || signal?.label || 'unknown';

export const cleanText = (value) => String(value || '').trim();

export function formatValue(value, decimals = null) {
  if (!isNumericReading(value)) return value === null || value === undefined || value === '' ? '—' : String(value);
  const number = Number(value);
  if (decimals !== null) return number.toFixed(decimals);
  const absolute = Math.abs(number);
  if (absolute >= 1000) return number.toFixed(0);
  if (absolute >= 100) return number.toFixed(1).replace(/\.0$/, '');
  if (absolute >= 10) return number.toFixed(1).replace(/\.0$/, '');
  return number.toFixed(2).replace(/0+$/, '').replace(/\.$/, '');
}

export function signalLabel(signal) {
  const mnemonic = cleanText(signal?.mnemonic);
  return t(`signal.${mnemonic}`, {}, '') || cleanText(signal?.label) || mnemonic || t('generic.obd_sensor');
}

export function categoryFor(signal) {
  const mnemonic = signal?.mnemonic || '';
  const text = `${mnemonic} ${signal?.label || ''} ${signal?.unit || ''}`.toLowerCase();
  if (signal?.source === 'gps' || /^GPS_/.test(mnemonic)) return 'location';
  if (signal?.source === 'motion' || /^ACC_[XYZ]$/.test(mnemonic)) return 'motion';
  if (/^status_|fault|number_fault|readiness|monitor/.test(text)) return 'diagnostic';
  if (/temp|temperature|coolant|therm/.test(text)) return 'temperature';
  if (/voltage|battery|electr/.test(text)) return 'electrical';
  if (/fuel|ethanol|injection|trim|tank/.test(text)) return 'fuel';
  if (/pressure|barometric|manifold|frp|evap.*pressure/.test(text)) return 'pressure';
  if (/maf|air.?flow|intake_air|airmass/.test(text)) return 'air';
  if (/o2|oxygen|lambda|catalyst|egr|emission|dpf|particulate|mil/.test(text)) return 'emissions';
  if (/engine_speed|engine.*rpm|rpm|engine|torque|throttle|timing|power|load/.test(text)) return 'engine';
  if (/speed|distance|odometer|accelerator|pedal|travel/.test(text)) return 'driving';
  return 'other';
}

export function ageLabel(timestamp, now) {
  if (!Number.isFinite(Number(timestamp)) || Number(timestamp) <= 0) return '—';
  const age = Math.max(0, now - Number(timestamp));
  if (age < 1000) return t('generic.now');
  if (age < 60000) return `${Math.floor(age / 1000)} s`;
  return `${Math.floor(age / 60000)} min`;
}

export const TEMPERATURE_PROFILES = {
  engine_coolant_temperature: { min: 0, max: 130, normalMin: 70, normalMax: 105, warningMax: 115, shortKey: 'temperature.coolant' },
  coolant_temp: { min: 0, max: 130, normalMin: 70, normalMax: 105, warningMax: 115, shortKey: 'temperature.coolant' },
  engine_oil_temperature: { min: 0, max: 150, normalMin: 70, normalMax: 110, warningMax: 125, shortKey: 'temperature.oil' },
  intake_air_temperature: { min: -20, max: 100, normalMin: -10, normalMax: 60, warningMax: 80, shortKey: 'temperature.intake' },
  ambient_air_temperature: { min: -30, max: 60, normalMin: -10, normalMax: 40, warningMax: 50, shortKey: 'temperature.ambient' },
};

export function temperatureProfile(signal) {
  const mnemonic = signal?.mnemonic || '';
  if (TEMPERATURE_PROFILES[mnemonic]) return TEMPERATURE_PROFILES[mnemonic];
  return { min: -20, max: 140, normalMin: 0, normalMax: 100, warningMax: 120, short: signalLabel(signal) };
}

export function assessSignal(signal) {
  if (!signal || !isNumericReading(signal.value)) return null;
  const mnemonic = signal.mnemonic || '';
  const value = Number(signal.value);
  const absolute = Math.abs(value);
  const issue = (level, message) => ({ level, message, signal });
  if (mnemonic === 'number_fault_codes' && value > 0) return issue('warning', t('alert.fault_count', { count: formatValue(value, 0) }));
  if (mnemonic === 'status_mil' && value > 0) return issue('warning', t('alert.mil'));
  if (['engine_coolant_temperature', 'coolant_temp'].includes(mnemonic)) {
    if (value > 115) return issue('danger', t('alert.coolant_critical', { value: formatValue(value, 0) }));
    if (value > 105) return issue('warning', t('alert.coolant_high', { value: formatValue(value, 0) }));
  }
  if (mnemonic === 'engine_oil_temperature') {
    if (value > 125) return issue('danger', t('alert.oil_critical', { value: formatValue(value, 0) }));
    if (value > 110) return issue('warning', t('alert.oil_high', { value: formatValue(value, 0) }));
  }
  if (mnemonic === 'intake_air_temperature') {
    if (value > 80) return issue('danger', t('alert.intake_critical', { value: formatValue(value, 0) }));
    if (value > 60) return issue('warning', t('alert.intake_high', { value: formatValue(value, 0) }));
  }
  if (['ecu_voltage', 'module_voltage'].includes(mnemonic)) {
    if (value < 11.8 || value > 15.2) return issue('danger', t('alert.voltage_abnormal', { value: formatValue(value, 2) }));
    if (value < 12.3 || value > 14.8) return issue('warning', t('alert.voltage_watch', { value: formatValue(value, 2) }));
  }
  if (['fuel_level', 'fuel_tank_level_input'].includes(mnemonic)) {
    if (value < 10) return issue('danger', t('alert.fuel_empty', { value: formatValue(value, 0) }));
    if (value < 20) return issue('warning', t('alert.fuel_low', { value: formatValue(value, 0) }));
  }
  if (/fuel_trim_(short|long)_b[12]/.test(mnemonic)) {
    if (absolute > 25) return issue('danger', t('alert.trim_range', { label: signalLabel(signal), value: formatValue(value, 1) }));
    if (absolute > 15) return issue('warning', t('alert.trim_high', { label: signalLabel(signal), value: formatValue(value, 1) }));
  }
  return null;
}

export function toneForTemperature(value, profile) {
  if (!isNumericReading(value)) return 'unknown';
  const numeric = Number(value);
  if (numeric > profile.warningMax) return 'danger';
  if (numeric > profile.normalMax) return 'warning';
  if (numeric < profile.normalMin) return 'cold';
  return 'normal';
}

export function toneLabel(tone) {
  return tone === 'danger' ? t('generic.critical') : tone === 'warning' ? t('generic.high') : tone === 'cold' ? t('generic.cold') : tone === 'normal' ? t('generic.normal') : t('generic.unavailable');
}

export function toneForVoltage(value) {
  if (!isNumericReading(value)) return 'unknown';
  const numeric = Number(value);
  if (numeric < 11.8 || numeric > 15.2) return 'danger';
  if (numeric < 12.3 || numeric > 14.8) return 'warning';
  return 'normal';
}

export function toneForFuel(value) {
  if (!isNumericReading(value)) return 'unknown';
  const numeric = Number(value);
  if (numeric < 10) return 'danger';
  if (numeric < 20) return 'warning';
  return 'normal';
}
