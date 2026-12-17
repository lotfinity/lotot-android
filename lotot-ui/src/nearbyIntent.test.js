import test from 'node:test';
import assert from 'node:assert/strict';
import {nearbyIntent} from './nearbyIntent.js';
test('nearby consent intent in supported languages',()=>{for(const q of ['win a9rab mecanician','nearest mechanic','garage proche de moi','أقرب ميكانيكي','en yakın tamirci'])assert.equal(nearbyIntent(q),true,q);});
test('ordinary diagnostics and named remote searches do not trigger consent',()=>{for(const q of ['scan DTC','what is P0401','mechanics in Sétif','fuel consumption'])assert.equal(nearbyIntent(q),false,q);});
