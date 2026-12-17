import test from 'node:test';
import assert from 'node:assert/strict';
import {validateAppearance,applyAppearance} from './remoteAppearance.js';
const valid={schema:1,revision:'a'.repeat(64),appearance:{dark:{background:'#0b1118',surface:'#131b1e',raised:'#151e1e'},light:{background:'#f0f5fa',surface:'#ffffff',raised:'#eef3f8'},cardRadius:14,headingWeight:700}};
test('accept only bounded neutral palette and numeric typography',()=>{
 assert.ok(validateAppearance(valid));
 for(const update of [{cardRadius:100},{headingWeight:'700'},{danger:'#ffffff'},{dark:{...valid.appearance.dark,background:'url(https://example.com)'}},{light:{...valid.appearance.light,surface:'#111111'}}])
  assert.equal(validateAppearance({...valid,appearance:{...valid.appearance,...update}}),null);
});
test('switch dark/light and withdraw while preserving user preferences and semantic colors',()=>{
 const values=new Map([['--accent','#caff00'],['--app-font-family','system-ui']]);
 const root={dataset:{theme:'dark'},style:{setProperty:(k,v)=>values.set(k,v),removeProperty:k=>values.delete(k)}};
 applyAppearance(root,valid,'dark');assert.equal(values.get('--bg'),'#0b1118');assert.equal(values.get('--remote-card-radius'),'14px');
 applyAppearance(root,valid,'light');assert.equal(values.get('--bg'),'#f0f5fa');
 applyAppearance(root,null,'light');assert.equal(values.has('--bg'),false);assert.equal(values.has('--remote-card-radius'),false);assert.equal(root.dataset.appearanceRevision,undefined);
 assert.equal(values.get('--accent'),'#caff00');assert.equal(values.get('--app-font-family'),'system-ui');
});
