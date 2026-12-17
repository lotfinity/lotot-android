import {KnowledgeReference} from '../components/KnowledgeReference.jsx';
import { BidiText } from '../i18n/BidiText.jsx';
import Icon from '../icons/Icon.jsx';
import { PageHeader } from '../components/Navigation.jsx';
import { SignalCard } from '../components/TelemetryWidgets.jsx';
import { ageLabel } from '../utils/signalUtils.js';
import { googleFaultSearchUrl, faultSummary } from '../healthScreen.js';
import {knowledgeForCode} from '../config/diagnosticKnowledge.js';
import {ReferenceDetails} from '../components/KnowledgeReference.jsx';
import '../styles/health-workspace.css';
import { signalKey } from '../utils/signalUtils.js';
import { t } from '../i18n.js';

export function HealthPage({ ctx }) {
  const { presentation, alertSignals, diagnosticDtcs, diagnosticMil, diagnosticReportedCount, diagnosticScannedCount, diagnostics, faultScanBusy, favorites, healthCounts, healthTone, history, language, now, scanPresentation, scannerEnabled, signals, status, toggleFavorite, vehicle } = ctx;
  const summary=faultSummary(diagnostics,diagnosticDtcs,presentation.assessable,alertSignals.length);
  const available=presentation.assessable;
  const moduleIcon=name=>/ABS|ESP/i.test(name)?'health_warning':/Engine/i.test(name)?'engine':/cluster/i.test(name)?'speed':'vehicle';
  const analyze=dtc=>{
    ctx.setActiveTab('ai');
    ctx.askLoToTiAi(t('health2.ai_prompt',{code:dtc.code,module:dtc.module||'OBD'}),{kind:'selected_fault_interpretation',fault:{code:dtc.code,module:dtc.module,ecu_part:dtc.ecu_part,status:dtc.status,status_byte:dtc.status_byte},scan_status:diagnostics?.scan_status,scanned_at:diagnostics?.scanned_at,coverage:diagnostics?.scan_services,request:'Explain existing evidence only, distinguish uncertainty, suggest safe checks. No new vehicle commands, scans, polling, or location sharing.'},null,false,false);
  };
  return (
<section className="app-page app-page-health">
            <PageHeader kicker={t('page.health.kicker')} title={t('page.health.title')}/>

            <section className={`fault-scan-panel ${diagnosticMil ? 'has-mil' : ''}`}>
              <header className="fault-scan-header">
                <div><span>{t('faults.kicker')}</span><h2><Icon name="diagnostic_scan"/>{t('faults.title')}</h2></div>
                <button type="button" className={faultScanBusy ? 'is-scanning' : ''} onClick={() => window.LotoTNative?.scanFaults?.()} disabled={!scannerEnabled || faultScanBusy}>
                  <Icon name={faultScanBusy ? 'activity' : 'diagnostic_scan'}/><span>{faultScanBusy ? t('faults.scanning') : t('faults.scan')}</span>
                </button>
              </header>
              <div className={`ecu-scan-status is-${scanPresentation}`} role="status" aria-live="polite">
                <span className="ecu-scan-status-icon"><Icon name={faultScanBusy ? 'activity' : scanPresentation === 'ready' ? 'health_stable' : scanPresentation === 'error' ? 'health_warning' : scanPresentation === 'disconnected' ? 'obd_disconnected' : 'diagnostic_scan'}/></span>
                <div><strong>{t('faults.progress_' + (['scanning','ready','error','incomplete','disconnected'].includes(scanPresentation) ? scanPresentation : 'idle'))}</strong>
                  <small>{scanPresentation === 'ready' && diagnostics?.scanned_at ? <>{t('faults.last_scan')} · <bdi dir="ltr">{ageLabel(Number(diagnostics.scanned_at), now)}</bdi></> : scanPresentation === 'scanning' ? t('faults.progress_scanning_detail') : scanPresentation === 'incomplete' ? t('faults.progress_incomplete_detail') : scanPresentation === 'error' ? t('faults.progress_error_detail') : scanPresentation === 'disconnected' ? t('faults.progress_disconnected_detail') : t('faults.progress_idle_detail')}</small>
                </div>
                {scanPresentation === 'ready' && <span className="ecu-scan-status-codes" dir="ltr">{diagnosticScannedCount ?? 0} DTC</span>}
              </div>
              {faultScanBusy && <div className="ecu-scan-track" aria-hidden="true"><span/></div>}
              <div className={'health2-summary'+(summary.attention?' attention':'')}>
                <div className="health2-head"><Icon name={summary.attention?'health_warning':available?'health_stable':'obd_disconnected'}/><div><strong>{summary.attention?t('health.watch'):available?t('health2.no_live_claim'):t('ux.no_vehicle_health')}</strong><small>{summary.completed?t('faults.progress_'+scanPresentation):t('faults.scan_needed')}</small></div></div>
                <div className="health2-metrics">
                  <div><b>{available&&summary.modules.length?summary.responded+'/'+summary.modules.length:'—'}</b><small>{t('health2.modules')}</small></div>
                  <div><b>{available?(summary.stored??'—'):'—'}</b><small>{t('health2.stored')}</small></div>
                  <div><b>{available?alertSignals.length:'—'}</b><small>{t('health2.live')}</small></div>
                </div>
                <div className="ecu-scan-facts"><span>{t('faults.mil')}: <b>{diagnosticMil===null?'—':diagnosticMil?t('faults.on'):t('faults.off')}</b></span><span>{t('health2.generic_reported')}: <b>{diagnosticReportedCount??'—'}</b></span></div>
              </div>
              {summary.modules.length>0&&<section className="health2-modules"><h3>{t('health2.modules')}</h3>
                {summary.modules.map((m,i)=><details key={m.module+'-'+i} className={'health2-module'+(m.received&&Number(m.count)>0?' attention':'')}>
                  <summary><Icon name={moduleIcon(m.module||'')}/><span><strong>{m.module}</strong><small>{t('faults.status_confirmed')}</small></span><b>{m.received===true&&m.count!=null?t('health2.fault_count',{count:m.count}):t('faults.module_unverified')}</b><Icon name="chevron"/></summary>
                  <div className="health2-module-detail"><small>{m.received===true?t('health2.module_response'):t('health2.module_missing')}</small>{diagnosticDtcs.filter(d=>d.module===m.module).map((d,j)=><div key={j}><code dir="ltr">{d.code}</code> · <bdi>{d.ecu_part}</bdi></div>)}</div>
                </details>)}
              </section>}
              {summary.generic.length>0&&<details className="health2-coverage"><summary>{t('health2.coverage')}</summary>{summary.generic.map((g,i)=><div key={i}><span>{t('faults.status_'+g.status,{},g.status)}</span><b>{g.received===true?t('health2.received'):t('health2.unavailable')}</b></div>)}</details>}
              {diagnosticDtcs.length > 0 ? (
                <div className="fault-code-grid health2-faults"><h3>{t('health2.stored')}</h3>
                  {diagnosticDtcs.map((dtc, index) => {const references=knowledgeForCode(dtc,vehicle);return (
                    <article className="fault-code-card" key={`${dtc.module || 'OBD'}-${dtc.code}-${dtc.status}-${index}`}>
                      <div className="fault-code-head"><code dir="ltr">{dtc.code}</code><span>{t(`faults.status_${dtc.status || 'confirmed'}`)}</span>                      {googleFaultSearchUrl(dtc.code, vehicle) && <a className="fault-search-icon" href={googleFaultSearchUrl(dtc.code, vehicle)} target="_self" rel="noopener noreferrer"
                          onClick={(event) => {
                            if (typeof window.LotoTNative?.googleFaultSearch === 'function') {
                              event.preventDefault();
                              window.LotoTNative.googleFaultSearch(String(dtc.code), String(vehicle?.manufacturer || ''), String(vehicle?.model || ''));
                            }
                          }} aria-label={t('faults.google_search') + ' ' + dtc.code}>
                          <span className="fault-search-icon-visual"><img className="google-search-brand" src="./brands/google.svg" alt="" aria-hidden="true"/></span>
                        </a>}</div>
                      <strong><BidiText>{dtc.description || (references[0]?references[0].description:t('faults.no_description'))}</BidiText></strong>
                      {references.length>0&&<details className="health2-reference"><summary>{t('knowledge.'+references[0].match)}</summary><ReferenceDetails items={references}/></details>}
                      <button className="health2-ai" type="button" disabled={!ctx.nativeAvailable||!ctx.aiState?.configured||ctx.aiBusy} onClick={()=>analyze(dtc)}><Icon name="sparkles"/><span>{t('health2.analyze')}</span><Icon name="chevron"/></button>
                      {dtc.module && <small>{dtc.module} · <bdi dir="ltr">{dtc.ecu_part}</bdi></small>}
                      {language !== 'en' && dtc.description_language === 'en' && <small className="definition-fallback">{t('faults.definition_en')}</small>}
                      {language === 'ar-DZ' && dtc.description_language === 'fr' && <small className="definition-fallback">{t('faults.definition_fr')}</small>}
                      <div className="fault-code-footer">
                        <small>{[t('faults.type_' + (dtc.type_code || dtc.code?.[0] || 'unknown'), {}, t('faults.type_unknown')), dtc.manufacturer && dtc.manufacturer !== 'GENERIC' ? dtc.manufacturer : null].filter(Boolean).join(' · ')}</small>

                      </div>
                    </article>
                  )})}
                </div>
              ) : (
                <div className="fault-scan-empty"><Icon name="dtc_fault"/><div><strong>{scanPresentation === 'ready' ? t('faults.none_found') : scanPresentation === 'incomplete' ? t('faults.progress_incomplete') : scanPresentation === 'error' ? t('faults.progress_error') : t('faults.scan_needed')}</strong><p>{scanPresentation === 'ready' ? t('faults.none_found_detail') : scanPresentation === 'incomplete' ? t('faults.progress_incomplete_detail') : scanPresentation === 'error' ? t('faults.progress_error_detail') : scanPresentation === 'disconnected' ? t('faults.progress_disconnected_detail') : t('faults.scan_needed_detail')}</p></div></div>
              )}
            </section>



            <details className="health2-library"><summary>{t('knowledge.title')}</summary><KnowledgeReference dtcs={diagnosticDtcs} vehicle={vehicle}/></details>
            <section className="data-panel health-alert-panel">
              <header className="data-panel-header">
                <div><span>{t('page.health.active_kicker')}</span><h2>{t('health2.live')}</h2></div>
                <strong>{alertSignals.length}</strong>
              </header>
              <div className="signal-grid health-alert-grid">
                {alertSignals.map((signal) => (
                  <SignalCard key={signalKey(signal)} signal={signal} favorite={favorites.includes(signalKey(signal))} onToggleFavorite={toggleFavorite} history={history} now={now}/>
                ))}
                {!alertSignals.length && (
                  <div className="empty-signals health-clear-state"><Icon name={presentation.assessable ? 'health_stable' : 'obd_disconnected'}/><strong>{presentation.assessable ? t('health2.no_live_alerts') : t('ux.no_vehicle_health')}</strong><p>{presentation.assessable ? t('ux.health_limited') : t('health.connect')}</p></div>
                )}
              </div>
            </section>


            <p className="health-severity-legend">{t('health.severity_legend')}</p>

          </section>
  );
}
