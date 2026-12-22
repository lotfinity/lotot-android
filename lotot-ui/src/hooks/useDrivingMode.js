import {useEffect,useMemo,useRef,useState} from 'react';
import {vehicleOperatingState,autoDrivingStep,drivingSample,integrateSample,drivingPreference,drivingExitAllowed,ENGINE_OFF_EXIT_MS} from '../drivingState.js';
const key='lototi.driving.mode';
function readMode(){try{return drivingPreference(localStorage.getItem(key));}catch{return 'auto';}}
export function useDrivingMode(ctx,allowed){
  const [preference,setPreference]=useState(readMode);
  const [open,setOpen]=useState(false);
  const tracker=useRef(null);
  const [override,setOverride]=useState(false);
  const dismissed=useRef(false);
  const state=useMemo(()=>vehicleOperatingState(ctx.status,ctx.signals,ctx.now),[ctx.status,ctx.signals,ctx.now]);
  const motionLocked=open&&preference==='auto'&&!drivingExitAllowed(state,tracker.current,ctx.now,ctx.status);
  const locked=motionLocked&&!override;
  const unlock=()=>{if(open)setOverride(true);};
  const relock=()=>setOverride(false);
  const changePreference=v=>{if(!['technical','manual','auto'].includes(v))return;setPreference(v);try{localStorage.setItem(key,v);}catch{}if(v==='technical'){tracker.current=null;setOpen(false);}};
  const enter=()=>{dismissed.current=false;setOverride(false);tracker.current={...(tracker.current||{}),opened:true};setOpen(true);};
  const exit=()=>{if(locked)return false;dismissed.current=motionLocked;setOverride(false);setOpen(false);return true;};
  useEffect(()=>{
    const was=tracker.current?.opened;
    const next=autoDrivingStep(tracker.current,state,ctx.now,preference==='auto',allowed&&!document.hidden);
    tracker.current=next;
    if(drivingExitAllowed(state,next,ctx.now,ctx.status)){dismissed.current=false;if(override)setOverride(false);if(!open)tracker.current={...next,opened:false};}
    if(next.opened&&!was&&!dismissed.current){setOverride(false);setOpen(true);}
    if(open&&state.kind==='stationary_off'&&next.stopped!=null&&ctx.now-next.stopped>=ENGINE_OFF_EXIT_MS)setOpen(false);
  },[state,ctx.now,preference,allowed,open,override]);
  useEffect(()=>{
    if(!open)return;
    document.activeElement?.blur?.();
    const native=window.LotoTNative;
    // Existing build 181 uses CSS landscape; native bridge is used when present.
    native?.setDrivingLandscape?.(true);
    return()=>native?.setDrivingLandscape?.(false);
  },[open]);
  const acc=useRef({speed:null,fuel:null,started:null,ended:null,hadMotion:false,last:null,source:null});
  const simulated=ctx.status==='demo'||ctx.dynamicAudiLab||ctx.recordedAudiReplay||ctx.vehicle?.source_type==='emulator'||ctx.vehicle?.source_type==='dataset_replay';
  const source=simulated?'simulation:'+String(ctx.connected?.address||ctx.demoScenario||'demo'):'vehicle:'+String(ctx.vehicle?.identity_verified?ctx.vehicle?.vin:ctx.connected?.address||'unknown');
  useEffect(()=>{
    const a=acc.current;
    if(a.source!==source){Object.assign(a,{speed:null,fuel:null,started:null,ended:null,hadMotion:false,last:null,source});}
    if(['idle','moving','creeping'].includes(state.kind)){
      if(a.started==null)a.started=ctx.now;
      a.ended=ctx.now;
      a.hadMotion ||= state.kind==='moving';
      a.speed=integrateSample(a.speed,state.speed);
      a.fuel=integrateSample(a.fuel,drivingSample(ctx.signals,94,['L/h','l/h'],ctx.now,300));
    }else{
      a.speed=integrateSample(a.speed,null);a.fuel=integrateSample(a.fuel,null);
      if(state.kind==='stationary_off'&&a.started!=null){
        if(a.hadMotion)a.last={km:a.speed.total,litres:a.fuel.covered>0?a.fuel.total:null,seconds:Math.max(0,(a.ended-a.started)/1000)};
        Object.assign(a,{speed:null,fuel:null,started:null,ended:null,hadMotion:false});
      }
    }
  },[state,ctx.now,ctx.signals,source]);
  const a=acc.current;
  const trip={km:a.speed?.covered?a.speed.total:null,litres:a.fuel?.covered?a.fuel.total:null,seconds:a.started!=null?Math.max(0,((a.ended??a.started)-a.started)/1000):null,last:a.last,simulated};
  return {preference,changePreference,open,enter,exit,locked,motionLocked,unlock,relock,state,trip};
}
