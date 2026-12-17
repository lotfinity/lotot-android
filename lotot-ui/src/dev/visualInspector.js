import './visualInspector.css';
import {inspectElement} from './inspectElement.js';
const existing=document.getElementById('lototi-dev-inspector');
existing?.remove();
const host=document.createElement('aside');
host.id='lototi-dev-inspector';
host.setAttribute('aria-label','Development visual inspector');
host.innerHTML=`
  <button type="button" class="ldi-toggle" aria-label="Inspect elements" aria-pressed="false">⌖ Inspect</button>
  <div class="ldi-outline" hidden><span></span></div>
  <section class="ldi-panel" hidden aria-label="Selected element">
    <header><strong>UI Inspector <small>DEV</small></strong><button type="button" data-action="close" aria-label="Close inspector">×</button></header>
    <div class="ldi-hint">Tap any app element to inspect it. App buttons are disabled while selecting.</div>
    <div class="ldi-summary" hidden><strong class="ldi-component"></strong><code class="ldi-selector"></code><small class="ldi-source"></small><small class="ldi-size"></small></div>
    <div class="ldi-actions" hidden><button type="button" data-action="parent">Parent ↑</button><button type="button" data-action="copy">Copy details</button><button type="button" data-action="details">Details ▾</button></div>
    <textarea class="ldi-report" aria-label="Element details" readonly hidden spellcheck="false"></textarea>
    <div class="ldi-feedback" role="status"></div>
  </section>`;
document.body.append(host);
const q=s=>host.querySelector(s);
const toggle=q('.ldi-toggle'),panel=q('.ldi-panel'),outline=q('.ldi-outline'),report=q('.ldi-report'),summary=q('.ldi-summary'),actions=q('.ldi-actions'),feedback=q('.ldi-feedback');
let active=false,selected=null,frame=0;
function reposition(){
  if(!active||!selected?.isConnected){outline.hidden=true;return;}
  const r=selected.getBoundingClientRect();
  outline.hidden=r.bottom<=0||r.top>=innerHeight||r.right<=0||r.left>=innerWidth;
  if(outline.hidden)return;
  Object.assign(outline.style,{left:r.left+'px',top:r.top+'px',width:r.width+'px',height:r.height+'px'});
  outline.firstElementChild.textContent=selected.localName+' · '+Math.round(r.width)+' × '+Math.round(r.height);
}
function select(el){
  if(!el||el===document.body||el===document.documentElement||host.contains(el))return;
  if(el instanceof SVGElement)el=el.closest('button,a,[role="button"]')||el.closest('svg')||el;
  selected=el;
  const data=inspectElement(el);
  summary.hidden=actions.hidden=false;
  q('.ldi-hint').textContent='Tap another element, or select its parent.';
  q('.ldi-component').textContent=data.components[0]?.name||data.element;
  q('.ldi-selector').textContent=data.selector;
  q('.ldi-source').textContent=data.elementSource||data.components.find(x=>x.source)?.source||'Source unavailable';
  q('.ldi-size').textContent=data.dimensions.width+' × '+data.dimensions.height+' CSS px';
  report.value=JSON.stringify(data,null,2);
  feedback.textContent='';
  reposition();
}
function setActive(value){
  active=value;toggle.setAttribute('aria-pressed',String(value));toggle.textContent=value?'× Inspecting':'⌖ Inspect';
  panel.hidden=!value;toggle.hidden=value;
  if(!value){selected=null;outline.hidden=true;summary.hidden=actions.hidden=report.hidden=true;feedback.textContent='';q('.ldi-hint').textContent='Tap any app element to inspect it. App buttons are disabled while selecting.';}
}
function intercept(e){
  if(!active||host.contains(e.target))return;
  e.stopImmediatePropagation();
  if(e.type==='click'){e.preventDefault();select(e.target);}
  else if(e.type==='contextmenu')e.preventDefault();
}
const events=['pointerdown','pointerup','click','dblclick','contextmenu'];
events.forEach(t=>window.addEventListener(t,intercept,true));
toggle.addEventListener('click',()=>setActive(true));
q('[data-action=close]').addEventListener('click',()=>setActive(false));
q('[data-action=parent]').addEventListener('click',()=>select(selected?.parentElement));
q('[data-action=details]').addEventListener('click',()=>{report.hidden=!report.hidden;});
q('[data-action=copy]').addEventListener('click',async()=>{
  if(!selected?.isConnected){feedback.textContent='Select the element again.';return;}
  report.value=JSON.stringify(inspectElement(selected),null,2);
  try{
    if(navigator.clipboard?.writeText){await navigator.clipboard.writeText(report.value);feedback.textContent='Copied to clipboard.';return;}
  }catch{}
  if(window.LotoTNative?.copyText){window.LotoTNative.copyText(report.value);feedback.textContent='Sent to Android clipboard.';return;}
  report.hidden=false;report.select();feedback.textContent='Select and copy the details manually.';
});
const update=()=>{cancelAnimationFrame(frame);frame=requestAnimationFrame(reposition);};
window.addEventListener('scroll',update,true);window.addEventListener('resize',update);
if(import.meta.hot)import.meta.hot.dispose(()=>{events.forEach(t=>window.removeEventListener(t,intercept,true));window.removeEventListener('scroll',update,true);window.removeEventListener('resize',update);cancelAnimationFrame(frame);host.remove();});
