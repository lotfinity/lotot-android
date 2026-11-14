import test from 'node:test';
import assert from 'node:assert/strict';
import { diagnosticJourney } from './diagnosticJourney.js';
test('offline and connecting never trigger an ECU scan',()=>{
  assert.equal(diagnosticJourney().action,'connect');
  assert.equal(diagnosticJourney({status:'connecting'}).action,null);
});
test('no readings cannot be confused with an analyzed vehicle',()=>{
  assert.equal(diagnosticJourney({status:'live',scanState:'ready'}).mode,'waiting_data');
});
test('connected vehicle gets scan then review or AI',()=>{
  const base={status:'live',signalCount:4};
  assert.equal(diagnosticJourney(base).action,'scan');
  assert.equal(diagnosticJourney({...base,scanState:'scanning'}).action,null);
  assert.equal(diagnosticJourney({...base,scanState:'ready',aiConfigured:true,aiAvailable:false}).action,'review');
  assert.equal(diagnosticJourney({...base,scanState:'ready',aiConfigured:true,aiAvailable:true}).action,'ai');
});
test('demo data follows the same UI but never claims real source',()=>{
  assert.equal(diagnosticJourney({status:'demo',signalCount:5}).stage,2);
});
