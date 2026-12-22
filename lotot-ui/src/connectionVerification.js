export function currentEcuObservations(status,signals=[],started=0,now=Date.now()){
  if(status!=='live'||!Number.isFinite(started)||started<=0)return [];
  return signals.filter(s=>s?.source==='obd'&&s.value!=null&&s.value!==''&&s.availability!=='stale'&&
    Number(s.updated_at)>=started&&Number(s.updated_at)<=now+2000&&now-Number(s.updated_at)<=15000);
}
