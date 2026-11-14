/** UI-only next-action planner. It does not issue ECU commands. */
export function diagnosticJourney({ status = 'offline', signalCount = 0, scanState = 'idle', aiConfigured = false, aiAvailable = false } = {}) {
  if (!['live', 'demo'].includes(status)) return { stage: 1, mode: status === 'connecting' ? 'connecting' : 'connect', action: status === 'connecting' ? null : 'connect' };
  if (signalCount <= 0) return { stage: 1, mode: 'waiting_data', action: 'readings' };
  if (scanState === 'scanning') return { stage: 2, mode: 'scanning', action: null };
  if (scanState !== 'ready') return { stage: 2, mode: 'scan', action: 'scan' };
  return aiConfigured && aiAvailable ? { stage: 3, mode: 'ai', action: 'ai' } : { stage: 3, mode: 'review', action: 'review' };
}
