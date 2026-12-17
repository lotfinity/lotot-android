import test from 'node:test';
import assert from 'node:assert/strict';
import {knowledgeForCode,referenceContext} from './diagnosticKnowledge.js';
test('raw identifiers require observed module scope; generic namespace separate',()=>{
 let args;
 const b={lookupDiagnosticKnowledge:(...a)=>{args=a;return JSON.stringify({revision:'abc',definitions:[{description:'reference',match:'related_variant_candidate'}]})}};
 assert.deepEqual(knowledgeForCode({code:'0002FB'}, {},b),[]);
 assert.equal(knowledgeForCode({code:'0002FB',scope:'module',module:'ABS',ecu_part:'5N0614109CA'},{manufacturer:'Audi',model:'Q3'},b).length,1);
 assert.deepEqual(args.slice(0,6),['0002FB','uds_hex','Audi','Q3','ABS','5N0614109CA']);
 knowledgeForCode({code:'P0401'}, {},b);assert.equal(args[1],'sae');
 assert.match(referenceContext([{code:'P0401'}],{},b),/NOT live evidence/);
});
test('absent or malformed bridge fails closed',()=>{
 assert.deepEqual(knowledgeForCode({code:'P0401'}, {},{lookupDiagnosticKnowledge:()=>'{bad'}),[]);
 assert.equal(referenceContext([],{},{}),null);
});
