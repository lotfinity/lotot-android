import test from 'node:test';import assert from 'node:assert/strict';import {profileStatus,profileReading,profileMatches} from './profileCatalog.js';
const row={profile:'audi_q3_cuwa',key:'boost',header:'7E0',request:'221057',label:'Boost pressure',enabled:true};
test('offline, wrong vehicle and untested remain distinct',()=>{assert.equal(profileStatus(row,{},'offline','',null),'offline');assert.equal(profileStatus(row,{},'live','peugeot',null),'unmatched');assert.equal(profileStatus(row,{},'live',row.profile,null),'untested')});
test('record or request response is not validated reading',()=>{assert.equal(profileStatus(row,{enhanced_support:{boost:'response_valid'}},'live',row.profile,null),'unverified');assert.equal(profileStatus({...row,enabled:false},{},'live',row.profile,null),'layout')});
test('matching live value only',()=>{const r={source:'obd',profile:'candidate',key:'VAG_7E0_1057',value:0};assert.equal(profileReading(row,[r],'demo',row.profile),null);assert.equal(profileReading(row,[r],'live',row.profile),r);assert.equal(profileMatches(row,'boost 1057'),true)});


test('held rows remain held even offline and cannot present a reading',()=>{const held={...row,enabled:false,strategy:'uds22_review_held'};assert.equal(profileStatus(held,{},'offline','',null),'review_held');assert.equal(profileReading(held,[{source:'obd',profile:'candidate',key:'VAG_7E0_1057',value:4}], 'live',row.profile),null)});
