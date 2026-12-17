import { LANGUAGE_REGISTRY } from '../i18n.js';
import { t } from '../i18n.js';

export const EMPTY_READINGS = {
  vehicle_speed: null,
  engine_rpm: null,
  engine_load: null,
  module_voltage: null,
  maf: null,
};

export const EMPTY_BLUETOOTH = {
  available: true,
  enabled: false,
  scanning: false,
  medium: 'classic',
  status: 'offline',
  devices: [],
  connectedDevice: null,
  selectedDevice: null,
  lastDevice: null,
  error: null,
};

export const EMPTY_BUILTINS = {
  embedded: true,
  gps: { enabled: false, available: true, permission_granted: false, status: 'disabled', last_update: 0, error: null },
  sensors: { enabled: true, available: true, status: 'waiting', last_update: 0, error: null },
  mqtt: {
    enabled: false, status: 'disabled', broker: null, last_publish: 0, last_attempt: 0, published_messages: 0, queue_depth: 0, queue_capacity: 10000, syncing_total: 0, syncing_remaining: 0, next_retry: 0, retry_count: 0, error: null,
    config: { protocol: 'tcp://', host: '', port: 1883, username: '', password_set: false, device_uid: '', client_id: '', prefix: '', qos: 1, retain: false, include_gps: false, include_sensors: false, interval_seconds: 5, selected_signals: [] },
  },
};

export const PRIMARY_NAV = [
  { id: 'overview', labelKey: 'nav.overview', icon: 'nav_overview' },
  { id: 'live', labelKey: 'nav.live', icon: 'nav_live' },
  { id: 'ai', labelKey: 'nav.ai', icon: 'nav_ai', center: true },
  { id: 'health', labelKey: 'nav.health', icon: 'nav_health' },
  { id: 'more', labelKey: 'nav.more', icon: 'nav_more' },
];

export const DEMO_SCENARIOS = [
  { id: 'healthy', labelKey: 'demo.healthy', detailKey: 'demo.healthy_detail', code: null, icon: 'scenario_healthy' },
  { id: 'cold_start', labelKey: 'demo.cold_start', detailKey: 'demo.cold_start_detail', code: null, icon: 'scenario_cold_start' },
  { id: 'misfire', labelKey: 'demo.misfire', detailKey: 'demo.misfire_detail', code: 'P0301', icon: 'scenario_misfire' },
  { id: 'lean', labelKey: 'demo.lean', detailKey: 'demo.lean_detail', code: 'P0171', icon: 'scenario_lean' },
  { id: 'catalyst', labelKey: 'demo.catalyst', detailKey: 'demo.catalyst_detail', code: 'P0420', icon: 'scenario_catalyst' },
  { id: 'overheat', labelKey: 'demo.overheat', detailKey: 'demo.overheat_detail', code: 'P0217', icon: 'scenario_overheat' },
  { id: 'weak_charging', labelKey: 'demo.weak_charging', detailKey: 'demo.weak_charging_detail', code: 'P0562', icon: 'scenario_weak_charging' },
];

export const demoScenarioOption = (id) => DEMO_SCENARIOS.find((item) => item.id === id) || DEMO_SCENARIOS[0];

export const RECORDED_VEHICLES = [
  { id: 'replay_peugeot_expert_2014', brand: 'Peugeot', name: 'Peugeot Expert · 2014 · 2.0 HDi', codes: 'P0406 · P0234 · P0102 · P0113 · P1351' },
  { id: 'replay_chevrolet_captiva_2011', brand: 'Chevrolet', name: 'Chevrolet Captiva · 2011 · 2.0 Diesel', codes: 'P0107 · P0069 · P0089' },
  { id: 'replay_kia_sportage_2017', brand: 'Kia', name: 'Kia Sportage · 2017 · 2.0 Diesel', codes: 'P0403 · P2009 · P2015 · P0404' },
  { id: 'replay_citroen_berlingo_2014', brand: 'Citroën', name: 'Citroën Berlingo · 2014 · 1.6 Diesel', codes: 'P0113 · P0102 · P2562' },
  { id: 'replay_peugeot_2008_2022', brand: 'Peugeot', name: 'Peugeot 2008 · 2022 · 1.5 Diesel', codes: 'P0562' },
  { id: 'replay_healthy_unattributed', nameKey: 'demo.replay_healthy', codes: '0 DTC · DieselOBD' },
];

export const demoScenarioName = (id) => {
  const recorded = RECORDED_VEHICLES.find((item) => item.id === id);
  return recorded ? (recorded.nameKey ? t(recorded.nameKey) : recorded.name) : t(demoScenarioOption(id).labelKey);
};

export const FONT_FAMILIES = [
  { id: 'system', labelKey: 'appearance.font_system', stack: '"Cantarell", system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif' },
  { id: 'clean', labelKey: 'appearance.font_clean', stack: 'sans-serif' },
  { id: 'compact', labelKey: 'appearance.font_compact', stack: '"sans-serif-condensed", sans-serif' },
  { id: 'technical', labelKey: 'appearance.font_technical', stack: 'ui-monospace, "Roboto Mono", monospace' },
];

export const ICON_FAMILIES = [
  { id: 'tech-line', labelKey: 'appearance.icon_tech_line', detailKey: 'appearance.icon_tech_line_detail' },
  { id: 'industrial-soft', labelKey: 'appearance.icon_industrial_soft', detailKey: 'appearance.icon_industrial_soft_detail', recommended: true },
  { id: 'neo-ecu', labelKey: 'appearance.icon_neo_ecu', detailKey: 'appearance.icon_neo_ecu_detail' },
];

export const iconFamilyOption = (id) => ICON_FAMILIES.find((item) => item.id === id) || ICON_FAMILIES[1];

export const LANGUAGE_OPTIONS = [
  { id: 'system', labelKey: 'appearance.language_system', detailKey: 'appearance.language_system_detail', dir: 'auto' },
  ...Object.values(LANGUAGE_REGISTRY).map((item) => ({ id: item.id, label: item.label, dir: item.dir })),
];

export const normalizeLanguagePreference = (value) => {
  const raw = String(value || '').trim();
  return raw === 'system' || LANGUAGE_OPTIONS.some((item) => item.id === raw) ? raw : 'system';
};

export const languageOption = (id) => LANGUAGE_OPTIONS.find((item) => item.id === id) || LANGUAGE_OPTIONS[0];

export const DEFAULT_FONT_FAMILY = 'system';

export const DEFAULT_FONT_SCALE = 100;

export const clampFontScale = (value) => Math.min(140, Math.max(90, Math.round(Number(value) / 5) * 5 || DEFAULT_FONT_SCALE));

export const fontFamilyOption = (id) => FONT_FAMILIES.find((item) => item.id === id) || FONT_FAMILIES[0];

export function readNativeLanguagePreference() {
  try {
    return normalizeLanguagePreference(window.LotoTNative?.getAppLanguagePreference?.() || localStorage.getItem('lotot-language-preference') || 'system');
  } catch (_) {
    return normalizeLanguagePreference(localStorage.getItem('lotot-language-preference') || 'system');
  }
}

export function readNativeAppearanceSettings() {
  try {
    const raw = window.LotoTNative?.getAppearanceSettings?.();
    const parsed = raw ? JSON.parse(raw) : {};
    return parsed && typeof parsed === 'object' ? parsed : {};
  } catch (_) {
    return {};
  }
}

export function readNativeOnboardingState() {
  try {
    const raw = window.LotoTNative?.getOnboardingState?.();
    const parsed = raw ? JSON.parse(raw) : null;
    if (parsed && typeof parsed === 'object' && typeof parsed.complete === 'boolean') return parsed;
  } catch (_) {
    // Browser previews fall back to local state.
  }
  return { complete: localStorage.getItem('lototi-onboarding-complete') === '1', current_version: 1 };
}

export function readNativeDemoScenario() {
  try {
    const value = String(window.LotoTNative?.getDemoScenario?.() || '').trim();
    return DEMO_SCENARIOS.some((item) => item.id === value) ? value : '';
  } catch (_) {
    return '';
  }
}

export function readNativeAiStatus() {
  try {
    const raw = window.LotoTNative?.getAiStatus?.();
    const parsed = raw ? JSON.parse(raw) : {};
    return parsed && typeof parsed === 'object' ? parsed : {};
  } catch (_) {
    return {};
  }
}

export const CATEGORIES = [
  { id: 'all', labelKey: 'category.all', icon: 'activity' },
  { id: 'favorites', labelKey: 'category.favorites', icon: 'star' },
  { id: 'diagnostic', labelKey: 'category.diagnostic', icon: 'diagnostic_scan' },
  { id: 'engine', labelKey: 'category.engine', icon: 'engine' },
  { id: 'driving', labelKey: 'category.driving', icon: 'vehicle' },
  { id: 'temperature', labelKey: 'category.temperature', icon: 'sensor_temperature' },
  { id: 'fuel', labelKey: 'category.fuel', icon: 'sensor_fuel' },
  { id: 'air', labelKey: 'category.air', icon: 'sensor_airflow' },
  { id: 'pressure', labelKey: 'category.pressure', icon: 'sensor_pressure' },
  { id: 'electrical', labelKey: 'category.electrical', icon: 'sensor_voltage' },
  { id: 'emissions', labelKey: 'category.emissions', icon: 'scenario_catalyst' },
  { id: 'location', labelKey: 'category.location', icon: 'location' },
  { id: 'motion', labelKey: 'category.motion', icon: 'sensor_motion' },
  { id: 'other', labelKey: 'category.other', icon: 'nav_more' },
];
