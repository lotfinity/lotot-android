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

const manufacturerSignalLabels = Object.freeze({
  "candidate_dpf_soot_measured": "signal.dpf_soot_measured",
  "candidate_dpf_soot_calculated": "signal.dpf_soot_calculated",
  "candidate_dpf_ash_volume": "signal.dpf_ash_volume",
  "candidate_dpf_regen_distance": "signal.dpf_regen_distance",
  "candidate_dpf_inlet_temp": "signal.dpf_inlet_temp",
  "candidate_dpf_outlet_temp": "signal.dpf_outlet_temp",
  "candidate_dpf_ash_residue": "signal.dpf_ash_residue",
  "candidate_dpf_fuel_since_regen": "signal.dpf_fuel_since_regen",
  "candidate_regen_status": "signal.regen_status",
  "candidate_egt_1": "signal.egt_1",
  "candidate_egt_2": "signal.egt_2",
  "candidate_egr_duty": "signal.egr_duty",
  "candidate_boost_absolute": "signal.boost_absolute",
  "candidate_boost_requested": "signal.boost_requested",
  "candidate_rail_pressure_requested": "signal.rail_pressure_requested",
  "candidate_injector_1_deviation": "signal.injector_1_deviation",
  "candidate_injector_2_deviation": "signal.injector_2_deviation",
  "candidate_injector_3_deviation": "signal.injector_3_deviation",
  "candidate_injector_4_deviation": "signal.injector_4_deviation",
  "candidate_main_injection_duration": "signal.main_injection_duration",
  "candidate_engine_current_gear": "signal.engine_current_gear",
  "candidate_selected_gear": "signal.selected_gear",
  "candidate_clutch_1_temp": "signal.clutch_1_temp",
  "candidate_clutch_2_temp": "signal.clutch_2_temp",
  "candidate_clutch_1_pressure": "signal.clutch_1_pressure",
  "candidate_clutch_2_pressure": "signal.clutch_2_pressure",
  "psa_c7_temperature_alternator": "signal.TEMPERATURE_ALTERNATOR",
  "psa_cc_temperature_alternator": "signal.TEMPERATURE_ALTERNATOR",
  "psa_c7_battery_temperature": "signal.BATTERY_TEMPERATURE",
  "psa_c7_controlled_alternator_regulation_voltage": "signal.CONTROLLED_ALTERNATOR_REGULATION_VOLTAGE",
  "psa_c7_battery_charge_voltage_setting": "signal.BATTERY_CHARGE_VOLTAGE_SETTING",
  "psa_c7_ancillaries_battery_charge_status": "signal.ANCILLARIES_BATTERY_CHARGE_STATUS",
  "psa_c7_alternator_speed": "signal.ALTERNATOR_SPEED"
});

export function signalLabel(signal) {
  if (signal?.readiness_label) return signal.readiness_label;
  if (signal?.status_text && signal?.label) return signal.label;
  const mnemonic = cleanText(signal?.mnemonic);
  const translatedKey = manufacturerSignalLabels[mnemonic] || `signal.${mnemonic}`;
  return t(translatedKey, {}, '') || cleanText(signal?.label) || mnemonic || t('generic.obd_sensor');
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
  if (!signal || signal.validation === "response_valid_formula_unverified" || !isNumericReading(signal.value)) return null;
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
