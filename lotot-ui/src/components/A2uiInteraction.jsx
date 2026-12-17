import './A2uiInteraction.css';
import React, {useState,useEffect,useRef} from 'react';
import {MessageProcessor} from '@a2ui/web_core';
import {basicCatalog} from '@a2ui/web_core/catalogs/basic/v1';
import {A2uiSurface} from '@a2ui/react';
import {compileInteraction,validateAction} from '../a2uiSurface.js';

const canonical = v => Array.isArray(v) ? v.map(canonical) : v && typeof v==='object' ? Object.fromEntries(Object.keys(v).sort().map(k=>[k,canonical(v[k])])) : v;
export function verifySurface(run) {
  if (!run || !run.intent || !Array.isArray(run.messages)) throw Error('invalid surface');
  if (JSON.stringify(canonical(compileInteraction(run.intent,run.surfaceId)))!==JSON.stringify(canonical(run.messages))) throw Error('surface mismatch');
  return run.messages;
}
export default function A2uiInteraction({run,disabled,onSubmit}) {
  const used=useRef(false), latest=useRef({disabled,onSubmit});
  latest.current={disabled,onSubmit};
  const [state]=useState(()=>{
    let processor;
    try {
      processor=new MessageProcessor([basicCatalog], a=>{
        if(used.current||latest.current.disabled)return;
        let v;try{v=validateAction(a,run.intent,run.surfaceId)}catch{return;}
        used.current=true;
        const action={surfaceId:a.surfaceId,sourceComponentId:a.sourceComponentId,name:a.name,context:a.context};
        const report=v.type==='poll_permission'
          ? (v.decision==='allow'?'I approve this read-only measurement request, subject to native confirmation.':'I decline this measurement request.')
          : run.intent.question+' — '+run.intent.options[Number(v.optionId)]+(v.type==='symptom_form'?' · '+run.intent.severityLabel+': '+v.severity+'/10 · '+run.intent.warningLabel+': '+(v.warning?'✓':'✗'):'');
        latest.current.onSubmit(report,action);
      });
      const errors=processor.processMessagesWithErrors(verifySurface(run));
      if(errors.length)throw Error('invalid catalog');
      return {processor,surfaces:[...processor.model.surfacesMap.values()]};
    } catch {processor?.dispose();return {error:true};}
  });
  useEffect(()=>()=>state.processor?.dispose(),[state]);
  if(state.error)return <p role="status">{run?.intent?.question||''}</p>;
  return <div className="lototi-a2ui" data-a2ui-surface={run.surfaceId} data-intent={run.intent.type} aria-disabled={disabled?'true':'false'} inert={disabled&&run.intent.type!=='explanation'?'':undefined}>{state.surfaces.map(s=><A2uiSurface key={s.id} surface={s}/>)}</div>;
}
