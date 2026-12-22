import {aiHints} from '../voiceContext.js';
import VoiceButton from '../components/VoiceButton.jsx';
import {aiFailureKey} from '../aiConnection.js';
import {nearbyIntent} from '../nearbyIntent.js';
import {MapPin} from 'lucide-react';
import {MapButton} from './TripMap.jsx';
import {ChatLinks,ResultCards} from '../components/ChatExtras.jsx';
import {useEffect,useRef,useLayoutEffect} from 'react';
import {ToolEvidence} from '../components/ToolEvidence.jsx';
import A2uiInteraction from '../components/A2uiInteraction.jsx';
import {pollLabels} from '../a2uiSurface.js';
import { useState } from 'react';
import Icon from '../icons/Icon.jsx';
import { MarkdownMessage } from '../components/MarkdownMessage.jsx';
import { RECORDED_VEHICLES } from '../config/appConfig.js';
import { SAMPLE_MS } from '../diagnosticCopilot.js';
import { VehicleBrandMark } from '../components/Navigation.jsx';
import { t } from '../i18n.js';

export function AiPage({ ctx, showMap, openBusinessMap }) {
  const { presentation, state, aiBusy, aiConnection, aiConnectionLabel, aiContextAvailable, aiHasConversation, aiHistorySaved, toggleAiHistory, clearAiHistory, aiMessages, aiQuestion, aiQuickPrompts, aiSession, aiSessionLabel, aiState, aiStreamingText, aiThreadRef, aiVehicleSignals, aiVehicleTitle, askLoToTiAi, beginCopilotSample, copilotSession, demoScenario, diagnosticReportedCount, diagnosticScannedCount, interpretCopilot, nativeAvailable, openConnection, setAiQuestion, setCopilotSession, startCopilot, vehicle } = ctx;
  const [shareLocation,setShareLocation]=useState(false);
  const composerRef=useRef(null);
  useLayoutEffect(()=>{const el=composerRef.current;if(!el)return;el.style.height='0px';el.style.height=Math.min(112,Math.max(44,el.scrollHeight))+'px';},[aiQuestion]);
  const send=()=>{if(aiBusy||!nativeAvailable||!aiState.configured||!aiQuestion.trim())return;askLoToTiAi(null,null,null,!ctx.workshopMode&&(shareLocation||nearbyIntent(aiQuestion)));setShareLocation(false);};
  const [confirmClear, setConfirmClear] = useState(false);
  const [toolsOpen, setToolsOpen] = useState(false);
  const [deleting,setDeleting]=useState(-1);
  const [menu,setMenu]=useState(-1);
  const [away,setAway]=useState(false);
  const hold=useRef(null);
  const latest=()=>{const n=aiThreadRef.current;if(n){n.dataset.follow='on';n.scrollTop=n.scrollHeight;setAway(false);}};
  const cancelHold=()=>clearTimeout(hold.current);
  useEffect(()=>{
    const n=aiThreadRef.current;
    if(!n)return;
    const resize=new ResizeObserver(()=>{if(n.dataset.follow!=='off') latest();});
    resize.observe(n);
    return ()=>{resize.disconnect();cancelHold();};
  },[]);
  useEffect(()=>{setMenu(-1);if(aiBusy)setToolsOpen(false);},[aiMessages,aiBusy]);
  const retry=()=>{
    const q=aiMessages.findLast(m=>m.role==='user');
    if(!q)return;
    if(aiMessages.at(-1)?.toolEvents?.some(e=>e.phase==='completed'&&e.evidence)){
      askLoToTiAi('Retry interpretation of the saved results.',null,null,false,true);
    }else if(aiMessages.at(-1)?.role==='assistant'&&!aiMessages.at(-1)?.toolEvents?.some(e=>e.phase==='failed')){
      askLoToTiAi('Answer this again in a different way using existing evidence only. Do not run new tests or repeat actions. '+q.text);
    }else askLoToTiAi(q.text);
    setMenu(-1);
  };
  const [copied,setCopied]=useState(-1);
  const copyMessage=async (message,index)=>{
    try {
      if(window.LotoTNative?.copyText) window.LotoTNative.copyText(String(message));
      else await navigator.clipboard.writeText(String(message));
      setCopied(index);window.setTimeout(()=>setCopied(old=>old===index?-1:old),1500);
    } catch(_) {}
  };
  return (
<section className="app-page app-page-ai">
            <section className="ai-page-shell">
              <header className="ai-page-header">
                <div className="ai-page-identity">
                  <span className="ai-page-orb"><Icon name="nav_ai"/></span>
                  <div><h1>LoToTi <span>AI</span></h1></div>
                </div>
                <button type="button" className={`ai-provider-pill is-${aiConnection}`} onClick={() => window.LotoTNative?.checkAiConnection?.()}
                  disabled={!nativeAvailable || aiConnection === 'checking'} aria-label={t('ai.check_connection')} title={t('ai.check_connection')}>
                  <i className={aiConnection === 'available' ? 'is-online' : ''}/>
                  <span role="status" aria-live="polite"><bdi>AI</bdi> · {aiConnectionLabel}</span>
                  <Icon name="refresh"/>
                </button>
                {!ctx.workshopMode&&<MapButton onClick={showMap}/>}
                <button type="button" className="ai-tools-toggle" aria-expanded={toolsOpen}
                  aria-label={t('ux.ai_tools')} title={t('ux.ai_tools')}
                  onClick={() => {setDeleting(-1);setConfirmClear(false);setToolsOpen(!toolsOpen);}}><span aria-hidden="true">⋯</span></button>
              </header>
              <button type="button" className={'compact-ecu '+aiSession} disabled={!nativeAvailable||aiSession==='demo'} onClick={openConnection} aria-label={state.label+' · '+(aiSession==='offline'?t('ai.connect_obd'):aiVehicleTitle)}>
                <Icon name={aiSession==='offline'?'obd_disconnected':aiSession==='demo'?'play':'obd_connected'}/>
                <b>{aiSession==='live'?t('ai.ecu_online'):state.label}</b>
                <small>{aiSession==='offline'?t('ai.connect_obd'):aiVehicleTitle}{diagnosticScannedCount!=null?' · '+diagnosticScannedCount+' DTC':''}</small>
                {aiSession!=='demo'&&<Icon name="chevron"/>}
              </button>

              {!aiState.configured && (
                <p className="ai-connection-help" role="status"><Icon name="health_warning"/>{t('ai.setup_needed')}</p>
              )}
              {aiState.configured && ['unavailable', 'offline'].includes(aiConnection) && (
                <p className="ai-connection-help" role="status"><Icon name="health_warning"/>{t(aiFailureKey(aiState))}</p>
              )}

              {toolsOpen && <div className="ai-tools-drawer">
              <section className={`ai-session-card is-${aiSession}`} aria-label={t('ai.session.section')}>
                <span className="ai-session-icon">{aiSession !== 'offline' && (vehicle?.manufacturer || (aiSession === 'demo' && demoScenario.startsWith('replay_')))
                    ? <VehicleBrandMark manufacturer={vehicle?.manufacturer || RECORDED_VEHICLES.find((item) => item.id === demoScenario)?.brand} fallback="obd_connected"/>
                    : <Icon name={aiSession === 'offline' ? 'obd_disconnected' : aiSession === 'demo' ? 'play' : 'obd_connected'}/>}</span>
                <div className="ai-session-copy">
                  <strong>{state.label}</strong>
                  <p>{aiSession === 'offline' ? t('ai.session.none_detail') : aiVehicleTitle}</p>
                  {aiSession !== 'offline' && <small>{aiVehicleSignals.length} {t('ai.vehicle_readings')}{diagnosticScannedCount !== null ? ` · ${t('ai.dtc_current', { count: diagnosticScannedCount })}` : diagnosticReportedCount !== null ? ` · ${t('ai.dtc_reported', { count: diagnosticReportedCount })}` : ''}</small>}
                </div>
                {aiSession !== 'demo' && <button type="button" className="ai-session-connect" onClick={openConnection} disabled={!nativeAvailable} aria-label={t('connection.choose')}>{aiSession==='offline' ? t('ai.connect_obd') : null}<Icon name="chevron"/></button>}
              </section>

              <div className="thread-picker">{aiQuestion.trim()&&<small>Finish your draft before switching chats.</small>}
                <button disabled={aiBusy||!aiMessages.length||!!aiQuestion.trim()} onClick={()=>{ctx.switchThread();setToolsOpen(false);}}>＋ New chat</button>
                {ctx.threads.map((list,i)=><div key={i}><button disabled={aiBusy||!!aiQuestion.trim()} onClick={()=>{ctx.switchThread(i);setToolsOpen(false);requestAnimationFrame(latest);}}>
                  <small>{new Date(list[0].createdAt).toLocaleDateString()}</small> {list[0].text.slice(0,60)}</button>
                  {deleting===i?<><button onClick={()=>{ctx.deleteThread(i);setDeleting(-1);}}>Delete</button><button onClick={()=>setDeleting(-1)}>{t('chat.cancel')}</button></>:<button aria-label="Delete previous chat" onClick={()=>setDeleting(i)}>×</button>}</div>)}
                {ctx.saveError&&<small role="alert">Could not update local storage.</small>}
              </div>
              <section className={`copilot-panel ${copilotSession ? 'is-expanded' : ''}`} aria-label={t('copilot.title')}>
                <div className="copilot-panel-head">
                  <span className="copilot-panel-symbol"><Icon name="diagnostic_scan"/></span>
                  <div><strong>{t('copilot.title')}</strong><small>{t('copilot.subtitle')}</small></div>
                  {!copilotSession && <button type="button" onClick={startCopilot} disabled={aiSession==='offline' || !aiVehicleSignals.length}>{t('copilot.start')}</button>}
                  {copilotSession && <button type="button" className="copilot-reset" onClick={() => setCopilotSession(null)}>{t('copilot.close')}</button>}
                </div>
                {copilotSession && <div className="copilot-panel-body">
                  <div className="copilot-evidence-chips">
                    <span>{['recorded_or_synthetic_demo','software_emulator'].includes(copilotSession.source) ? t('copilot.demo') : t('copilot.live')}</span>
                    <span>{copilotSession.code ? <bdi dir="ltr">{copilotSession.code}</bdi> : t('copilot.no_codes')}</span>
                    <span>{copilotSession.scan_state==='ready' ? t('copilot.scanned') : t('copilot.scan_missing')}</span>
                  </div>
                  {copilotSession.measurement ? <p>{t('copilot.selected')}: <bdi dir="ltr">{copilotSession.measurement.label} ({copilotSession.measurement.mnemonic})</bdi></p> : <p>{t('copilot.missing')}</p>}
                  {copilotSession.status === 'awaiting_approval' && <div className="copilot-actions"><button type="button" onClick={beginCopilotSample}>{t('copilot.collect',{seconds:SAMPLE_MS/1000})}</button><small>{t('copilot.readonly')}</small></div>}
                  {copilotSession.status === 'sampling' && <div className="copilot-actions"><span role="status">{t('copilot.sampling',{count:copilotSession.samples.length})}</span><button type="button" onClick={() => setCopilotSession((current)=>({...current,status:'cancelled'}))}>{t('copilot.cancel')}</button></div>}
                  {copilotSession.result && <div className="copilot-results"><strong>{copilotSession.result.outcome==='sample_collected' ? t('copilot.collected',{count:copilotSession.result.count}) : t('copilot.insufficient')}</strong>{copilotSession.result.outcome==='sample_collected' && <small dir="ltr">min {copilotSession.result.min?.toFixed(2)} · max {copilotSession.result.max?.toFixed(2)} · avg {copilotSession.result.average?.toFixed(2)} {copilotSession.result.unit}</small>}</div>}
                  {copilotSession.status==='ready_to_interpret' && <button type="button" className="copilot-interpret" onClick={interpretCopilot} disabled={!nativeAvailable || !aiState.configured || aiBusy}>{t('copilot.interpret')}</button>}
                  {copilotSession.status==='interpreting' && <small role="status">{t('copilot.interpreting')}</small>}
                  {copilotSession.status==='completed' && <small>{t('copilot.completed')}</small>}
                  {['incomplete','disconnected','cancelled'].includes(copilotSession.status) && <small>{t('copilot.retry')}</small>}
                </div>}
              </section>

              <div className="ai-history-tools" aria-label={t('chat.privacy.heading')}>
                <label className="ai-history-toggle">
                  <input type="checkbox" checked={aiHistorySaved} onChange={(e) => { toggleAiHistory(e.target.checked); setConfirmClear(false); }}/>
                  <span>{t('chat.save.label')}</span>
                </label>
                <button type="button" onClick={() => setConfirmClear(true)} disabled={!aiMessages.length || aiBusy}>{t('chat.clear')}</button>
              </div>
              <small className="ai-history-hint">{aiHistorySaved ? t('chat.save.on_detail') : t('chat.save.off_detail')}</small>

              {confirmClear && <div className="ai-history-confirm" role="group" aria-label={t('chat.confirm')}>
                <span>{t('chat.confirm')}</span>
                <button type="button" onClick={() => setConfirmClear(false)}>{t('chat.cancel')}</button>
                <button type="button" disabled={aiBusy} onClick={() => { if (aiBusy) return; clearAiHistory(); setConfirmClear(false); }}>{t('chat.delete')}</button>
              </div>}

              </div>}
              {aiMessages.some((message) => message.restored) && <small className="ai-history-past">{t('chat.past_context')}</small>}
              <div className={`ai-chat-thread ${aiHasConversation ? 'has-conversation' : 'is-empty'}`} ref={aiThreadRef} onScroll={e=>{const n=e.currentTarget;const far=n.scrollHeight-n.scrollTop-n.clientHeight>64;n.dataset.follow=far?'off':'on';setAway(far);}} aria-label={t('ai.conversation')}>
                {!aiHasConversation && aiState.configured && (
                  <section className="ai-empty-state">
                    <div className="ai-empty-emblem"><Icon name="nav_ai"/></div>
                    <h2>{t('ai.empty.title')}</h2>
                    <p>{aiSession === 'offline' ? t('ai.empty.no_vehicle') : aiSession === 'demo' ? t('ai.empty.demo') : t('ai.empty.connected')}</p>
                    {aiSession !== 'offline' && !aiContextAvailable && <small className="ai-empty-notice">{t('ai.empty.waiting_data')}</small>}
                  </section>
                )}
                {aiMessages.map((message, index) => (
                  <article key={`${message.role}-${index}`} className={`ai-message is-${message.role}`}>
                    {message.role !== 'user' && <span className="ai-message-avatar"><Icon name={message.role === 'error' ? 'health_critical' : 'nav_ai'}/></span>}
                    <div className="ai-message-bubble" onContextMenu={e=>{if(!e.target.closest('button,a')){e.preventDefault();setMenu(index);}}}
                      onPointerDown={e=>{cancelHold();if(!e.target.closest('button,a,input'))hold.current=setTimeout(()=>setMenu(index),520);}}
                      onPointerUp={cancelHold} onPointerMove={e=>{if(Math.abs(e.movementX)+Math.abs(e.movementY)>4)cancelHold();}} onPointerCancel={cancelHold}>
                      {message.role!=='user'&&<small>{message.meta || 'LoToTi AI'}</small>}
                      <MarkdownMessage text={message.role==='assistant'?message.text.replace(/\[([^\]]+)\]\(https?:\/\/[^\s)]+\)/gi,'$1').replace(/https?:\/\/[^\s]+/gi,''):message.text}/>
                      {message.role==='assistant'&&<ChatLinks text={message.text} suppressMaps={message.toolEvents?.some(e=>e.tool==='search_nearby_places'&&e.phase==='completed'&&e.evidence?.places?.length)}/>}
                      <ResultCards openMap={openBusinessMap} events={message.toolEvents} ask={askLoToTiAi} latest={!aiBusy&&index===aiMessages.length-1}/>
                      <ToolEvidence events={message.toolEvents}/>
                      {message.pollEvidence && <section className="copilot-results" aria-label="Native measurement results">
                        <small>Source: {message.pollEvidence.source} · {message.pollEvidence.outcome.replaceAll('_',' ')}</small>
                        {message.pollEvidence.samples.map(s=><div key={s.id}><strong>{pollLabels[s.id]||s.id}</strong><small>{s.count>0?<> {s.count} fresh readings · min {s.min.toFixed(2)} · max {s.max.toFixed(2)} · avg {s.average.toFixed(2)} {s.unit}</>:'No new readings'}</small></div>)}
                      </section>}
                      {message.role === 'assistant' && message.interaction?.surfaceId && <A2uiInteraction key={message.interaction.surfaceId} run={message.interaction} disabled={!!message.restored || aiBusy || index !== aiMessages.length-1} onSubmit={(report,action)=>askLoToTiAi(report,null,action)}/>}
                      {message.role === 'assistant' && message.interaction?.type === 'choice' && typeof message.interaction.question === 'string' && Array.isArray(message.interaction.options) && message.interaction.options.length >= 2 && message.interaction.options.length <= 5 && message.interaction.options.every(option => typeof option === 'string' && option.length <= 100) && (
                        <div className="chat-choice-card">
                          <strong dir="auto">{message.interaction.question}</strong>
                          <div className="chat-choice-options">{message.interaction.options.map((option,i)=><button key={i} type="button" dir="auto" disabled={aiBusy || index !== aiMessages.length-1} onClick={()=>askLoToTiAi(`${message.interaction.question} — ${option}`)}>{option}</button>)}</div>
                        </div>
                      )}
                      <div className="message-actions">
                        {index===aiMessages.length-1&&message.role!=='user'&&!aiBusy&&<button onClick={retry}>{message.toolEvents?.some(e=>e.phase==='completed'&&e.evidence)?'↻ Retry interpretation':message.role==='error'||message.toolEvents?.some(e=>e.phase==='failed')?'↻ Retry':'↻ Regenerate'}</button>}
                        <button aria-label="Message actions" aria-expanded={menu===index} onClick={()=>setMenu(menu===index?-1:index)}>•••</button>
                        {menu===index&&<><button onClick={()=>copyMessage(message.text,index)}>{t(copied===index?'ux.copied':'ux.copy')}</button>
                        {message.role==='user'&&<button onClick={()=>{setAiQuestion(message.text);setMenu(-1);}}>Edit</button>}</>}
                      </div>
                    </div>
                  </article>
                ))}
                {aiBusy && (
                  <article className="ai-message is-assistant is-thinking">
                    <span className="ai-message-avatar"><Icon name="nav_ai"/></span>
                    <div className="ai-message-bubble"><small>LoToTi AI{!['awaiting_consent','sampling'].includes(aiState.status)&&<span className="reply-pulse" role="status" aria-label={t('voice.generating')}><i/><i/><i/></span>}</small>
                      <ResultCards openMap={openBusinessMap} events={aiState.activeTools} ask={askLoToTiAi} latest={false}/>
                      <ToolEvidence events={aiState.activeTools} active/>
                      {aiState.status==='sampling' ? <div role="status"><strong>Collecting approved measurements (30 s)</strong><p>Read-only ECU polling. Permission expires automatically.</p><button type="button" onClick={()=>window.LotoTNative?.cancelAiPoll?.()}>Cancel polling</button></div> : aiState.status==='awaiting_consent' ? <small>Confirm the measurement permission on this device.</small> : aiStreamingText ? <MarkdownMessage text={aiStreamingText}/> : <div>{t('voice.generating')}</div>}
                    </div>
                  </article>
                )}
              </div>

              {aiState.configured && !aiHasConversation && <section className="ai-actions" aria-label={t('ai.suggestions')}>
                <div className="ai-actions-caption"><Icon name="sparkles"/><span>{aiSession === 'offline' ? t('ai.suggestions.general') : t('ai.suggestions.contextual')}</span></div>
                <div className="ai-quick-prompts">
                  {aiQuickPrompts.map((item) => (
                    <button type="button" key={item.id} disabled={!nativeAvailable || !aiState.configured || aiBusy}
                      onClick={() => askLoToTiAi(item.code ? t(item.questionKey, { code: item.code }) : t(item.questionKey))}>
                      {item.code ? <bdi dir="ltr">{item.code}</bdi> : t(item.labelKey)}
                    </button>
                  ))}
                </div>
              </section>}

              <div className="jump-anchor">{away&&<button aria-label="Latest message" onClick={latest}>↓ Latest</button>}</div>
              <form className="ai-composer"  onSubmit={(event) => { event.preventDefault(); send(); }}>
                <textarea ref={composerRef} dir="auto" value={aiQuestion} onChange={(event) => setAiQuestion(event.target.value)}
                  onFocus={()=>{setToolsOpen(false);setMenu(-1);latest();}}
                  placeholder={t('ai.placeholder')} rows="1" aria-label={t('ai.ask')}
                  onKeyDown={(event) => { if (event.key === 'Enter' && !event.shiftKey && !event.isComposing && !event.nativeEvent?.isComposing && event.keyCode!==229) { event.preventDefault(); send(); } }}/>
                <div className="ai-composer-actions">
                <VoiceButton hints={aiHints(vehicle,aiMessages)} language={ctx.language} disabled={aiBusy} onResult={text=>setAiQuestion((aiQuestion.trim()?aiQuestion.trim()+" ":"")+text)}/>
                {!ctx.workshopMode&&<button type="button" className="ai-location-toggle" aria-label="Share GPS for next message" aria-pressed={shareLocation} title="Share GPS for next message" disabled={aiBusy} onClick={()=>setShareLocation(v=>!v)}><MapPin size={18}/></button>}
                {aiBusy&&!['sampling','awaiting_consent'].includes(aiState.status)?<button type="button" aria-label="Stop reply" onClick={ctx.stopReply}>■</button>:<button type="submit" aria-label={t('ai.ask')} disabled={!nativeAvailable || !aiState.configured || !aiQuestion.trim() || aiBusy}><Icon name="send_up"/></button>}
                </div>
              </form>
              <footer className="ai-page-footer"><span>{shareLocation?"GPS sharing requested · confirmation on send · ":""}{aiContextAvailable ? t('ai.context_auto') : t('ai.no_vehicle_data')}</span></footer>
            </section>
          </section>
  );
}
