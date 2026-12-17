export const ECU_FRESH_MS = 30000;
export function freshEcuSignals(signals = [], now = Date.now()) {
 return signals.filter(s => s?.source === 'obd' && s.value != null &&
   s.availability !== 'stale' && Number(s.updated_at) > 0 &&
   Math.max(0, now - Number(s.updated_at)) <= ECU_FRESH_MS);
}
export function vehiclePresentation(status, signals = [], now = Date.now()) {
 const ecu = ['live','demo'].includes(status) ? freshEcuSignals(signals, now) : [];
 const phone = signals.filter(s => ['gps','motion'].includes(s?.source) && s.value != null);
 const kind = status === 'demo' ? 'demo' : status === 'connecting' ? 'connecting' :
   status === 'lost' ? 'retry' : status === 'live' ? (ecu.length ? 'ecu_online' : 'ecu_wait') :
   phone.length ? 'phone_only' : 'offline';
 return {kind, ecu, phone, assessable: ['live','demo'].includes(status) && ecu.length > 0,
   simulated: status === 'demo'};
}
