import { useState } from 'react';
import Icon from '../icons/Icon.jsx';
import { MarkdownMessage } from '../components/MarkdownMessage.jsx';
import { RECORDED_VEHICLES } from '../config/appConfig.js';
import { SAMPLE_MS } from '../diagnosticCopilot.js';
import { VehicleBrandMark } from '../components/Navigation.jsx';
import { t } from '../i18n.js';

export function AiPage({ ctx }) {
  const { aiBusy, aiConnection, aiConnectionLabel, aiContextAvailable, aiHasConversation, aiHistorySaved, toggleAiHistory, clearAiHistory, aiMessages, aiQuestion, aiQuickPrompts, aiSession, aiSessionLabel, aiState, aiStreamingText, aiThreadRef, aiVehicleSignals, aiVehicleTitle, askLoToTiAi, beginCopilotSample, copilotSession, demoScenario, diagnosticReportedCount, diagnosticScannedCount, interpretCopilot, nativeAvailable, openConnection, setAiQuestion, setCopilotSession, startCopilot, vehicle } = ctx;
  const [confirmClear, setConfirmClear] = useState(false);
  return (
<section className="app-page app-page-ai">
            <section className="ai-page-shell">
              <header className="ai-page-header">
                <div className="ai-page-identity">
                  <span className="ai-page-orb"><Icon name="nav_ai"/></span>
                  <div><small>{t('ai.kicker')}</small><h1>LoToTi <span>AI</span></h1></div>
                </div>
                <button type="button" className={`ai-provider-pill is-${aiConnection}`} onClick={() => window.LotoTNative?.checkAiConnection?.()}
                  disabled={!nativeAvailable || aiConnection === 'checking'} aria-label={t('ai.check_connection')} title={t('ai.check_connection')}>
                  <i className={aiConnection === 'available' ? 'is-online' : ''}/>
                  <span role="status" aria-live="polite"><bdi>AI</bdi> · {aiConnectionLabel}</span>
                  <Icon name="refresh"/>
                </button>
              </header>

              {!aiState.configured && (
                <p className="ai-connection-help" role="status"><Icon name="health_warning"/>{t('ai.setup_needed')}</p>
              )}
              {aiState.configured && ['unavailable', 'offline'].includes(aiConnection) && (
                <p className="ai-connection-help" role="status"><Icon name="health_warning"/>{t('ai.connection_help')}</p>
              )}

              <section className={`ai-session-card is-${aiSession}`} aria-label={t('ai.session.section')}>
                <span className="ai-session-icon">{aiSession !== 'offline' && (vehicle?.manufacturer || (aiSession === 'demo' && demoScenario.startsWith('replay_')))
                    ? <VehicleBrandMark manufacturer={vehicle?.manufacturer || RECORDED_VEHICLES.find((item) => item.id === demoScenario)?.brand} fallback="obd_connected"/>
                    : <Icon name={aiSession === 'offline' ? 'obd_disconnected' : aiSession === 'demo' ? 'play' : 'obd_connected'}/>}</span>
                <div className="ai-session-copy">
                  <strong>{aiSessionLabel}</strong>
                  <p>{aiSession === 'offline' ? t('ai.session.none_detail') : aiVehicleTitle}</p>
                  {aiSession !== 'offline' && <small>{aiVehicleSignals.length} {t('ai.vehicle_readings')}{diagnosticScannedCount !== null ? ` · ${t('ai.dtc_current', { count: diagnosticScannedCount })}` : diagnosticReportedCount !== null ? ` · ${t('ai.dtc_reported', { count: diagnosticReportedCount })}` : ''}</small>}
                </div>
                {aiSession === 'offline' && <button type="button" className="ai-session-connect" onClick={openConnection} disabled={!nativeAvailable}>{t('ai.connect_obd')}<Icon name="chevron"/></button>}
              </section>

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
              {aiMessages.some((message) => message.restored) && <small className="ai-history-past">{t('chat.past_context')}</small>}
              {confirmClear && <div className="ai-history-confirm" role="group" aria-label={t('chat.confirm')}>
                <span>{t('chat.confirm')}</span>
                <button type="button" onClick={() => setConfirmClear(false)}>{t('chat.cancel')}</button>
                <button type="button" disabled={aiBusy} onClick={() => { if (aiBusy) return; clearAiHistory(); setConfirmClear(false); }}>{t('chat.delete')}</button>
              </div>}

              <div className={`ai-chat-thread ${aiHasConversation ? 'has-conversation' : 'is-empty'}`} ref={aiThreadRef} aria-label={t('ai.conversation')}>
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
                    <div className="ai-message-bubble">
                      <small>{message.meta || (message.role === 'user' ? t('ai.you') : 'LoToTi AI')}</small>
                      <MarkdownMessage text={message.text}/>
                    </div>
                  </article>
                ))}
                {aiBusy && (
                  <article className="ai-message is-assistant is-thinking">
                    <span className="ai-message-avatar"><Icon name="nav_ai"/></span>
                    <div className="ai-message-bubble"><small>LoToTi AI</small>
                      {aiStreamingText ? <MarkdownMessage text={aiStreamingText}/> : <div className="ai-thinking-dots"><i/><i/><i/></div>}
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

              <form className="ai-composer" onSubmit={(event) => { event.preventDefault(); askLoToTiAi(); }}>
                <textarea dir="auto" value={aiQuestion} onChange={(event) => setAiQuestion(event.target.value)}
                  onFocus={(event) => window.setTimeout(() => event.target.scrollIntoView({block: 'nearest', behavior: 'smooth'}), 180)}
                  placeholder={t('ai.placeholder')} rows="1" aria-label={t('ai.ask')}
                  onKeyDown={(event) => { if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) { event.preventDefault(); askLoToTiAi(); } }}/>
                <button type="submit" aria-label={t('ai.ask')} disabled={!nativeAvailable || !aiState.configured || !aiQuestion.trim() || aiBusy}><Icon name="send_up"/></button>
              </form>
              <footer className="ai-page-footer"><span>{aiContextAvailable ? t('ai.context_auto') : t('ai.no_vehicle_data')}</span></footer>
            </section>
          </section>
  );
}
