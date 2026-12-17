# LoToTi development tracking

The ASUS private project tracker is at http://100.73.225.127:8098/ (Tailnet). Its source watcher observes this repository without writing to it. Source snapshots and project task evidence are separate.

For each development session:
- Read the relevant work item before editing.
- Record implementation, build, deployment and vehicle-validation outcomes separately.
- Update the task with concrete evidence and blockers, including exact build number, tests, capture path or commit as applicable.
- Do not mark sensor formulas verified based solely on a positive ECU response or passing synthetic tests.
- Keep the existing source-control discipline: review changes and avoid silently committing unrelated work.

Local agent CLI:
  python3 /home/lofa/Services/lototi-project-tracker/tracker.py status
  python3 /home/lofa/Services/lototi-project-tracker/tracker.py task '{"id":"TASK-ID","state":"in_progress","evidence":"Confirmed evidence"}'

MCP stdio command: /usr/bin/python3 /home/lofa/Services/lototi-project-tracker/tracker.py mcp

See the tracker README for scope, limitations and operation.
