import { DEFAULT_FONT_FAMILY } from '../config/appConfig.js';
import { DEFAULT_FONT_SCALE } from '../config/appConfig.js';
import { DEFAULT_ICON_FAMILY } from '../icons/IconFamilyContext.jsx';
import { DEMO_SCENARIOS } from '../config/appConfig.js';
import { EMPTY_BLUETOOTH } from '../config/appConfig.js';
import { EMPTY_BUILTINS } from '../config/appConfig.js';
import { EMPTY_READINGS } from '../config/appConfig.js';
import { FONT_FAMILIES } from '../config/appConfig.js';
import { PRIMARY_NAV } from '../config/appConfig.js';
import { RECORDED_VEHICLES } from '../config/appConfig.js';
import React from 'react';
import { SAMPLE_MS } from '../diagnosticCopilot.js';
import { ageLabel } from '../utils/signalUtils.js';
import { aiBridge } from '../native/nativeBridge.js';
import { aiConnectionState } from '../aiConnection.js';
import { shouldSaveChat, loadSavedChat, persistChat, clearSavedChat } from '../aiConversation.js';
import { diagnosticJourney } from '../diagnosticJourney.js';

import { aiQuickActions } from '../aiChatPresentation.js';
import { appendSample } from '../diagnosticCopilot.js';
import { assessSignal } from '../utils/signalUtils.js';
import { bluetoothBridge } from '../native/nativeBridge.js';
import { builtinBridge } from '../native/nativeBridge.js';
import { categoryFor } from '../utils/signalUtils.js';
import { clampFontScale } from '../config/appConfig.js';
import { collapseDuplicateMilAlert } from '../healthAlerts.js';
import { completeSample } from '../diagnosticCopilot.js';
import { copilotEvidence } from '../diagnosticCopilot.js';
import { copilotPrompt } from '../diagnosticCopilot.js';
import { demoScenarioName } from '../config/appConfig.js';
import { diagnosticSnapshot } from '../diagnosticCopilot.js';
import { fontFamilyOption } from '../config/appConfig.js';
import { getLanguage } from '../i18n.js';
import { healthAlertCounts } from '../healthScreen.js';
import { isKnownSoftwareEmulator } from '../simulatorProvenance.js';
import { isNumericReading } from '../utils/signalUtils.js';
import { normalizeIconFamily } from '../icons/IconFamilyContext.jsx';
import { normalizeLanguagePreference } from '../config/appConfig.js';
import { readNativeAiStatus } from '../config/appConfig.js';
import { readNativeAppearanceSettings } from '../config/appConfig.js';
import { readNativeDemoScenario } from '../config/appConfig.js';
import { readNativeLanguagePreference } from '../config/appConfig.js';
import { readNativeOnboardingState } from '../config/appConfig.js';
import { setLanguage } from '../i18n.js';
import { shouldFinishSample } from '../diagnosticCopilot.js';
import { signalKey } from '../utils/signalUtils.js';
import { signalLabel } from '../utils/signalUtils.js';
import { startInvestigation } from '../diagnosticCopilot.js';
import { t } from '../i18n.js';
import { telemetryBridge } from '../native/nativeBridge.js';
import { useEffect } from 'react';
import { useMemo } from 'react';
import { useState } from 'react';
import { vehicleSignals } from '../aiChatPresentation.js';

function safeStorage() { try { return window.localStorage; } catch { return null; } }

export function useAppController() {
  const retainedPayload = telemetryBridge.lastPayload || {};
  const [initialAppearance] = useState(readNativeAppearanceSettings);
  const [initialOnboarding] = useState(readNativeOnboardingState);
  const [onboardingComplete, setOnboardingComplete] = useState(Boolean(initialOnboarding.complete));
  const [onboardingOpen, setOnboardingOpen] = useState(!initialOnboarding.complete);
  const [onboardingRequired, setOnboardingRequired] = useState(!initialOnboarding.complete);
  const [language, setLanguageState] = useState(getLanguage());
  const [languagePreference, setLanguagePreferenceState] = useState(readNativeLanguagePreference);
  setLanguage(language);
  const [readings, setReadings] = useState({ ...EMPTY_READINGS, ...(retainedPayload.readings || {}) });
  const [signals, setSignals] = useState(Array.isArray(retainedPayload.signals) ? retainedPayload.signals : []);
  const [diagnostics, setDiagnostics] = useState(retainedPayload.diagnostics || { scan_status: 'idle', scanned_at: 0, dtcs: [], mil: null, reported_dtc_count: null });
  const [vehicle, setVehicle] = useState(retainedPayload.vehicle && typeof retainedPayload.vehicle === 'object' ? retainedPayload.vehicle : {});
  const [history, setHistory] = useState({});
  const [status, setStatus] = useState(telemetryBridge.status || 'offline');
  const [bluetooth, setBluetooth] = useState({ ...EMPTY_BLUETOOTH, ...(bluetoothBridge.lastState || {}) });
  const [services, setServices] = useState({ ...EMPTY_BUILTINS, ...(builtinBridge.lastState || {}) });
  const [nativeAvailable, setNativeAvailable] = useState(Boolean(window.LotoTNative));
  const [connectionOpen, setConnectionOpen] = useState(false);
  const [servicesOpen, setServicesOpen] = useState(false);
  const [appearanceOpen, setAppearanceOpen] = useState(false);
  const [fontFamily, setFontFamily] = useState(() => {
    const saved = initialAppearance.font_family || localStorage.getItem('lotot-font-family');
    return FONT_FAMILIES.some((item) => item.id === saved) ? saved : DEFAULT_FONT_FAMILY;
  });
  const [fontScale, setFontScale] = useState(() => clampFontScale(initialAppearance.font_scale || localStorage.getItem('lotot-font-scale') || DEFAULT_FONT_SCALE));
  const [iconFamily, setIconFamily] = useState(() => normalizeIconFamily(initialAppearance.icon_family || localStorage.getItem('lotot-icon-family') || DEFAULT_ICON_FAMILY));
  const [medium, setMediumState] = useState(bluetooth.medium || 'classic');
  const [demoScenario, setDemoScenarioState] = useState(() => {
    const nativeScenario = readNativeDemoScenario();
    const saved = localStorage.getItem('lototi-demo-scenario');
    if (nativeScenario) return nativeScenario;
    return [...DEMO_SCENARIOS, ...RECORDED_VEHICLES].some((item) => item.id === saved) ? saved : 'healthy';
  });
  const [demoCatalogTab, setDemoCatalogTab] = useState(() => readNativeDemoScenario().startsWith('replay_') || localStorage.getItem('lototi-demo-scenario')?.startsWith('replay_') ? 'recorded' : 'interactive');
  const [query, setQuery] = useState('');
  const [aiQuestion, setAiQuestion] = useState('');
  const [aiState, setAiState] = useState(() => ({ ...aiBridge.lastState, ...readNativeAiStatus() }));
  const [aiStreamingText, setAiStreamingText] = useState('');
  const [saveAiHistory, setSaveAiHistory] = useState(() => shouldSaveChat(safeStorage()));
  const [aiMessages, setAiMessages] = useState(() => loadSavedChat(safeStorage()).map((message) => ({ ...message, restored: true })));

  const [copilotSession, setCopilotSession] = useState(null);
  useEffect(() => { persistChat(safeStorage(), aiMessages, saveAiHistory); }, [aiMessages, saveAiHistory]);
  const toggleAiHistory = (enabled) => {
    setSaveAiHistory(Boolean(enabled));
    if (!enabled) persistChat(safeStorage(), [], false);
  };
  const clearAiHistory = () => {
    setAiMessages([]);
    clearSavedChat(safeStorage());
  };

  const aiThreadRef = React.useRef(null);
  const [category, setCategory] = useState('all');
  const [lastCapturedAt, setLastCapturedAt] = useState(Number(retainedPayload.captured_at) || 0);
  const [packetCount, setPacketCount] = useState(0);
  const [now, setNow] = useState(Date.now());
  const [theme, setTheme] = useState(() => (initialAppearance.theme || localStorage.getItem('lotot-theme')) === 'light' ? 'light' : 'dark');
  const [activeTab, setActiveTab] = useState(() => {
    const saved = localStorage.getItem('lotot-active-tab');
    return PRIMARY_NAV.some((item) => item.id === saved) ? saved : 'overview';
  });
  // An introductory sweep runs only on the first overview visit per WebView session.
  // All interactive cards retain clear visual affordances after it finishes.
  const [overviewOpening, setOverviewOpening] = useState(() => activeTab === 'overview');
  const [navigationGuide, setNavigationGuide] = useState(() => {
    try { return sessionStorage.getItem('lototi-nav-guide-seen-v2') !== '1'; }
    catch (_) { return true; }
  });
  const [favorites, setFavorites] = useState(() => {
    try {
      const saved = JSON.parse(localStorage.getItem('lotot-signal-favorites') || '[]');
      return Array.isArray(saved) ? saved : [];
    } catch (_) {
      return [];
    }
  });

  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    localStorage.setItem('lotot-theme', theme);
    window.LotoTNative?.setTheme?.(theme);
  }, [theme]);

  useEffect(() => {
    const selected = fontFamilyOption(fontFamily);
    document.documentElement.dataset.fontFamily = selected.id;
    document.documentElement.style.setProperty('--app-font-family', selected.stack);
    document.documentElement.style.webkitTextSizeAdjust = `${fontScale}%`;
    document.documentElement.style.textSizeAdjust = `${fontScale}%`;
    document.documentElement.dataset.iconFamily = iconFamily;
    localStorage.setItem('lotot-font-family', selected.id);
    localStorage.setItem('lotot-font-scale', String(fontScale));
    localStorage.setItem('lotot-icon-family', iconFamily);
    try {
      window.LotoTNative?.setAppearanceSettings?.(JSON.stringify({
        theme,
        font_family: selected.id,
        font_scale: fontScale,
        icon_family: iconFamily,
      }));
    } catch (_) {
      // Older debug APKs simply keep using localStorage until the native bridge is updated.
    }
  }, [theme, fontFamily, fontScale, iconFamily]);

  const changeLanguagePreference = (value) => {
    const preference = normalizeLanguagePreference(value);
    localStorage.setItem('lotot-language-preference', preference);
    let resolved = preference === 'system' ? (navigator.language || 'en') : preference;
    try {
      resolved = window.LotoTNative?.setAppLanguage?.(preference) || resolved;
    } catch (_) {
      // Browser preview or an older APK: use the requested locale locally.
    }
    setLanguagePreferenceState(preference);
    setLanguageState(setLanguage(resolved));
  };

  useEffect(() => {
    document.documentElement.lang = language;
  }, [language]);

  useEffect(() => {
    localStorage.setItem('lototi-demo-scenario', demoScenario);
    window.LotoTNative?.setDemoScenario?.(demoScenario);
  }, [demoScenario]);

  useEffect(() => {
    try {
      const raw = window.LotoTNative?.getDiagnosticState?.();
      if (raw) setDiagnostics(JSON.parse(raw));
    } catch (_) { /* Keep existing scan evidence if the bridge is unavailable. */ }
  }, [language]);

  useEffect(() => {
    if (activeTab !== 'ai') return;
    const node = aiThreadRef.current;
    if (node) window.requestAnimationFrame(() => node.scrollTo({ top: node.scrollHeight, behavior: 'smooth' }));
  }, [aiMessages, aiState.status, activeTab]);

  useEffect(() => {
    localStorage.setItem('lotot-active-tab', activeTab);
    window.scrollTo({ top: 0, behavior: 'auto' });
  }, [activeTab]);

  // Restart a restrained, staggered entrance each time Overview is opened.
  useEffect(() => {
    if (activeTab !== 'overview') {
      setOverviewOpening(false);
      return undefined;
    }
    setOverviewOpening(true);
    const timer = window.setTimeout(() => setOverviewOpening(false), 1450);
    return () => window.clearTimeout(timer);
  }, [activeTab]);

  useEffect(() => {
    if (activeTab !== 'overview' || !navigationGuide || onboardingOpen || !onboardingComplete) return undefined;
    const timer = window.setTimeout(() => {
      try { sessionStorage.setItem('lototi-nav-guide-seen-v2', '1'); }
      catch (_) { /* Keep the rest of the UI working if session storage is disabled. */ }
      setNavigationGuide(false);
    }, 2850);
    return () => window.clearTimeout(timer);
  }, [activeTab, navigationGuide, onboardingOpen, onboardingComplete]);

  useEffect(() => {
    localStorage.setItem('lotot-signal-favorites', JSON.stringify(favorites));
  }, [favorites]);

  useEffect(() => {
    const onTelemetry = (event) => {
      const payload = event.detail || {};
      if (payload.readings) setReadings((current) => ({ ...current, ...payload.readings }));
      if (payload.diagnostics) setDiagnostics(payload.diagnostics);
      if (payload.vehicle && typeof payload.vehicle === 'object') setVehicle(payload.vehicle);
      if (Array.isArray(payload.signals)) {
        const validSignals = payload.signals.filter((signal) => signal && signal.value !== null && signal.value !== undefined);
        setSignals(validSignals);
        setHistory((currentHistory) => {
          const next = { ...currentHistory };
          validSignals.forEach((signal) => {
            if (!isNumericReading(signal.value)) return;
            const key = signalKey(signal);
            const values = [...(next[key] || []), Number(signal.value)];
            next[key] = values.slice(-30);
          });
          return next;
        });
      }
      if (payload.mode) setStatus(payload.mode);
      if (payload.demo_scenario && [...DEMO_SCENARIOS, ...RECORDED_VEHICLES].some((item) => item.id === payload.demo_scenario)) setDemoScenarioState(payload.demo_scenario);
      if (payload.captured_at) setLastCapturedAt(Number(payload.captured_at));
      setPacketCount((count) => count + 1);
    };
    const onFastTelemetry = (event) => {
      const payload = event.detail || {};
      if (payload.readings) setReadings((current) => ({ ...current, ...payload.readings }));
      if (payload.mode) setStatus(payload.mode);
      if (payload.captured_at) setLastCapturedAt(Number(payload.captured_at));
    };
    const onStatus = (event) => setStatus(event.detail?.status || 'offline');
    const onBluetooth = (event) => {
      setBluetooth(event.detail || EMPTY_BLUETOOTH);
      if (event.detail?.medium) setMediumState(event.detail.medium);
    };
    const onBuiltins = (event) => setServices(event.detail || EMPTY_BUILTINS);
    const onLanguage = (event) => { setLanguageState(setLanguage(event.detail?.language || 'en')); const pref = window.LotoTNative?.getAppLanguagePreference?.(); if (pref) setLanguagePreferenceState(normalizeLanguagePreference(pref)); };
    const onAi = (eventOrState) => {
      const next = eventOrState?.detail || eventOrState || {};
      setAiState((current) => ({ ...current, ...next }));
      if (next.status === 'trying') {
        setAiStreamingText('');
      } else if (next.status === 'streaming' && next.delta) {
        setAiStreamingText((current) => current + String(next.delta));
      } else if (next.status === 'ready' && next.text) {
        setCopilotSession((current) => current?.status === 'interpreting' ? { ...current, status:'completed', interpretation:String(next.text).slice(0,5000) } : current);
        setAiStreamingText('');
        setAiMessages((current) => {
          const last = current[current.length - 1];
          if (last?.role === 'assistant' && last.text === next.text) return current;
          return [...current, { role: 'assistant', text: next.text, meta: 'LoToTi AI', createdAt: Date.now() }];
        });
      } else if (next.status === 'error' && next.error) {
        setCopilotSession((current) => current?.status === 'interpreting' ? { ...current, status:'ready_to_interpret' } : current);
        setAiStreamingText('');
        setAiMessages((current) => {
          const last = current[current.length - 1];
          if (last?.role === 'error' && last.text === t('ai.unavailable_detail')) return current;
          return [...current, { role: 'error', text: t('ai.unavailable_detail'), meta: t('generic.error'), createdAt: Date.now() }];
        });
      }
    };
    window.addEventListener('lotot:telemetry', onTelemetry);
    window.addEventListener('lotot:fast-telemetry', onFastTelemetry);
    window.addEventListener('lotot:telemetry-status', onStatus);
    window.addEventListener('lotot:bluetooth-state', onBluetooth);
    window.addEventListener('lotot:builtin-state', onBuiltins);
    window.addEventListener('lotot:language', onLanguage);
    window.addEventListener('lotot:ai-state', onAi);
    window.lototAiStateListener = onAi;
    if (aiBridge.lastState && aiBridge.lastState.status && aiBridge.lastState.status !== 'idle') onAi({ ...aiBridge.lastState });
    setNativeAvailable(Boolean(window.LotoTNative));
    const nativeLanguage = window.LotoTNative?.getAppLanguage?.();
    if (nativeLanguage) setLanguageState(setLanguage(nativeLanguage));
    const nativeLanguagePreference = window.LotoTNative?.getAppLanguagePreference?.();
    if (nativeLanguagePreference) setLanguagePreferenceState(normalizeLanguagePreference(nativeLanguagePreference));
    window.LotoTNative?.ready?.();
    return () => {
      window.removeEventListener('lotot:telemetry', onTelemetry);
      window.removeEventListener('lotot:fast-telemetry', onFastTelemetry);
      window.removeEventListener('lotot:telemetry-status', onStatus);
      window.removeEventListener('lotot:bluetooth-state', onBluetooth);
      window.removeEventListener('lotot:builtin-state', onBuiltins);
      window.removeEventListener('lotot:language', onLanguage);
      window.removeEventListener('lotot:ai-state', onAi);
      if (window.lototAiStateListener === onAi) window.lototAiStateListener = null;
    };
  }, []);

  const state = useMemo(() => ({
    live: ['live', 'demo'].includes(status),
    lost: status === 'lost',
    label: status === 'demo'
      ? (demoScenario.startsWith('replay_') ? t('demo.replay_tag') : t('status.demo'))
      : status === 'live'
        ? t('status.live')
        : status === 'connecting'
          ? t('status.connecting')
          : status === 'lost'
            ? t('status.lost')
            : t('status.offline'),
  }), [status, language, demoScenario]);

  const signalMap = useMemo(() => {
    const map = new Map();
    signals.forEach((signal) => map.set(signal.mnemonic, signal));
    return map;
  }, [signals]);

  const valueOf = (...mnemonics) => {
    for (const mnemonic of mnemonics) {
      const signal = signalMap.get(mnemonic);
      if (signal && signal.value !== null && signal.value !== undefined) return signal.value;
    }
    return null;
  };

  const historyOf = (...mnemonics) => {
    for (const mnemonic of mnemonics) {
      const signal = signalMap.get(mnemonic);
      if (signal) return history[signalKey(signal)] || [];
    }
    return [];
  };

  const liveAlerts = useMemo(() => {
    const replay = status === 'demo' && demoScenario.startsWith('replay_');
    const issues = collapseDuplicateMilAlert(signals.map((signal) => {
      const issue = assessSignal(signal);
      // DTC labels in a historical dataset require investigation; they do not
      // prove immediate danger or an illuminated MIL on a physical vehicle.
      return issue && replay && signal.mnemonic === 'number_fault_codes'
        ? { ...issue, level: 'warning' } : issue;
    }).filter(Boolean));
    const rank = { danger: 2, warning: 1 };
    return issues.sort((a, b) => (rank[b.level] || 0) - (rank[a.level] || 0));
  }, [signals, language, status, demoScenario]);

  const healthIcon = liveAlerts.some((item) => item.level === 'danger') ? 'health_critical' : liveAlerts.length ? 'health_warning' : 'health_stable';

  const alertSignals = useMemo(() => liveAlerts.map((item) => item.signal).filter(Boolean), [liveAlerts]);

  const categoryCounts = useMemo(() => signals.reduce((counts, signal) => {
    const signalCategory = categoryFor(signal);
    counts[signalCategory] = (counts[signalCategory] || 0) + 1;
    return counts;
  }, {}), [signals]);

  const filteredSignals = useMemo(() => {
    const normalizedQuery = query.trim().toLowerCase();
    return signals
      .filter((signal) => {
        const key = signalKey(signal);
        if (category === 'favorites' && !favorites.includes(key)) return false;
        if (!['all', 'favorites'].includes(category) && categoryFor(signal) !== category) return false;
        if (!normalizedQuery) return true;
        return `${signalLabel(signal)} ${signal.mnemonic || ''} ${signal.unit || ''}`.toLowerCase().includes(normalizedQuery);
      })
      .sort((a, b) => {
        const favoriteDifference = Number(favorites.includes(signalKey(b))) - Number(favorites.includes(signalKey(a)));
        if (favoriteDifference) return favoriteDifference;
        const categoryDifference = categoryFor(a).localeCompare(categoryFor(b));
        if (categoryDifference) return categoryDifference;
        return signalLabel(a).localeCompare(signalLabel(b));
      });
  }, [signals, category, query, favorites, language]);

  const connected = bluetooth.connectedDevice;
  const lastDevice = bluetooth.lastDevice;
  const softwareEmulator = isKnownSoftwareEmulator(status, connected);
  const toggleFavorite = (key) => setFavorites((current) => current.includes(key) ? current.filter((entry) => entry !== key) : [...current, key]);
  const lastAge = lastCapturedAt ? Math.max(0, now - lastCapturedAt) : null;
  const fluxLabel = !['live', 'demo'].includes(status)
    ? t('status.flow_stopped')
    : lastAge === null
      ? t('status.no_flow')
      : lastAge < 1500
        ? t('status.instant')
        : t('status.delay', { seconds: Math.floor(lastAge / 1000) });

  const diagnosticDtcs = Array.isArray(diagnostics?.dtcs) ? diagnostics.dtcs : [];
  const diagnosticMil = diagnostics?.mil === null || diagnostics?.mil === undefined ? null : Number(diagnostics.mil) > 0;
  const rawReportedDtcCount = diagnostics?.reported_dtc_count === null || diagnostics?.reported_dtc_count === undefined
    ? null : Number(diagnostics.reported_dtc_count);
  const diagnosticReportedCount = rawReportedDtcCount !== null && Number.isFinite(rawReportedDtcCount)
    ? Math.max(0, Math.round(rawReportedDtcCount)) : null;
  const diagnosticUniqueCodes = [...new Set(diagnosticDtcs
    .map((dtc) => String(dtc?.code || '').trim().toUpperCase())
    .filter(Boolean))];
  const diagnosticScannedCount = diagnostics?.scan_status === 'ready' ? diagnosticUniqueCodes.length : null;
  const aiFaultContextLabel = diagnosticScannedCount !== null
    ? t('ai.dtc_current', { count: diagnosticScannedCount })
    : diagnosticReportedCount !== null
      ? t('ai.dtc_reported', { count: diagnosticReportedCount })
      : t('ai.dtc_unscanned');
  const faultScanBusy = diagnostics?.scan_status === 'scanning';
  const healthCounts = healthAlertCounts(liveAlerts);
  const healthTone = healthCounts.critical ? 'danger' : healthCounts.warnings ? 'warning' : 'clear';
  const scanStatus = diagnostics?.scan_status || 'idle';
  const scannerEnabled = nativeAvailable && ['live', 'demo'].includes(status);
  const scanPresentation = scannerEnabled ? scanStatus : 'disconnected';


  const diagnosticCopy = signals.length
    ? { title: t('diagnostic.live_sensors', { count: signals.length }), body: t('diagnostic.last_packet', { age: ageLabel(lastCapturedAt, now), count: packetCount }) }
    : connected
      ? { title: t('diagnostic.pid_wait'), body: t('diagnostic.pid_wait_detail') }
      : status === 'demo'
        ? { title: t('diagnostic.demo'), body: t('diagnostic.demo_detail') }
        : status === 'lost'
          ? { title: t('diagnostic.lost'), body: t('diagnostic.lost_detail', { name: lastDevice?.name || t('connection.adapter') }) }
          : { title: t('diagnostic.ready'), body: t('diagnostic.ready_detail') };

  const askLoToTiAi = (presetQuestion = null, diagnosticEvidence = null) => {
    const question = String(presetQuestion || aiQuestion || '').trim();
    if (!question || !nativeAvailable || !aiState.configured || ['thinking', 'trying', 'streaming'].includes(aiState.status)) return;

    const sourceFor = (signal) => signal?.source || (['live', 'demo'].includes(status) ? 'obd' : 'unknown');
    const obdSignals = signals.filter((signal) => sourceFor(signal) === 'obd');
    const motionSignals = signals.filter((signal) => sourceFor(signal) === 'motion');
    const gpsSignals = signals.filter((signal) => sourceFor(signal) === 'gps');
    const ecuDataAvailable = ['live', 'demo'].includes(status) && obdSignals.length > 0;
    const interestingSignals = signals
      .filter((signal) => isNumericReading(signal.value) || categoryFor(signal) === 'diagnostic')
      .slice(0, 40)
      .map((signal) => {
        const source = sourceFor(signal);
        const label = signalLabel(signal);
        const age = signal.updated_at ? Math.max(0, Math.round((Date.now() - Number(signal.updated_at)) / 1000)) : null;
        return `[${source}] ${signal.mnemonic || signal.label} | ${label} = ${signal.value}${signal.unit ? ` ${signal.unit}` : ''}${age !== null ? ` | age=${age}s` : ''}`;
      });
    const scannedDtcLines = diagnosticDtcs.map((dtc) => `[${dtc.status || 'scanned'}] ${dtc.code}${dtc.description ? ` — ${dtc.description}` : ''}`);
    const vehicleIdentityLines = [
      vehicle?.vin ? `VIN: ${vehicle.vin}` : null,
      vehicle?.wmi ? `WMI: ${vehicle.wmi}` : null,
      vehicle?.calibration_id ? `Calibration ID: ${vehicle.calibration_id}` : null,
      vehicle?.calibration_id_2 ? `Calibration ID 2: ${vehicle.calibration_id_2}` : null,
      vehicle?.source_type ? `Source type: ${vehicle.source_type}` : 'Source type: unknown',
      vehicle?.source_profile ? `Source profile: ${vehicle.source_profile}` : null,
      vehicle?.profile_id ? `Profile ID: ${vehicle.profile_id}` : null,
      vehicle?.manufacturer ? `Manufacturer: ${vehicle.manufacturer}` : null,
      vehicle?.model ? `Model: ${vehicle.model}` : null,
      vehicle?.model_year ? `Model year: ${vehicle.model_year}` : null,
      vehicle?.engine ? `Engine: ${vehicle.engine}` : null,
      vehicle?.ecu_name ? `ECU name: ${vehicle.ecu_name}` : null,
      vehicle?.vin_synthetic ? 'VIN provenance: synthetic emulator marker' : null,
      vehicle?.source ? `Evidence source: ${vehicle.source}` : null,
    ].filter(Boolean);
    const recentConversation = aiMessages
      .filter((message) => ['user', 'assistant'].includes(message.role))
      .slice(-6)
      .map((message) => `${message.restored ? '[PAST SAVED CHAT - NOT CURRENT ECU EVIDENCE] ' : ''}${message.role.toUpperCase()}: ${message.text}`)
      .join('\n');
    const context = [
      `App language: ${language}`,
      'Past saved messages are historical conversation only. Never treat them as readings or facts about the currently connected vehicle.',
      `Session state: ${status}`,
      softwareEmulator ? 'VERIFIED TEST SOURCE: This is a locally configured SOFTWARE ELM327 EMULATOR. Every ECU reading, reported VIN and scanned DTC is synthetic test fixture evidence, NOT a physical vehicle. Explicitly label simulated evidence and do not claim any part on a real car has failed.' : null,
      `OBD/ECU data available: ${ecuDataAvailable ? 'yes' : 'no'}`,
      `Data source counts: OBD=${obdSignals.length}, phone_motion=${motionSignals.length}, GPS=${gpsSignals.length}`,
      !ecuDataAvailable ? 'Evidence boundary: There is no live ECU/OBD evidence in this request. Do not infer engine, transmission, emissions, suspension, or DTC health from auxiliary phone sensors.' : null,
      connected ? `Adapter: ${connected.name || connected.address || 'connected'}` : 'Adapter: none',
      vehicleIdentityLines.length ? `OBD MODE 09 VEHICLE IDENTITY:
- ${vehicleIdentityLines.join('\n- ')}` : 'OBD Mode 09 vehicle identity: unavailable in this session.',
      `ECU MIL status: ${diagnosticMil === null ? 'unknown' : diagnosticMil ? 'ON' : 'OFF'}`,
      `ECU-reported DTC count: ${diagnosticReportedCount === null ? 'unknown' : diagnosticReportedCount}`,
      `Scan-confirmed unique DTC count: ${diagnosticScannedCount === null ? 'not scanned' : diagnosticScannedCount}`,
      `DTC scan state: ${diagnostics?.scan_status || 'idle'}${diagnostics?.scanned_at ? ` at ${new Date(Number(diagnostics.scanned_at)).toISOString()}` : ''}`,
      scannedDtcLines.length ? `SCAN-CONFIRMED DTC EVIDENCE:\n- ${scannedDtcLines.join('\n- ')}` : 'DTC evidence: no explicit code list has been scanned in this session. Missing scan results do NOT mean zero DTCs.',
      liveAlerts.length ? `UI-derived alerts (not scan-confirmed): ${liveAlerts.map((alert) => alert.message).slice(0, 10).join(' | ')}` : 'UI-derived alerts: none',
      interestingSignals.length ? `Current signals:\n- ${interestingSignals.join('\n- ')}` : 'Current signals: unavailable',
      recentConversation ? `Recent conversation:\n${recentConversation}` : null,
      diagnosticEvidence ? `READ-ONLY DIAGNOSTIC TEST RESULT (JSON; independently sampled, not an AI claim):\n${JSON.stringify(diagnosticEvidence)}` : null,
    ].filter(Boolean).join('\n');

    setAiMessages((current) => [...current, { role: 'user', text: question, meta: status === 'demo' ? t('status.demo') : t('ai.you'), createdAt: Date.now() }]);
    setAiQuestion('');
    setAiStreamingText('');
    setAiState((current) => ({ ...current, status: 'thinking', error: null, text: null }));
    window.LotoTNative?.askAi?.(JSON.stringify({
      question, context, language, manufacturer: vehicle?.dtc_manufacturer || vehicle?.manufacturer || ''
    }));
  };

  // Read-only copilot loop: choose an observed PID, wait for user approval,
  // collect only *new* native telemetry events, then request AI interpretation.
  const startCopilot = () => {
    const snapshot = diagnosticSnapshot({status,signals,diagnostics,vehicle,now:Date.now(),emulator:softwareEmulator});
    setCopilotSession(startInvestigation(snapshot));
  };
  const beginCopilotSample = () => {
    if (copilotSession?.status !== 'awaiting_approval' || !['live','demo'].includes(status)) return;
    setCopilotSession((current) => ({...current,status:'sampling',started_at:Date.now(),samples:[],result:null}));
  };
  const interpretCopilot = () => {
    const prompt = copilotPrompt(copilotSession);
    if (!prompt || !aiState.configured || aiBusy || !nativeAvailable) return;
    askLoToTiAi(prompt,copilotEvidence(copilotSession));
    setCopilotSession((current) => current?.status === 'ready_to_interpret' ? {...current,status:'interpreting'} : current);
  };

  useEffect(() => {
    if (copilotSession?.status !== 'sampling') return;
    if (!['live','demo'].includes(status) || (status === 'demo' ? 'recorded_or_synthetic_demo' : softwareEmulator ? 'software_emulator' : 'live_obd') !== copilotSession.source) {
      setCopilotSession((current) => current?.status === 'sampling' ? {...current,status:'disconnected'} : current);
      return;
    }
    setCopilotSession((current) => {
      const updated = appendSample(current,signals,Date.now());
      return shouldFinishSample(updated,Date.now()) ? completeSample(updated,Date.now()) : updated;
    });
  },[signals,status,softwareEmulator,copilotSession?.status,copilotSession?.id]);

  useEffect(() => {
    if (copilotSession?.status !== 'sampling') return undefined;
    const timer=window.setTimeout(() => setCopilotSession((current) => completeSample(current,Date.now())),Math.max(0,copilotSession.started_at+SAMPLE_MS-Date.now()));
    return () => window.clearTimeout(timer);
  },[copilotSession?.status,copilotSession?.started_at,copilotSession?.id]);

  const selectDemoScenario = (scenarioId) => {
    if (![...DEMO_SCENARIOS, ...RECORDED_VEHICLES].some((item) => item.id === scenarioId)) return;
    setDemoScenarioState(scenarioId);
    window.LotoTNative?.setDemoScenario?.(scenarioId);
  };

  const startSelectedDemo = () => {
    window.LotoTNative?.setDemoScenario?.(demoScenario);
    window.LotoTNative?.startDemo?.();
  };

  const openConnection = () => {
    setConnectionOpen(true);
    window.LotoTNative?.scanBluetooth?.(medium);
  };
  const setMedium = (nextMedium) => {
    setMediumState(nextMedium);
    window.LotoTNative?.scanBluetooth?.(nextMedium);
  };
  const connectDevice = (device) => window.LotoTNative?.connectBluetooth?.(device.address, device.medium || medium);
  const reconnectLastDevice = () => {
    if (!lastDevice) return openConnection();
    if (lastDevice.medium === 'usb') return window.LotoTNative?.startUsbConnection?.();
    if (lastDevice.medium === 'network') {
      const endpoint = String(lastDevice.address || '');
      const split = endpoint.lastIndexOf(':');
      const host = split > 0 ? endpoint.slice(0, split) : endpoint;
      const port = split > 0 ? Number(endpoint.slice(split + 1)) || 23 : 23;
      return window.LotoTNative?.connectNetwork?.(host, port);
    }
    return connectDevice(lastDevice);
  };
  const connectionAction = status === 'lost' && lastDevice ? reconnectLastDevice : openConnection;
  const gatewayDetail = services.mqtt?.status === 'syncing'
    ? t('service.remaining', { count: services.mqtt.syncing_remaining || 0 })
    : services.mqtt?.queue_depth
      ? t('service.queued', { count: services.mqtt.queue_depth })
      : services.mqtt?.last_publish
        ? t('service.updated', { age: ageLabel(services.mqtt.last_publish, now) })
        : services.mqtt?.broker || t('service.no_broker');

  const finishOnboarding = React.useCallback(() => {
    window.LotoTNative?.setOnboardingComplete?.(true);
    localStorage.setItem('lototi-onboarding-complete', '1');
    setOnboardingComplete(true);
    setOnboardingRequired(false);
    setOnboardingOpen(false);
  }, []);
  const reopenOnboarding = () => {
    setOnboardingRequired(false);
    setOnboardingOpen(true);
  };

  useEffect(() => {
    if (activeTab !== 'ai' || !nativeAvailable) return undefined;
    const refresh = () => {
      if (document.visibilityState === 'hidden') return;
      setAiState((current) => ({ ...current, ...readNativeAiStatus() }));
      window.LotoTNative?.checkAiConnection?.();
    };
    refresh();
    const timer = window.setInterval(refresh, 60000);
    document.addEventListener('visibilitychange', refresh);
    return () => {
      window.clearInterval(timer);
      document.removeEventListener('visibilitychange', refresh);
    };
  }, [activeTab, nativeAvailable]);

  const aiBusy = ['thinking', 'trying', 'streaming'].includes(aiState.status);
  const aiConnection = aiConnectionState(aiState, now);
  const aiConnectionLabel = t('ai.connection.' + aiConnection);
  const aiSession = status === 'demo' ? 'demo' : status === 'live' ? 'live' : 'offline';
  const aiVehicleSignals = vehicleSignals(signals, aiSession !== 'offline');
  const aiQuickPrompts = aiQuickActions({session: aiSession, vehicleSignalCount: aiVehicleSignals.length, dtcs: diagnosticDtcs});
  const aiVehicleTitle = aiSession === 'demo' ? demoScenarioName(demoScenario) :
    [vehicle?.manufacturer, vehicle?.model].filter(Boolean).join(' ') || connected?.name || t('ai.session.live');
  const aiSessionLabel = aiSession === 'demo'
    ? (demoScenario.startsWith('replay_') ? t('demo.replay_tag') : t('status.demo'))
    : aiSession === 'live' ? t('ai.session.live') : t('ai.session.none');
  const aiContextAvailable = aiSession !== 'offline' && aiVehicleSignals.length > 0;
  const aiHasConversation = aiMessages.length > 0 || aiBusy;
  const journey = diagnosticJourney({ status, signalCount: aiVehicleSignals.length, scanState: diagnostics?.scan_status, aiConfigured: Boolean(aiState.configured), aiAvailable: aiConnection === 'available' });
  const runJourneyAction = () => {
    switch (journey.action) {
      case 'connect': return openConnection();
      case 'readings': return setActiveTab('live');
      case 'scan': if (scannerEnabled && !faultScanBusy) return window.LotoTNative?.scanFaults?.(); return;
      case 'ai': return setActiveTab('ai');
      case 'review': return setActiveTab('health');
      default: return;
    }
  };




    return { activeTab, aiBusy, aiHistorySaved: saveAiHistory, toggleAiHistory, clearAiHistory, journey, runJourneyAction, aiConnection, aiConnectionLabel, aiContextAvailable, aiHasConversation, aiMessages, aiQuestion, aiQuickPrompts, aiSession, aiSessionLabel, aiState, aiStreamingText, aiThreadRef, aiVehicleSignals, aiVehicleTitle, alertSignals, appearanceOpen, askLoToTiAi, beginCopilotSample, bluetooth, category, categoryCounts, changeLanguagePreference, connectDevice, connected, connectionAction, connectionOpen, copilotSession, demoCatalogTab, demoScenario, diagnosticDtcs, diagnosticMil, diagnosticReportedCount, diagnosticScannedCount, diagnostics, faultScanBusy, favorites, filteredSignals, finishOnboarding, fontFamily, fontScale, gatewayDetail, healthCounts, healthIcon, healthTone, history, historyOf, iconFamily, initialOnboarding, interpretCopilot, language, languagePreference, lastCapturedAt, lastDevice, liveAlerts, medium, nativeAvailable, navigationGuide, now, onboardingComplete, onboardingOpen, onboardingRequired, openConnection, overviewOpening, query, readings, reopenOnboarding, scanPresentation, scannerEnabled, selectDemoScenario, services, servicesOpen, setActiveTab, setAiQuestion, setAppearanceOpen, setCategory, setConnectionOpen, setCopilotSession, setDemoCatalogTab, setFontFamily, setFontScale, setIconFamily, setMedium, setOnboardingOpen, setQuery, setServicesOpen, setTheme, signals, startCopilot, startSelectedDemo, state, status, theme, toggleFavorite, valueOf, vehicle };
}
