// Use only fresh, standard ECU measurements. An online ECU alone does not prove ignition position.
export const MOTION_FRESH_MS=8000;
export const DRIVE_ENTRY_MS=1000, PARKED_EXIT_MS=10000, ENGINE_OFF_EXIT_MS=20000;
export function drivingPreference(value){return ['technical','manual','auto'].includes(value)?value:'auto';}
export function vehicleMoving(sample){return !!sample.speed&&sample.speed.value>0;}
export function drivingExitAllowed(sample,tracker,now,status){
  // Explicit loss of connection must not trap users on an unusable screen.
  // Never treat missing speed on a connected ECU as a verified stop.
  return !['live','demo'].includes(status)||(!vehicleMoving(sample)&&sample.speed?.value===0&&tracker?.parkedSince!=null&&now-tracker.parkedSince>=PARKED_EXIT_MS);
}
export function drivingSample(signals,pid,unit,now,max){
  const list=(signals||[]).filter(s=>s.source==='obd'&&!s.profile&&Number(s.pid)===pid&&(!s.validation||s.validation==='verified')&&s.availability!=='stale'&&unit.includes(s.unit)&&typeof s.value==='number'&&Number.isFinite(s.value)&&s.value>=0&&s.value<=max&&Number.isFinite(s.updated_at)&&s.updated_at<=now+1500&&now-s.updated_at<=MOTION_FRESH_MS);
  return list.sort((a,b)=>b.updated_at-a.updated_at)[0]||null;
}
export function vehicleOperatingState(status,signals,now){
  if(!['live','demo'].includes(status))return {kind:'unknown',rpm:null,speed:null};
  const rpm=drivingSample(signals,12,['rpm','/min','1/min','r/min'],now,10000);
  const speed=drivingSample(signals,13,['km/h'],now,350);
  const kind=!rpm||!speed||Math.abs(rpm.updated_at-speed.updated_at)>5000?'unknown':rpm.value===0&&speed.value===0?'stationary_off':rpm.value>0&&rpm.value<450?'starting':rpm.value>=450?(speed.value>=3?'moving':speed.value===0?'idle':'creeping'):'unknown';
  return {kind,rpm,speed};
}
export function autoDrivingStep(previous,sample,now,enabled,allowed){
  const p=previous||{since:null,last:null,count:0,opened:false};
  const moving=vehicleMoving(sample);
  const parked=sample.speed?.value===0;
  const parkedSince=parked?(p.parkedSince??now):null;
  const stopped=sample.kind==='stationary_off'?(p.stopped??now):null;
  const opened=stopped!=null&&now-stopped>=ENGINE_OFF_EXIT_MS?false:p.opened;
  if(!moving||!enabled||!allowed)
    return {...p,since:null,last:null,count:0,parkedSince,stopped,opened};
  // Any positive verified standard ECU speed counts, even when creeping or RPM is absent.
  // Require a second, newer speed measurement and a brief sustained interval.
  const stamp=sample.speed.updated_at;
  const since=p.since??now;
  const count=p.last!=null&&stamp<=p.last?p.count:(p.count||0)+1;
  return {...p,since,count,last:Math.max(p.last??stamp,stamp),parkedSince:null,stopped:null,
    opened:opened||(count>=2&&now-since>=DRIVE_ENTRY_MS)};
}
export function integrateSample(previous,sample,maxGap=8000){
  if(!sample)return {last:null,total:previous?.total||0,covered:previous?.covered||0};
  const p=previous||{last:null,total:0,covered:0};
  if(p.last&&sample.updated_at<=p.last.updated_at)return p;
  const dt=p.last?sample.updated_at-p.last.updated_at:0;
  return {last:sample,total:p.total+(dt>0&&dt<=maxGap?(p.last.value+sample.value)*.5*dt/3600000:0),covered:p.covered+(dt>0&&dt<=maxGap?dt:0)};
}
