/** Read-only evidence planner. Never sends ELM327 or actuator commands. */
const CANDIDATES = Object.freeze({
  egr: ['egr_commanded', 'egr_error', 'egr_position', 'mass_airflow', 'maf', 'intake_manifold_pressure', 'engine_rpm'],
  boost: ['intake_manifold_pressure', 'boost_pressure', 'barometric_pressure', 'engine_rpm'],
  airflow: ['mass_airflow', 'maf', 'intake_air_temperature', 'intake_manifold_pressure', 'engine_rpm'],
  electrical: ['ecu_voltage', 'module_voltage', 'engine_rpm'],
  coolant: ['engine_coolant_temperature', 'coolant_temp', 'engine_rpm'],
  fuel: ['fuel_pressure', 'fuel_pressure_rel', 'frp_relative', 'engine_rpm'],
});
const DEFAULT_CANDIDATES = ['engine_rpm', 'vehicle_speed', 'engine_coolant_temperature', 'ecu_voltage', 'module_voltage'];
export const SAMPLE_MS = 30000;
export const EARLY_SAMPLE_MIN_MS = 4000;
export const EARLY_SAMPLE_POINTS = 3;
export const MAX_SAMPLE_POINTS = 32;
const NUMERIC = value => value !== null && value !== undefined && value !== '' && Number.isFinite(Number(value));
const CODE = /^[PCBU][0-9A-F]{4}$/;
const fresh = (time, now) => Number.isFinite(Number(time)) && Number(time) > 0 && now - Number(time) >= -2000 && now - Number(time) <= 15000;

export function diagnosticSnapshot({ status = 'offline', signals = [], diagnostics = {}, vehicle = {}, now = Date.now(), emulator = false } = {}) {
  const active = ['demo', 'live'].includes(status);
  const measurements = active ? signals.filter(signal => signal?.source === 'obd' && signal?.mnemonic && !String(signal.mnemonic).startsWith('ACC_')).slice(0, 80).map(signal => {
    const updatedAt = Number(signal.updated_at) || 0;
    return { mnemonic: String(signal.mnemonic).slice(0, 64), label: String(signal.label || signal.mnemonic).slice(0, 100), unit: String(signal.unit || '').slice(0, 22), value: NUMERIC(signal.value) ? Number(signal.value) : null,
      state: !NUMERIC(signal.value) ? 'not_measured' : fresh(updatedAt, now) ? 'measured' : 'stale', updated_at: updatedAt, source: 'obd' };
  }) : [];
  const dtcs = diagnostics?.scan_status === 'ready' && Array.isArray(diagnostics?.dtcs) ? diagnostics.dtcs.filter(d => CODE.test(String(d?.code || '').toUpperCase())).slice(0, 25).map(d => ({ code:String(d.code).toUpperCase(), status:String(d.status || 'unknown'), description:String(d.description || '').slice(0, 180) })) : [];
  return { version: 1, source: status === 'demo' ? 'recorded_or_synthetic_demo' : status === 'live' ? emulator ? 'software_emulator' : 'live_obd' : 'disconnected',
    captured_at: now, vehicle: { manufacturer: String(vehicle?.manufacturer || '').slice(0, 65), model: String(vehicle?.model || '').slice(0, 65), year: String(vehicle?.model_year || '').slice(0, 10) },
    dtc_scan: { state: String(diagnostics?.scan_status || 'not_scanned'), codes: dtcs, reported_count: diagnostics?.reported_dtc_count ?? null },
    measurements };
}

function candidateGroup(code) {
  if (/^P04(0[0-9]|1[0-9])/.test(code)) return CANDIDATES.egr;
  if (/^P02(3[0-9]|9[0-9])/.test(code)) return CANDIDATES.boost;
  if (/^P01(0[0-9]|1[0-9])/.test(code)) return CANDIDATES.airflow;
  if (/^P056[0-9]/.test(code)) return CANDIDATES.electrical;
  if (/^P021[0-9]/.test(code)) return CANDIDATES.coolant;
  if (/^P00(8[0-9]|9[0-9])/.test(code)) return CANDIDATES.fuel;
  return DEFAULT_CANDIDATES;
}

export function startInvestigation(snapshot) {
  const code = snapshot.dtc_scan.codes[0]?.code || null;
  const candidateNames = candidateGroup(code || '');
  const sample = candidateNames.map(name => snapshot.measurements.find(x => x.mnemonic === name && x.state === 'measured')).find(Boolean) || null;
  return { id: `diag-${snapshot.captured_at}`, source: snapshot.source, vehicle: snapshot.vehicle, code,
    scan_state: snapshot.dtc_scan.state, measurement: sample ? { mnemonic:sample.mnemonic, label:sample.label, unit:sample.unit } : null,
    status: sample ? 'awaiting_approval' : 'missing_measurement', initial_snapshot:snapshot,
    samples: [], result:null };
}

export function appendSample(session, signals, now = Date.now()) {
  if (!session || session.status !== 'sampling' || !session.measurement || !['live_obd','software_emulator','recorded_or_synthetic_demo'].includes(session.source)) return session;
  const signal = signals.find(s => s.source === 'obd' && s.mnemonic === session.measurement.mnemonic);
  if (!signal || !NUMERIC(signal.value) || !fresh(signal.updated_at, now)) return session;
  const timestamp = Number(signal.updated_at);
  if (timestamp <= Number(session.started_at || 0) || session.samples.some(point => point.time === timestamp) || session.samples.length >= MAX_SAMPLE_POINTS) return session;
  return { ...session, samples:[...session.samples,{time:timestamp,value:Number(signal.value)}] };
}

export function shouldFinishSample(session, now = Date.now()) {
  if (!session || session.status !== 'sampling') return false;
  return session.samples.length >= EARLY_SAMPLE_POINTS && now - session.started_at >= EARLY_SAMPLE_MIN_MS;
}

export function completeSample(session, now = Date.now()) {
  if (!session || session.status !== 'sampling') return session;
  const values = session.samples.map(point => point.value);
  const result = { mnemonic:session.measurement.mnemonic, unit:session.measurement.unit, count:values.length,
    first_at:session.samples[0]?.time || null, last_at:session.samples.at(-1)?.time || null,
    min:values.length ? Math.min(...values) : null, max:values.length ? Math.max(...values) : null,
    average:values.length ? values.reduce((sum,v)=>sum+v,0)/values.length : null, finished_at:now,
    outcome:values.length >= 2 ? 'sample_collected' : 'insufficient_new_readings' };
  return { ...session,status:result.outcome === 'sample_collected' ? 'ready_to_interpret' : 'incomplete',result };
}

export function copilotPrompt(session) {
  if (!session || session.status !== 'ready_to_interpret' || session.result?.outcome !== 'sample_collected') return null;
  return `Act as a cautious automotive diagnostic copilot. Interpret the measured evidence for ${session.code || 'this session'} and the read-only ${session.measurement.mnemonic} sample. Explain what it does and does not prove; give one safe next diagnostic step. Do not invent a manufacturer-specific procedure or recommend replacing parts without corroboration. ${session.source === 'recorded_or_synthetic_demo' || session.source === 'software_emulator' ? 'This is SOFTWARE-SIMULATED ECU evidence, NOT a real vehicle. Never infer a physical component failure.' : 'This is a live OBD session.'}`;
}

export function copilotEvidence(session) {
  if (!session) return null;
  return { kind:'lototi_read_only_investigation', data_source:session.source, dtc:session.code, scan_state:session.scan_state,
    selected_measurement:session.measurement, result:session.result, evidence_limitations:['observed PIDs do not prove that every vehicle supports active polling','code alone cannot identify a failed component','no actuator or ECU write commands were executed'] };
}
