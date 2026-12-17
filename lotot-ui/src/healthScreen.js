/** The health summary shows sensor threshold alerts, separately from ECU DTCs. */
export function healthAlertCounts(alerts = []) {
  return alerts.reduce((counts, alert) => {
    if (alert?.level === 'danger') counts.critical += 1;
    else if (alert?.level === 'warning') counts.warnings += 1;
    return counts;
  }, {critical: 0, warnings: 0});
}

/** Never put potentially personal VIN/session identifiers into external searches. */
export function googleFaultSearchUrl(code, vehicle = {}) {
  const normalized = String(code || '').trim().toUpperCase();
  if (!/^[PBCU][0-9A-F]{4}$/.test(normalized)) return null;
  const clean = (value) => String(value || '').replace(/[^\p{L}\p{N} .-]/gu, ' ').trim().slice(0, 45);
  const terms = [normalized, clean(vehicle.manufacturer), clean(vehicle.model), 'OBD2 fault code'].filter(Boolean);
  return 'https://www.google.com/search?q=' + encodeURIComponent(terms.join(' '));
}

// Stored module faults and live threshold alerts are independent evidence.
export function faultSummary(diagnostics = {}, dtcs = [], assessable = false, alerts = 0) {
  const services = Array.isArray(diagnostics?.scan_services) ? diagnostics.scan_services : [];
  const modules = services.filter(s=>s.scope==='module');
  const generic = services.filter(s=>s.scope!=='module');
  const completed = ['ready','incomplete'].includes(diagnostics?.scan_status);
  const stored = new Set(dtcs.filter(d=>d?.code).map(d=>(d.module||'OBD')+':'+String(d.code).toUpperCase())).size;
  const reported = Number(diagnostics?.reported_dtc_count)||0;
  const attention = stored>0 || reported>0 || Number(diagnostics?.mil)>0 || alerts>0 || modules.some(m=>m.received===true&&Number(m.count)>0);
  return {modules,generic,completed,stored:completed||stored?stored:null,responded:modules.filter(m=>m.received===true).length,attention:assessable&&attention};
}
