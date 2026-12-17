import assert from 'node:assert/strict';
import test from 'node:test';
import { CHAT_KEY, CHAT_MAX_AGE_MS, CHAT_OPT_IN_KEY, clearSavedChat, loadSavedChat, persistChat, sanitizeChatMessages, shouldSaveChat } from './aiConversation.js';
const NOW = 1794650000000;
const msg = (role, text, age = 1000) => ({ role, text, createdAt: NOW - age });
function store() { const data = new Map(); return { getItem: (k) => data.get(k) ?? null, setItem: (k,v) => data.set(k,v), removeItem: (k) => data.delete(k) }; }
test('local chat saving is explicitly opt-in', () => {
  const s = store(); assert.equal(shouldSaveChat(s), false);
  assert.deepEqual(loadSavedChat(s, NOW), []);
  assert.equal(persistChat(s, [msg('user','hello')], true, NOW), true);
  assert.equal(shouldSaveChat(s), true);
  assert.deepEqual(loadSavedChat(s, NOW), [msg('user','hello')]);
});
test('turning saving off removes both stored chat and preference', () => {
  const s = store(); persistChat(s, [msg('assistant','Hello')], true, NOW);
  persistChat(s, [msg('assistant','Hello')], false, NOW);
  assert.equal(s.getItem(CHAT_KEY), null);
  assert.equal(s.getItem(CHAT_OPT_IN_KEY), null);
});
test('conversation retention filters stale, invalid and non-chat content', () => {
  const clean = sanitizeChatMessages([msg('user','ok'),msg('error','network'),msg('assistant','stale',CHAT_MAX_AGE_MS+1), { role:'user', text:'', createdAt:NOW }, msg('assistant','valid')],NOW);
  assert.equal(clean.length, 2);
  assert.deepEqual(clean.map(x=>x.text), ['ok','valid']);
  assert.equal(sanitizeChatMessages(Array.from({length:55},(_,i)=>msg('user',String(i))),NOW).length,40);
});
test('stored history has no telemetry context, and masks explicitly tagged VINs', () => {
  const s=store(); persistChat(s,[{...msg('assistant','VIN: 1HGCM82633A004352'),context:'private',vehicle:{vin:'123'}}],true,NOW);
  const restored=loadSavedChat(s,NOW);
  assert.equal(restored[0].text,'VIN: [redacted]');
  assert.equal('vehicle' in restored[0],false);
  assert.equal('context' in restored[0],false);
  clearSavedChat(s); assert.equal(s.getItem(CHAT_KEY),null);
});
test('invalid or blocked local storage never crashes the app', () => {
  const s=store();s.setItem(CHAT_OPT_IN_KEY,'1');s.setItem(CHAT_KEY,'{bad json');
  assert.deepEqual(loadSavedChat(s,NOW),[]);
  const unavailable={ getItem(){throw Error('blocked')},setItem(){throw Error('blocked')},removeItem(){throw Error('blocked')} };
  assert.equal(shouldSaveChat(unavailable),false);
  assert.equal(persistChat(unavailable,[msg('user','x')],true,NOW),false);
});

test('previous chats stay bounded, text only and opt-in', async()=>{
 const {saveThreads,readThreads,cleanThreads,CHAT_OPT_IN_KEY}=await import('./aiConversation.js');
 const m=new Map(),store={getItem:k=>m.get(k),setItem:(k,v)=>m.set(k,v),removeItem:k=>m.delete(k)};
 const chat=[{role:'user',text:'VIN WBA12345678901234',createdAt:Date.now(),toolEvents:[{secret:true}]}];
 assert.equal(cleanThreads(Array(15).fill(chat)).length,12);
 saveThreads(store,[chat],false);assert.equal(m.size,0);
 store.setItem(CHAT_OPT_IN_KEY,'1');saveThreads(store,[chat],true);
 const restored=readThreads(store)[0][0];
 assert.equal(restored.text,'VIN [redacted]');assert.equal(restored.toolEvents,undefined);
 saveThreads(store,[],false);assert.deepEqual(readThreads(store),[]);
});

test('a connection refresh cannot replay a previous chat reply or stream chunk',async()=>{
 const prior=globalThis.window,doc=globalThis.document, events=[];globalThis.document={documentElement:{dataset:{}}};
 globalThis.window={LotoTNative:{getAppLanguage:()=>'en'},dispatchEvent:e=>events.push(e.detail)};
 try{
 await import('./native/nativeBridge.js');
 window.lototSetAiState({status:'streaming',delta:'once'});
 window.lototSetAiState({status:'ready',text:'done'});
 window.lototSetAiState({available:true});
 assert.deepEqual(events,[{status:'streaming',delta:'once'},{status:'ready',text:'done'},{available:true}]);
 }finally{globalThis.window=prior;globalThis.document=doc;}
});
