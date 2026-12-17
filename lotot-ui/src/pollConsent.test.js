import {test} from 'node:test';
import assert from 'node:assert/strict';
import {compileInteraction,validateAction,validPollScope} from './a2uiSurface.js';
const i={type:'poll_permission',question:'Observe RPM?',measurements:['rpm','map']};
test('permission card binds exact fixed labels and no command',()=>{
 const c=compileInteraction(i,'test')[1].updateComponents.components;
 assert.equal(c.find(x=>x.id==='scope').text,'Read-only · 30 seconds · Engine RPM, Intake manifold pressure');
 assert.deepEqual(validateAction({surfaceId:'test',sourceComponentId:'allow',name:'lototi.poll_permission',context:{decision:'allow'}},i,'test'),{type:'poll_permission',decision:'allow'});
});
test('reject raw command, excess scope, duplicate scope and extra action fields',()=>{
 assert.equal(validPollScope(['22F190']),false);
 assert.equal(validPollScope(['rpm','rpm']),false);
 assert.equal(validPollScope(['rpm','map','maf','speed']),false);
 assert.throws(()=>compileInteraction({...i,measurements:['raw']},'test'));
 assert.throws(()=>validateAction({surfaceId:'test',sourceComponentId:'allow',name:'lototi.poll_permission',context:{decision:'allow',pid:'22F190'}},i,'test'));
});
