import test from 'node:test';
import assert from 'node:assert/strict';
import {appendTimedHistory,timeGeometry} from './timedHistory.js';
const k=s=>s.key;
test('deduplicate by acquisition time, preserve repeated values at different times',()=>{let h=appendTimedHistory({},[{key:'rpm',updated_at:1000,value:800}],2000,k);h=appendTimedHistory(h,[{key:'rpm',updated_at:1000,value:800},{key:'rpm',updated_at:1500,value:800}],2000,k);assert.deepEqual(h.rpm,[{t:1000,v:800},{t:1500,v:800}]);});
test('reject invalid timestamps and prune old observations',()=>{const h=appendTimedHistory({a:[{t:1,v:5}]},[{key:'a',updated_at:0,value:5},{key:'b',updated_at:400001,value:5}],400000,k);assert.deepEqual(h,{});});
test('irregular sample spacing uses actual elapsed time and breaks gaps',()=>{const g=timeGeometry([{t:1000,v:1},{t:3000,v:2},{t:23000,v:3}],31000,30000);assert.equal(g.segments.length,2);assert.ok(Math.abs(g.segments[0][1].x-g.segments[0][0].x-16.4)<.001);});
test('constant values receive nonzero vertical domain',()=>{const g=timeGeometry([{t:1000,v:0}],2000,1000);assert.ok(g.max>g.min);});

test('nonnegative diagnostic domains do not invent negative RPM ticks',()=>{const g=timeGeometry([{t:1000,v:0},{t:2000,v:0}],2000,1000,15000,true);assert.equal(g.min,0);assert.ok(g.max>0);assert.equal(g.segments[0][0].y,116);});
test('signed measurements retain their actual negative values',()=>{const g=timeGeometry([{t:1000,v:-5},{t:2000,v:-2}],2000,1000,15000,true);assert.ok(g.min<=-5);assert.ok(g.max>=-2);});
