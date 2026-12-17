import test from 'node:test';
import assert from 'node:assert/strict';
import {normalizeReadiness} from './diagnosticReadiness.js';
test('diesel readiness interprets packed support and incomplete bits and keeps raw value',()=>{
 const a=normalizeReadiness([{mnemonic:'status_ignition_monitoring',value:1},{mnemonic:'status_catalyst_test',value:257},{mnemonic:'status_secondary_air_system_test',value:256},{mnemonic:'status_oxygen_sensor_heater_test',value:0},{mnemonic:'status_fuel_system',value:1},{mnemonic:'status_catalyst_test_41',value:1}]);
 assert.deepEqual(a.map(s=>s.value),['Compression ignition','Incomplete','Complete','Not supported','Complete','Disabled / incomplete']);
 assert.match(a[1].label,/NMHC/);assert.match(a[2].label,/Boost/);assert.match(a[3].label,/Particulate/);assert.equal(a[1].raw_value,257);
});
test('missing since-clear support is unknown in current cycle',()=>{
 const [a]=normalizeReadiness([{mnemonic:'status_catalyst_test_41',value:257}]);assert.equal(a.value,'Unknown');
});
test('not-supported status is not a completed test',()=>{
 const a=normalizeReadiness([{mnemonic:'status_ignition_monitoring',value:0},{mnemonic:'status_catalyst_test',value:1}]);assert.equal(a[1].value,'Not supported');
});
