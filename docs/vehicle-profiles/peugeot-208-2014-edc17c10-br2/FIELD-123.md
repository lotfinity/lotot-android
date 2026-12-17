# Field build 123 — Peugeot candidate
- Corrected impossible activation guard: the VIN decoder does not implement Peugeot model decoding. The explicit ECU confirmation in More remains mandatory; a known non-VF3 VIN vetoes activation. Missing VIN is not treated as verified identity.
- Retained CAN 6A8/688, protocol 6, Bosch identification record 2180, exact record lengths and adapter restoration; added public C7 record (64 fields).
- Car Scanner extraction independently confirms C7/C9/CB read request suffix 8001; fallback only after NO DATA or 7F2131, not after session/security errors. Do not assume the proprietary payload layout equals the public one.
- The captured Car Scanner definition includes 81, 10C0, 82 diagnostic-session controls. 10C0 is documented as coding/download session in local arduino-psa-diag reference; not sent by this build. No write/reset/security/actuator requests.
- Candidate results are response-valid but formula-unverified until compared with the real ECU. Normal Mode 01 is retained.
- Real vehicle acceptance: explicit selection, successful 2180, at least one valid record, compare RPM/rail pressure/DPF against a known-good reference, then verify Mode 01 recovery and disconnect/reconnect. If no valid enhanced data, keep standard OBD and capture the response.
- Source: local PSA-RE snapshot and extracted Car Scanner target-vehicle-profiles/peugeot-208-engine.json; no proprietary definitions copied into application.
