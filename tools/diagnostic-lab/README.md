# Diagnostic Lab on ASUS

Open http://100.73.225.127:8099/lab (Tailnet) or http://127.0.0.1:8099/lab locally. Hosted by existing obd-profile-explorer.service, under /home/lofa/projects/obd-profile-explorer. Backups of the original explorer are in backups/pre-lab.

LabCore.java is a desktop adapter compiled from the same Java profile loader, Audi decoder and addressed ISO-TP assembler used by Android; profile resources are read from the source tree. The desktop Python transport currently performs a bounded, calibration-gated Audi scan (not the full Android scheduler); browser UI reuses the existing explorer's lightweight HTML/JS approach.

Replay fixture contains 57 distinct enhanced request/response pairs and measured latencies from Acer's idle, TCM and expansion captures of Dec 9, not full session timing or identity data. Replay and formula trials do not transmit. Formula trial is scratch-only, not a production profile edit.

Live scan: reconfigure the A32 bridge allowed client to ASUS 100.73.225.127, gateway 100.112.182.88:35000, stop competing apps. Park outdoors, P/neutral, parking brake applied, no driving/revving. Choose at most 32 eligible read-only requests, confirm and start; Stop is cooperative. Calibration and stationary checks, one request at a time, no arbitrary commands, no extra BCM/ACM sequences. Live raw capture is saved under lab-captures. Failed/unsynchronized sessions must reconnect/reset before further use. Only Audi engine and transmission supported in live lab v1.

Verified: 57 replay rows (55 positive, 24 decoded unverified, 26 no definition, 5 length/range rejection, 2 NRC31); 214 scoped unique request candidates including 29 implemented, 189 eligible. Browser rendered metrics, formula trial, simulated ELM TCP calibration/decoder/restore test, noncatalog rejection and cross-origin POST gate passed. Actual live ASUS-to-A32 scan not yet tested. Tailnet-only listener; no separate login. Production profile promotion, Peugeot live strategy and shared scheduling remain next steps; build 128 unchanged.
