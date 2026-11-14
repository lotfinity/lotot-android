/** Explicit local test fixtures, not heuristic vehicle identity guessing. */
const TEST_ENDPOINTS = new Set(['100.73.225.127:35000','100.73.225.127:35001','192.168.1.110:35000']);
export function isKnownSoftwareEmulator(status, device) {
  if (status !== 'live' || device?.medium !== 'network') return false;
  return TEST_ENDPOINTS.has(String(device?.address || '').trim());
}
