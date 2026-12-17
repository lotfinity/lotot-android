/** Opt-in, local-only storage of VISIBLE chat messages, never telemetry prompts. */
export const CHAT_KEY = 'lototi-ai-chat-v1';
export const CHAT_OPT_IN_KEY = 'lototi-ai-chat-save-v1';
export const CHAT_MAX_AGE_MS = 30 * 24 * 60 * 60 * 1000;
export const CHAT_MAX_MESSAGES = 40;
const MAX_TEXT_LENGTH = 6000;

const validTime = (time, now) => Number.isFinite(Number(time)) && Number(time) > 0 && Number(time) <= now + 60000 && now - Number(time) <= CHAT_MAX_AGE_MS;
const maskVin = (text) => text.replace(/\b(VIN[\s:=#-]+)[A-HJ-NPR-Z0-9]{17}\b/gi, '$1[redacted]');

export function sanitizeChatMessages(messages, now = Date.now()) {
  if (!Array.isArray(messages)) return [];
  return messages.filter((message) =>
    message && ['user', 'assistant'].includes(message.role) && typeof message.text === 'string' && message.text.trim() && validTime(message.createdAt, now))
    .slice(-CHAT_MAX_MESSAGES)
    .map(({ role, text, createdAt }) => ({ role, text: maskVin(text.slice(0, MAX_TEXT_LENGTH)), createdAt: Number(createdAt) }));
}

export function shouldSaveChat(storage) {
  try { return storage?.getItem(CHAT_OPT_IN_KEY) === '1'; } catch { return false; }
}

export function loadSavedChat(storage, now = Date.now()) {
  if (!shouldSaveChat(storage)) return [];
  try {
    const decoded = JSON.parse(storage.getItem(CHAT_KEY) || 'null');
    return decoded?.version === 1 ? sanitizeChatMessages(decoded.messages, now) : [];
  } catch { return []; }
}

export function persistChat(storage, messages, enabled, now = Date.now()) {
  try {
    if (!storage) return false;
    if (!enabled) {
      storage.removeItem(CHAT_KEY);
      storage.removeItem(CHAT_OPT_IN_KEY);
      return true;
    }
    storage.setItem(CHAT_OPT_IN_KEY, '1');
    const clean = sanitizeChatMessages(messages, now);
    if (!clean.length) storage.removeItem(CHAT_KEY);
    else storage.setItem(CHAT_KEY, JSON.stringify({ version: 1, messages: clean }));
    return true;
  } catch { return false; }
}

export function clearSavedChat(storage) {
  try { storage?.removeItem(CHAT_KEY); } catch { /* WebView storage can be unavailable. */ }
}

const ARCHIVE_KEY = 'lototi-local-threads-v1';
export function cleanThreads(list, now=Date.now()){
  return (Array.isArray(list)?list:[]).slice(0,12)
    .map(messages=>sanitizeChatMessages(messages,now)).filter(messages=>messages.length);
}
export function readThreads(storage){
  try {return shouldSaveChat(storage)?cleanThreads(JSON.parse(storage.getItem(ARCHIVE_KEY))):[];}
  catch {return [];}
}
export function saveThreads(storage,list,enabled){
  try {
    const clean=enabled?cleanThreads(list):[];
    if(clean.length) storage.setItem(ARCHIVE_KEY,JSON.stringify(clean));
    else storage.removeItem(ARCHIVE_KEY);
    return true;
  } catch {return false;}
}
