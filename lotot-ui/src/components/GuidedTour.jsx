import {useEffect,useLayoutEffect,useRef,useState} from 'react';
import {createPortal} from 'react-dom';
import {t} from '../i18n.js';
import {TOUR_STEPS,spotlightRect} from '../guidedTour.js';
import './guided-tour.css';
export default function GuidedTour({step,onStep,onClose}){
 const item=TOUR_STEPS[step],panel=useRef(null),[rect,setRect]=useState(null);
 useLayoutEffect(()=>{
  let frame=0;
  const update=()=>{
   const target=document.querySelector(item.target);
   setRect(spotlightRect(target?.getBoundingClientRect(),window.innerWidth,window.innerHeight));
  };
  const schedule=()=>{cancelAnimationFrame(frame);frame=requestAnimationFrame(update);};
  update();schedule();
  const mutations=new MutationObserver(schedule);const root=document.querySelector('.app-shell');if(root)mutations.observe(root,{childList:true,subtree:true});
  const observer=typeof ResizeObserver==='function'?new ResizeObserver(schedule):null;
  const target=document.querySelector(item.target);
  if(target)observer?.observe(target);
  window.addEventListener('resize',schedule);window.addEventListener('scroll',schedule,true);
  return()=>{cancelAnimationFrame(frame);mutations.disconnect();observer?.disconnect();window.removeEventListener('resize',schedule);window.removeEventListener('scroll',schedule,true);};
 },[item]);
 useEffect(()=>{
  panel.current?.focus();
  const onKey=e=>{
   if(e.key==='Escape'){e.preventDefault();onClose('skipped');return;}
   if(e.key!=='Tab')return;
   const buttons=[...panel.current?.querySelectorAll('button:not([disabled])')||[]];
   if(!buttons.length)return;
   const i=buttons.indexOf(document.activeElement);
   if(i===-1||(e.shiftKey&&i===0)||(!e.shiftKey&&i===buttons.length-1)){
    e.preventDefault();buttons[e.shiftKey?buttons.length-1:0].focus();
   }
  };
  document.addEventListener('keydown',onKey);return()=>document.removeEventListener('keydown',onKey);
 },[step,onClose]);
 return createPortal(<div className="guided-tour-overlay" data-tour-step={item.id}>
  {rect?<div className="guided-tour-hole" style={{left:rect.x,top:rect.y,width:rect.width,height:rect.height}}/>:<div className="guided-tour-shade"/>}
  <section ref={panel} tabIndex={-1} role="dialog" aria-modal="true" aria-labelledby="guided-tour-title" aria-describedby="guided-tour-body" className={'guided-tour-card '+(rect&&rect.y<window.innerHeight*.43?'guided-tour-lower':'guided-tour-upper')}>
   <header><small>{t('tour.kicker')} · {step+1}/{TOUR_STEPS.length}</small><button type="button" data-tour-action="skip" onClick={()=>onClose('skipped')}>{t('tour.skip')}</button></header>
   <div className="guided-tour-progress" aria-hidden="true">{TOUR_STEPS.map((s,i)=><i key={s.id} className={i<=step?'filled':''}/>)}</div>
   <h2 id="guided-tour-title">{t('tour.'+item.id+'.title')}</h2>
   <p id="guided-tour-body">{t('tour.'+item.id+'.body')}</p>
   <footer><button type="button" data-tour-action="back" disabled={step===0} onClick={()=>onStep(step-1)}>{t('tour.back')}</button><button type="button" data-tour-action="next" onClick={()=>step===TOUR_STEPS.length-1?onClose('done'):onStep(step+1)}>{t(step===TOUR_STEPS.length-1?'tour.done':'tour.next')}</button></footer>
  </section>
 </div>,document.body);
}
