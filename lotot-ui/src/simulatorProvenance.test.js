import test from 'node:test';
import assert from 'node:assert/strict';
import { isKnownSoftwareEmulator, isRecordedAudiReplay } from './simulatorProvenance.js';
test('only explicitly configured local ECU test endpoints identify simulated live transport', () => {
  assert.equal(isKnownSoftwareEmulator('live',{medium:'network',address:'100.73.225.127:35001'}),true);
  assert.equal(isKnownSoftwareEmulator('live',{medium:'network',address:'100.73.225.127:35000'}),true);
  assert.equal(isKnownSoftwareEmulator('live',{medium:'network',address:'192.168.1.110:35001'}),false);
  assert.equal(isKnownSoftwareEmulator('live',{medium:'bluetooth',address:'100.73.225.127:35001'}),false);
  assert.equal(isKnownSoftwareEmulator('offline',{medium:'network',address:'100.73.225.127:35001'}),false);
  assert.equal(isKnownSoftwareEmulator('live',{medium:'network',address:'example.org:35001'}),false);
});

test('recorded Audi transport is explicitly marked as replay, not physical',()=>{const d={medium:'network',address:'100.73.225.127:35003'};assert.equal(isKnownSoftwareEmulator('live',d),true);assert.equal(isRecordedAudiReplay('live',d),true);assert.equal(isRecordedAudiReplay('offline',d),false);assert.equal(isRecordedAudiReplay('live',{...d,address:'100.112.182.88:35000'}),false);});

test('full Audi acceptance endpoint is replay-provenanced',()=>{const d={medium:'network',address:'100.73.225.127:35004'};assert.equal(isKnownSoftwareEmulator('live',d),true);assert.equal(isRecordedAudiReplay('live',d),true);});
