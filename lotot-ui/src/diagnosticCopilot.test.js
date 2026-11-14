import test from 'node:test';
import assert from 'node:assert/strict';
import { diagnosticSnapshot, startInvestigation, appendSample, completeSample, copilotPrompt, copilotEvidence, shouldFinishSample, SAMPLE_MS } from './diagnosticCopilot.js';
const now=1_800_000;
const sample=(mnemonic,value,time=now)=>({source:'obd',mnemonic,label:mnemonic,value,unit:'kPa',updated_at:time});
test('P0406 selects observed, fresh read-only EGR-related measurement',()=>{
 const snap=diagnosticSnapshot({status:'demo',now,diagnostics:{scan_status:'ready',dtcs:[{code:'P0406'}]},signals:[sample('mass_airflow',20),sample('engine_rpm',800)]});
 const session=startInvestigation(snap);
 assert.equal(session.source,'recorded_or_synthetic_demo'); assert.equal(session.code,'P0406');assert.equal(session.measurement.mnemonic,'mass_airflow');assert.equal(session.status,'awaiting_approval');
});
test('no ECU evidence or stale signals never authorize a test',()=>{
 for (const status of ['offline','live']) {
  const snap=diagnosticSnapshot({status,now,diagnostics:{scan_status:'idle',reported_dtc_count:2},signals:[sample('engine_rpm',750,now-30000),{...sample('ecu_voltage',13.8),source:'gps'}]});
  assert.equal(startInvestigation(snap).status,'missing_measurement');assert.equal(snap.dtc_scan.codes.length,0);
 }
});
test('samples require distinct, recent OBD timestamps and at least 2 points',()=>{
 const session={...startInvestigation(diagnosticSnapshot({status:'live',now,signals:[sample('engine_rpm',800)]})),status:'sampling'};
 const a=appendSample(session,[sample('engine_rpm',800)],now);
 const b=appendSample(a,[sample('engine_rpm',805)],now+300);
 const c=appendSample(b,[sample('engine_rpm',850,now+500)],now+600);
 assert.equal(c.samples.length,2);const result=completeSample(c,now+8000);
 assert.equal(result.result.outcome,'sample_collected');assert.equal(result.result.average,825);assert.match(copilotPrompt(result),/safe next diagnostic step/);
 assert.equal(copilotEvidence(result).data_source,'live_obd');
});
test('no fabricated conclusion from one reading or unsupported source',()=>{
 const session={...startInvestigation(diagnosticSnapshot({status:'demo',now,signals:[sample('engine_rpm',800)]})),status:'sampling'};
 const one=appendSample(session,[sample('engine_rpm',800)],now);
 const result=completeSample(one,now+8000);
 assert.equal(result.status,'incomplete');assert.equal(copilotPrompt(result),null);
 assert.equal(appendSample({...session,source:'disconnected'},[sample('engine_rpm',800)],now).samples.length,0);
});

test('a pre-approval measurement is not counted as a new sample',()=>{
 const session={...startInvestigation(diagnosticSnapshot({status:'demo',now,signals:[sample('engine_rpm',800)]})),status:'sampling',started_at:now};
 assert.equal(appendSample(session,[sample('engine_rpm',800)],now+100).samples.length,0);
 assert.equal(appendSample(session,[sample('engine_rpm',802,now+120)],now+150).samples.length,1);
});

test('software emulator is explicitly marked and cannot be mistaken for a physical ECU',()=>{
 const snap=diagnosticSnapshot({status:'live',emulator:true,now,signals:[sample('engine_rpm',800)]});
 const session=startInvestigation(snap);
 assert.equal(session.source,'software_emulator');
 assert.match(copilotPrompt({...session,status:'ready_to_interpret',result:{outcome:'sample_collected'}}),/NOT a real vehicle/);
 assert.equal(appendSample({...session,status:'sampling',started_at:now},[sample('engine_rpm',800,now+2000)],now+2100).samples.length,1);
});
test('adaptive sample finishes early only after 3 distinct measurements over four seconds',()=>{
 const session={...startInvestigation(diagnosticSnapshot({status:'live',now,signals:[sample('engine_rpm',800)]})),status:'sampling',started_at:now};
 const one=appendSample(session,[sample('engine_rpm',801,now+1000)],now+1100);
 const two=appendSample(one,[sample('engine_rpm',802,now+2000)],now+2100);
 const three=appendSample(two,[sample('engine_rpm',803,now+3000)],now+3100);
 assert.equal(shouldFinishSample(two,now+8000),false);
 assert.equal(shouldFinishSample(three,now+3500),false);
 assert.equal(shouldFinishSample(three,now+4100),true);
 assert.equal(SAMPLE_MS,30000);
 assert.equal(completeSample(three,now+4100).result.outcome,'sample_collected');
});
