import test from 'node:test';
import assert from 'node:assert/strict';
import { healthAlertCounts, googleFaultSearchUrl } from './healthScreen.js';

test('alert counts do not confuse number of reported DTCs with warning thresholds', () => {
  assert.deepEqual(healthAlertCounts([{level:'warning'},{level:'danger'},{level:'warning'}]), {critical:1,warnings:2});
  assert.deepEqual(healthAlertCounts([]),{critical:0,warnings:0});
});
test('Google search includes valid DTC and vehicle make, excludes VIN', () => {
  const url = googleFaultSearchUrl('p2562',{manufacturer:'Citroën',model:'Berlingo',vin:'WVWZZZAUZHL0T0T01'});
  assert.equal(new URL(url).hostname,'www.google.com');
  const query = new URL(url).searchParams.get('q');
  assert.match(query,/P2562 Citroën Berlingo/);
  assert.doesNotMatch(query,/WVWZZZ/);
});
test('Rejects unrelated or malicious search codes', () => {
  assert.equal(googleFaultSearchUrl('P2562?search=elsewhere'),null);
  assert.equal(googleFaultSearchUrl(''),null);
});

import {faultSummary} from './healthScreen.js';
test('partial Audi scan keeps ABS fault separate from zero generic count and live alerts',()=>{
 const d={scan_status:'incomplete',reported_dtc_count:0,mil:0,scan_services:[{scope:'module',module:'ABS / ESP',received:true,count:1},{scope:'module',module:'Engine',received:true,count:0},{status:'permanent',received:false}]};
 const s=faultSummary(d,[{module:'ABS / ESP',code:'0002FB'},{module:'ABS / ESP',code:'0002FB'}],true,0);
 assert.equal(s.stored,1);assert.equal(s.responded,2);assert.equal(s.attention,true);assert.equal(s.generic[0].received,false);
});
test('unscanned does not mean zero stored faults; unavailable modules not counted as responding',()=>{
 const s=faultSummary({scan_status:'idle',scan_services:[{scope:'module',received:false,count:0}]},[],true,0);
 assert.equal(s.stored,null);assert.equal(s.responded,0);assert.equal(s.attention,false);
});
