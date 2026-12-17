// Manufacturer-specific values stay enhanced even when a dashboard mapping is validated.
export function liveSource(signal) {
  if (['motion','gps'].includes(signal?.source)) return 'phone';
  if (signal?.source==='obd') return signal.profile || signal.lid!=null || signal.dashboard_evidence ? 'enhanced' : 'standard';
  return 'other';
}
export function readingsForSource(signals,source) {
  return signals.filter(s=>liveSource(s)===source);
}
export function liveSourceCounts(signals) {
  const counts={standard:0,enhanced:0,phone:0,other:0};
  for(const s of signals) counts[liveSource(s)]++;
  return counts;
}
