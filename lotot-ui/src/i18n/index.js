import { validateRemote } from './remote.js';
import { EN } from './en.js';
import { FR } from './fr.js';
import { AR_DZ } from './ar-DZ.js';
import { applyDocumentLanguage, normalizeLanguage } from './languages.js';

const DICTIONARIES = Object.freeze({ en: EN, fr: FR, 'ar-DZ': AR_DZ });
let remote = null;
let revision = '';
export function acceptLocalization(payload) {
  const validated = validateRemote(payload, DICTIONARIES);
  if (!validated || payload.revision === revision) return false;
  remote = validated;
  revision = payload.revision;
  return true;
}
// Cache ownership belongs to the native signed content store. Do not trust the legacy unsigned WebView cache.
export function watchLocalization(onChange) {
  const bridge = window.LotoTNative;
  if (!bridge?.refreshLocalization || !bridge?.getLocalizationPayload) return () => {};
  let last = '';
  const refresh = () => { try { bridge.refreshLocalization(); } catch {} };
  const read = () => {
    try {
      const raw = bridge.getLocalizationPayload();
      if (!raw || raw === last) return;
      last = raw;
      const payload=JSON.parse(raw);
      if (payload.withdrawn === true) { if(remote){remote=null;revision='';onChange();} return; }
      if (acceptLocalization(payload)) onChange();
    } catch {}
  };
  refresh();
  const refreshTimer = setInterval(refresh, 60000);
  const readTimer = setInterval(read, 2000);
  const resume = () => { if (!document.hidden) refresh(); };
  document.addEventListener('visibilitychange', resume);
  return () => { clearInterval(refreshTimer); clearInterval(readTimer); document.removeEventListener('visibilitychange',resume); };
}
const FALLBACKS = Object.freeze({
  en: [],
  fr: ['en'],
  'ar-DZ': ['fr', 'en'],
});

let activeLanguage = applyDocumentLanguage(
  globalThis.window?.LotoTNative?.getAppLanguage?.() || globalThis.document?.documentElement?.lang || globalThis.navigator?.language,
);

export { normalizeLanguage } from './languages.js';
export { LANGUAGE_REGISTRY, DEFAULT_LANGUAGE, getLanguageDirection, applyDocumentLanguage } from './languages.js';

export function setLanguage(value) {
  activeLanguage = applyDocumentLanguage(value);
  return activeLanguage;
}

export function getLanguage() {
  return activeLanguage;
}

export function t(key, values = {}, fallback) {
  const chain = [activeLanguage, ...(FALLBACKS[activeLanguage] || ['en'])];
  let text;
  for (const locale of chain) {
    if (remote?.[locale]?.[key] !== undefined) { text = remote[locale][key]; break; }
    const dictionary = DICTIONARIES[locale];
    if (dictionary && dictionary[key] !== undefined) {
      text = dictionary[key];
      break;
    }
  }
  if (text === undefined) text = fallback === undefined ? key : fallback;
  if (text === null || text === undefined) return '';
  return String(text).replace(/\{([A-Za-z0-9_]+)\}/g, (_, name) => (
    values[name] === null || values[name] === undefined ? '' : String(values[name])
  ));
}
