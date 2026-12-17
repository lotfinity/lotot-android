import {useEffect,useRef,useState} from 'react';
import {collectStats,eligibleVehicle,metricSample,validDays} from '../driveStatistics.js';
const key='lototi.drive.statistics.v1';
function load(){try{const x=JSON.parse(localStorage.getItem(key)||'{}');return x?.version===1&&x.vehicles&&typeof x.vehicles==='object'?x:{version:1,vehicles:{},last:null};}catch{return {version:1,vehicles:{},last:null};}}
export function useDriveStatistics(ctx){
 const [ledger,setLedger]=useState(load),[identity,setIdentity]=useState(null),[armed,setArmed]=useState(null),[storageError,setStorageError]=useState(false);
 const state=useRef(ledger),prev=useRef({}),dirty=useRef(false);
 const eligible=eligibleVehicle(ctx);
 const vin=eligible?ctx.vehicle.vin:null;
 const session=vin?vin+'|'+String(ctx.connected?.address||ctx.bluetooth?.connectedDevice?.address||''):'';
 useEffect(()=>{let active=true;setIdentity(null);setArmed(null);prev.current={};
  if(vin&&globalThis.crypto?.subtle)crypto.subtle.digest('SHA-256',new TextEncoder().encode('lototi-stats:'+vin)).then(buf=>{if(active)setIdentity({session,id:Array.from(new Uint8Array(buf),x=>x.toString(16).padStart(2,'0')).join('')});}).catch(()=>{});
  return()=>{active=false;};
 },[session,vin]);
 const id=identity?.session===session?identity.id:null;
 const recording=!!id&&armed===session&&eligible;
 const parked=metricSample(ctx.signals,13,Date.now(),350,['km/h'])?.value===0;
 const canStart=!!id&&eligible&&parked;
 function flush(){if(!dirty.current)return;try{localStorage.setItem(key,JSON.stringify(state.current));dirty.current=false;setStorageError(false);}catch{setStorageError(true);}}
 useEffect(()=>{const timer=setInterval(flush,5000);const hidden=()=>{if(document.hidden){prev.current={};flush();}};document.addEventListener('visibilitychange',hidden);window.addEventListener('pagehide',flush);return()=>{clearInterval(timer);document.removeEventListener('visibilitychange',hidden);window.removeEventListener('pagehide',flush);flush();};},[]);
 useEffect(()=>{if(!recording||document.hidden){prev.current={};return;}
  const now=Date.now(),old=state.current.vehicles[id]||{name:[ctx.vehicle.manufacturer,ctx.vehicle.model].filter(Boolean).join(' '),days:{}};
  const speed=metricSample(ctx.signals,13,now,350,['km/h']),rate=metricSample(ctx.signals,94,now,300,['l/h']);
  const result=collectStats(old.days,prev.current,speed,rate);prev.current=result.prev;
  if(result.days===old.days)return;
  const next={version:1,last:id,vehicles:{...state.current.vehicles,[id]:{...old,days:validDays(result.days,now)}}};
  state.current=next;dirty.current=true;setLedger(next);
 },[ctx.signals,recording,id,ctx.vehicle.manufacturer,ctx.vehicle.model]);
 function toggle(){if(recording){setArmed(null);prev.current={};flush();}else if(canStart){prev.current={};setArmed(session);}}
 const selected=id||ledger.last;
 return {recording,eligible:eligible&&!!id,canStart,toggle,days:validDays(ledger.vehicles[selected]?.days),vehicleName:ledger.vehicles[selected]?.name||[ctx.vehicle?.manufacturer,ctx.vehicle?.model].filter(Boolean).join(' '),storageError};
}
