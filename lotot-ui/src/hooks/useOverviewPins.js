import {useState} from 'react';
import {signalKey} from '../utils/signalUtils.js';
const storage='lototi.overview.pins.v1';
function load(){try{const p=JSON.parse(localStorage.getItem(storage)||'[]');return Array.isArray(p)?p.filter(x=>x&&typeof x.key==='string'&&typeof x.label==='string').slice(0,6):[];}catch{return [];}}
export function useOverviewPins(){
 const [pins,setPins]=useState(load);
 function toggle(s){if(!s)return;const key=signalKey(s);setPins(old=>{const next=old.some(p=>p.key===key)?old.filter(p=>p.key!==key):old.length<6?[...old,{key,label:String(s.label||s.mnemonic||key),mnemonic:s.mnemonic,unit:s.unit,source:s.source,profile:s.profile}]:old;try{localStorage.setItem(storage,JSON.stringify(next));}catch{}return next;});}
 return {pins,toggle,isPinned:s=>pins.some(p=>p.key===signalKey(s))};
}
