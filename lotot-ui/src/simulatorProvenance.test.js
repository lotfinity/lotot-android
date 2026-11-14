import test from 'node:test';
import assert from 'node:assert/strict';
import { isKnownSoftwareEmulator } from './simulatorProvenance.js';
test('only explicitly configured local ECU test endpoints identify simulated live transport', () => {
  assert.equal(isKnownSoftwareEmulator('live',{medium:'network',address:'100.73.225.127:35001'}),true);
  assert.equal(isKnownSoftwareEmulator('live',{medium:'network',address:'100.73.225.127:35000'}),true);
  assert.equal(isKnownSoftwareEmulator('live',{medium:'network',address:'192.168.1.110:35001'}),false);
  assert.equal(isKnownSoftwareEmulator('live',{medium:'bluetooth',address:'100.73.225.127:35001'}),false);
  assert.equal(isKnownSoftwareEmulator('offline',{medium:'network',address:'100.73.225.127:35001'}),false);
  assert.equal(isKnownSoftwareEmulator('live',{medium:'network',address:'example.org:35001'}),false);
});
