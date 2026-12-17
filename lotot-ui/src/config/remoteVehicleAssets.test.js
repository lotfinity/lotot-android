import test from 'node:test';
import assert from 'node:assert/strict';
import {validateVehicleAssets,vehicleAssetSource} from './remoteVehicleAssets.js';
import {resolveDashboardAssets} from '../dashboardAssets.js';
const slot='audi-q3-8u/front', path='./vehicle-assets/'+slot+'.png';
const b64=Buffer.from('RIFF0000WEBP0000').toString('base64');
const input={schema:1,revision:'a'.repeat(64),assets:{[slot]:b64}};
test('raster data slot overrides only matching bundled asset; missing slot falls back',()=>{
 const pack=validateVehicleAssets(input);assert.ok(pack);assert.equal(vehicleAssetSource(pack,path),'data:image/webp;base64,'+b64);
 assert.equal(vehicleAssetSource(pack,'./vehicle-assets/audi-q3-8u/engine.png'),'./vehicle-assets/audi-q3-8u/engine.png');
 assert.equal(vehicleAssetSource(null,path),path);
 assert.equal(vehicleAssetSource(pack,'https://example.com/front.png'),'https://example.com/front.png');
});
test('reject arbitrary paths, remote URLs, SVG, invalid signatures and oversized data',()=>{
 for(const assets of [{[slot]:'https://example.com/x.webp'},{'../front':b64},{[slot]:Buffer.from('<svg/>').toString('base64')},{[slot]:'A'.repeat(200004)},{'new-car/front':b64}])
  assert.equal(validateVehicleAssets({...input,assets}),null);
 assert.equal(validateVehicleAssets({...input,revision:'bad'}),null);
});
test('artwork pack cannot confer identity or authorize diagnostic display',()=>{
 assert.equal(resolveDashboardAssets('offline',{manufacturer:'Audi',model:'Q3'},true),null);
 assert.equal(resolveDashboardAssets('live',{manufacturer:'Audi',model:'Q3'},true),null);
});
