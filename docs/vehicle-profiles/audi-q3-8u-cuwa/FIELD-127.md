# Combined Audi and Peugeot field build 127 — 2026-12-09

Version 0.9.17-dual-profile-field-pid. APK SHA256 b3271f2a16390029f79adc733ec9341b080154f4fb0aa389ada18b0ce7bb263d. Archived at /home/lofa/projects/lotot-build-logs/transfer/LoToTi-Field-0.9.17-Dual-Profile.apk. Build 126 and modified source files preserved in audi-field127-backup-20261209-101729. Source worktree contains previous parallel changes and is not committed.

## Evidence and changes
- Actual Audi Dec 7 capture guided-1796677993576.tsv: 22114E -> 7E80562114E0253; 22114F -> 7E80562114F0253; 221153 -> 7E8056211530000; 221156 -> 7E80762115601FFDC2C. The four replies are tested using the current decoder and routing recovery. No physical car available Dec 9; new responses not claimed.
- Match still requires Audi Q3 8U VIN and exact ECM CALID 04L016BH2916BEAK. TCM polling requires exact 7E9 CALID 0BH300012K  4704 and discovery of the module. Neither missing VIN nor VIN alone grants Audi enhanced polling.
- Remove guided-capture-only restriction. Add manual pause/resume for this connection. Start only after a positive standard Mode 01 reply. Keep UDS service 22 in the existing default session; do not copy Peugeot KWP 81/10C0 into Audi. No new write, actuator, security, session-changing or DPF regeneration commands.
- Share the addressed ISO-TP assembly implementation from Peugeot, with strict address, length, sequence, positive service and DID validation. Multi-frame and little-endian TCM tests are synthetic; the four historical single-frame Audi fixtures are real.
- 29 candidate definitions (24 ECM, 5 TCM). Remove DL382-specific clutch definitions and MQB-specific NOx candidate. Add selected PQ35 engine and TCM candidates; exact DQ500 mapping still needs live verification. No mass import of proprietary Car Scanner catalog. Source: OBDb Audi-Q3 commit 9627b40, CC BY-SA 4.0, https://github.com/OBDb/Audi-Q3/blob/9627b40/signalsets/v3/default.json . Attribution and OBDb prelaunch contact requirement retained. Unknown units remain blank. Some captured values, including distance since regeneration, need independent plausibility and scale checks. All-ones unsigned values are conservatively withheld, not interpreted as a proven ECU sentinel.
- Four-read bounded batches, 2.5s gap after restoration, retry/unsupported tracking and per-module candidate status. VAG source labels and candidate formula status in UI; candidate measurements excluded from automated health alerts. Peugeot candidate implementation remains included.
- 164 Java tests and 47 UI tests passed; build successful. A41 installed and version verified. A32 APK transferred to Acer; check installation independently.

## Next vehicle session
1. Park outdoors, engine off initially, ignition ON. Use current field build; one OBD client only. Confirm exact identity, protocol and module addresses.
2. Start guided capture before changing states. Record standard readings and all enhanced replies, session restoration, per-DID support, invalid/sentinel values. Compare raw values to captured fixtures. If no response, inspect NRC/transport; do not add a session change without vehicle-specific evidence.
3. With operator present, safe stationary idle, capture matched standard and enhanced readings. Compare Car Scanner sequentially over bridge using same selected sensors and conditions. Record ECU request bytes, raw response, reference value and unit; only promote independently verified mappings. No DPF regeneration or coding.
4. Turn ignition off when done, close diagnostic clients, verify polling cessation; adapter power management is a separate pending task.

## Deployment follow-up
A32 Tailscale/ADB stopped responding during differential APK transfer. Build 127 installation not confirmed there; full APK on Acer verified. A41 installation confirmed. Do not claim a new live vehicle test.
