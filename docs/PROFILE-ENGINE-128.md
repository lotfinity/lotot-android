# LoToTi profile engine — build 128

## Architecture
The Android native diagnostic layer, not React, owns vehicle communication. Versioned UTF-8 TSV packs in `library/src/main/java/com/fr3ts0n/ecu/prot/obd/res/` load existing OBDb-derived Audi UDS definitions and independently sourced PSA-RE record layouts. `DiagnosticProfile` implements common validated bit extraction and numerical scaling. Existing `AudiReadSession` (UDS 22) and `PeugeotReadSession` (KWP field records) remain the transport strategies; calibration gates, adapter restoration, bounded polling and standard OBD fallback are preserved. No arbitrary command scripts or proprietary Car Scanner data are imported.

- `audi-cuwa.profile.tsv`: 29 candidates (24 engine, 5 transmission). Columns: request CAN address, DID (hex), key, label, unit, bytes, signed, multiplier, offset, little-endian. Read service 22 only, existing 7E0/7E1 routes only, exact vehicle and TCM matching remain required.
- `peugeot-edc17c10.profile.tsv`: 175 public-layout fields across eight records; 19 field-enabled candidates. Columns: LID (hex), record length, key, label, unit, start bit, width, factor, offset, signed, field-candidate flag, optional enumeration (number=label pairs separated by pipe). Only C7/C9/CB are eligible for the calibration-gated field polling strategy. Existing legacy/manual path is preserved. A selected field implies reading its shared record, not an individual field request.
- `DiagnosticProfile.catalog()` plus native bridge expose module, key, request, enabled status and provenance. React Live > Vehicle profiles & ECU modules provides browsing and selection; selection requires a live matched vehicle and resets on reconnect. Source selection does not activate a vehicle or permit unrestricted bus commands.

## Developer profile replacement without rebuilding
Debug/field builds may load validated local packs at process start from the app-private files/diagnostic-profiles directory. Malformed packs fall back to bundled versions. This is an ADB/developer-only interface, not a production file picker or arbitrary online update service. Treat local definitions as unverified. Use independently sourced/appropriately licensed definitions; do not import the proprietary reference database. Stop/disconnect diagnostics before force-stopping the app for a profile update.

Example for an authorized test device (replace SERIAL and use a reviewed TSV):

    adb -s SERIAL shell am force-stop com.lotot.android.field
    adb -s SERIAL shell run-as com.lotot.android.field mkdir -p files/diagnostic-profiles
    adb -s SERIAL shell 'run-as com.lotot.android.field sh -c "cat > files/diagnostic-profiles/audi-cuwa.profile.tsv"' < reviewed-audi.profile.tsv

Restart app and inspect profile workspace. Remove local file and restart to restore the bundled pack. No new protocol strategy or new vehicle identity can be introduced by a data pack alone in this milestone.

## Remaining validation
Real-car regression with selected and default polling for both vehicles; validate individual measurements and provenance. Add general identity/strategy registry and a production profile update/import workflow. New workspace text is currently English. Explorer source comparison reads TSV files, not Java arrays. Prior build 127 retained as rollback.

## Deployment 2026-12-09
Build 128 signed with the original field debug certificate; A41 installed in-place and launched. Android WebView native catalog: 204 definitions, 48 enabled candidates; Audi and Peugeot switching verified. A32 and Note20 remain on verified build 127 as field baselines. No real-car validation performed. APK: `/home/lofa/projects/lotot-build-logs/transfer/LoToTi-Field-0.9.18-Profile-Engine.apk`.

## Audi bridge field session — Dec 9
Acer connected to A32 bridge 0.2; stopped competing field app service. Ignition: four known ECM requests responded. At stationary idle (891.5 rpm, 0 km/h), 24/24 ECM requests positive; TCM Mode 09 calibration 0BH300012K  4704 confirmed, 5/5 TCM requests positive. First separate TCM session timed out before RFCOMM finished (~9.6s); longer initial timeout succeeded. Restored adapter header/filter/headers (ATCRA rejected, ATAR accepted). Actual build 128 Java decoder replay of real frames: ECM 22/24, TCM 2/5; length rejects 15AA, 102B, 102C, 101A; range reject 1626. Implausible values include 33550.833 km since regen, 4.786 bar idle boost; negative clutch pressures need interpretation. No formulas promoted to validated. Raw records: Acer /home/lofa/Projects/lotot-vehicle-lab/real-captures/audi-bridge-20261209/{ignition-1796823692,idle-1796823811,tcm-retry-1796823887}.jsonl. A32 remains build 127; host direct TCP + actual Java replay is not an end-to-end Android build 128 test. No source profile modifications in this session.

### Additional profile exploration
20 additional engine and 8 transmission read-only DIDs from EA288/DQ500 research reference queried after exact calibration and stationary checks. 18/20 engine positive; 221ABA and 2212FC rejected with 7F2231. All 8 transmission positive: 2104, 380C, 380D, 380E, 380F, 1117, 1058, 106D. Combined 55/57 distinct addressed requests positive across session. Raw capture Acer /home/lofa/Projects/lotot-vehicle-lab/real-captures/audi-bridge-20261209/expansion-1796824081.jsonl. No new definitions imported or formulas validated. Adapter restoration via ATAR confirmed.
