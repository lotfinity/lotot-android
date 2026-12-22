import {useEffect,useRef,useState} from 'react';
import {Mic,LoaderCircle,X} from 'lucide-react';
import {t} from '../i18n.js';
import './voice.css';
window.lototiVoiceResult=result=>window.dispatchEvent(new CustomEvent('lototi:voice',{detail:result}));
export default function VoiceButton({language,hints,onResult,disabled=false}){
 const [state,set]=useState(''),id=useRef(''),callback=useRef(onResult),timer=useRef(null),server=useRef(false);
 callback.current=onResult;
 const native=window.LotoTNative;
 function clear(){clearTimeout(timer.current);id.current=''}
 function cancel(){const key=id.current;clear();if(key)native?.cancelVoice?.(key)}
 function limit(ms){clearTimeout(timer.current);timer.current=setTimeout(()=>{cancel();set('timeout')},ms)}
 useEffect(()=>{
  const listener=e=>{const r=e.detail;if(!id.current||r?.id!==id.current)return;
   if(r.state==='listening'||r.state==='processing'){set(r.state);limit(r.state==='listening'?16000:34000);return}
   clear();
   if(r.state==='result'&&r.text?.trim()){callback.current(r.text.trim());set('')}
   else set(r.state==='result'?'no_match':r.state);
  };
  window.addEventListener('lototi:voice',listener);
  return()=>{window.removeEventListener('lototi:voice',listener);cancel()};
 },[]);
 useEffect(()=>{if(disabled&&id.current){cancel();set('')}},[disabled]);
 const listening=state==='listening',working=state==='processing',active=working||listening||state==='pending';
 const press=()=>{
  if(listening&&server.current){native.finishServerVoice(id.current);set('processing');limit(34000);return}
  if(active){cancel();set('');return}
  const key='v'+Date.now()+'_'+Math.random().toString(36).slice(2,10);
  id.current=key;set('pending');limit(60000);
  server.current=!!native.startContextVoice&&state!=='unavailable';
  if(server.current)native.startContextVoice(key,language||'en',JSON.stringify(hints));
  else native.startVoice(key,language||'en');
 };
 const label=listening&&server.current?'finish':active?'cancel':state==='unavailable'?'retryNative':'start';
 return <span className="lototi-voice" data-phase={state}>
  <button type="button" className={'lototi-voice-button'+(listening?' is-listening':'')} disabled={disabled||!native?.startVoice&&!native?.startContextVoice} aria-label={t('voice.'+label)} title={t('voice.'+label)} onClick={press}>
   {listening?<span className="voice-wave" aria-hidden="true"><i/><i/><i/><i/><i/></span>:active?<LoaderCircle size={20} className="voice-spin"/>:<Mic size={18}/>}
  </button>
  {state&&state!=='pending'&&<small role="status" className="lototi-voice-status">{t('voice.'+(state==='unavailable'?'retryNative':state))}{listening&&server.current&&<button type="button" aria-label={t('voice.cancel')} onClick={()=>{cancel();set('')}}><X size={16}/></button>}</small>}
 </span>
}
