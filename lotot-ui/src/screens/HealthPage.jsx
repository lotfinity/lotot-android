import { BidiText } from '../i18n/BidiText.jsx';
import Icon from '../icons/Icon.jsx';
import { PageHeader } from '../components/Navigation.jsx';
import { SignalCard } from '../components/TelemetryWidgets.jsx';
import { ageLabel } from '../utils/signalUtils.js';
import { googleFaultSearchUrl } from '../healthScreen.js';
import { signalKey } from '../utils/signalUtils.js';
import { t } from '../i18n.js';

export function HealthPage({ ctx }) {
  const { alertSignals, diagnosticDtcs, diagnosticMil, diagnosticReportedCount, diagnosticScannedCount, diagnostics, faultScanBusy, favorites, healthCounts, healthTone, history, language, now, scanPresentation, scannerEnabled, signals, status, toggleFavorite, vehicle } = ctx;
  return (
<section className="app-page app-page-health">
            <PageHeader kicker={t('page.health.kicker')} title={t('page.health.title')}/>

            <section className="data-panel health-alert-panel">
              <header className="data-panel-header">
                <div><span>{t('page.health.active_kicker')}</span><h2>{t('page.health.active_title')}</h2></div>
                <strong>{alertSignals.length}</strong>
              </header>
              <div className="signal-grid health-alert-grid">
                {alertSignals.map((signal) => (
                  <SignalCard key={signalKey(signal)} signal={signal} favorite={favorites.includes(signalKey(signal))} onToggleFavorite={toggleFavorite} history={history} now={now}/>
                ))}
                {!alertSignals.length && (
                  <div className="empty-signals health-clear-state"><Icon name={signals.length && ['live','demo'].includes(status) ? 'health_stable' : 'obd_disconnected'}/><strong>{signals.length && ['live','demo'].includes(status) ? t('health.no_alerts') : t('health.waiting')}</strong><p>{signals.length && ['live','demo'].includes(status) ? t('health.no_alerts_detail') : t('health.connect')}</p></div>
                )}
              </div>
            </section>


            <section className={`health-status-strip is-${healthTone}`} aria-label={t('health.compact_title')}>
              <div className={`health-status-orb is-${healthTone}`} aria-hidden="true"><Icon name={healthCounts.critical ? 'health_critical' : healthCounts.warnings ? 'health_warning' : 'health_stable'}/></div>
              <div className="health-status-body">
                <strong>{t('health.compact_title')}</strong>
                <span>{healthCounts.critical || healthCounts.warnings ? t('health.compact_attention') : ['live','demo'].includes(status) ? t('health.compact_clear') : t('health.compact_no_data')}</span>
              </div>
              <div className="health-status-counts">
                <span className="is-critical"><b>{healthCounts.critical}</b><small>{t('health.critical')}</small></span>
                <span className="is-warning"><b>{healthCounts.warnings}</b><small>{t('health.follow')}</small></span>
              </div>
            </section>

            <p className="health-severity-legend">{t('health.severity_legend')}</p>

            <section className={`fault-scan-panel ${diagnosticMil ? 'has-mil' : ''}`}>
              <header className="fault-scan-header">
                <div><span>{t('faults.kicker')}</span><h2><Icon name="diagnostic_scan"/>{t('faults.title')}</h2></div>
                <button type="button" className={faultScanBusy ? 'is-scanning' : ''} onClick={() => window.LotoTNative?.scanFaults?.()} disabled={!scannerEnabled || faultScanBusy}>
                  <Icon name={faultScanBusy ? 'activity' : 'diagnostic_scan'}/><span>{faultScanBusy ? t('faults.scanning') : t('faults.scan')}</span>
                </button>
              </header>
              <div className={`ecu-scan-status is-${scanPresentation}`} role="status" aria-live="polite">
                <span className="ecu-scan-status-icon"><Icon name={faultScanBusy ? 'activity' : scanPresentation === 'ready' ? 'health_stable' : scanPresentation === 'error' ? 'health_warning' : scanPresentation === 'disconnected' ? 'obd_disconnected' : 'diagnostic_scan'}/></span>
                <div><strong>{t('faults.progress_' + (['scanning','ready','error','disconnected'].includes(scanPresentation) ? scanPresentation : 'idle'))}</strong>
                  <small>{scanPresentation === 'ready' && diagnostics?.scanned_at ? <>{t('faults.last_scan')} · <bdi dir="ltr">{ageLabel(Number(diagnostics.scanned_at), now)}</bdi></> : scanPresentation === 'scanning' ? t('faults.progress_scanning_detail') : scanPresentation === 'error' ? t('faults.progress_error_detail') : scanPresentation === 'disconnected' ? t('faults.progress_disconnected_detail') : t('faults.progress_idle_detail')}</small>
                </div>
                {scanPresentation === 'ready' && <span className="ecu-scan-status-codes" dir="ltr">{diagnosticScannedCount ?? 0} DTC</span>}
              </div>
              {faultScanBusy && <div className="ecu-scan-track" aria-hidden="true"><span/></div>}
              <div className="ecu-scan-facts">
                <span>{t('faults.mil')}: <b>{diagnosticMil === null ? '—' : diagnosticMil ? t('faults.on') : t('faults.off')}</b></span>
                <span>{t('faults.reported_short')}: <b>{diagnosticReportedCount === null ? '—' : diagnosticReportedCount}</b></span>
              </div>
              {diagnosticDtcs.length > 0 ? (
                <div className="fault-code-grid">
                  {diagnosticDtcs.map((dtc, index) => (
                    <article className="fault-code-card" key={`${dtc.code}-${dtc.status}-${index}`}>
                      <div className="fault-code-head"><code dir="ltr">{dtc.code}</code><span>{t(`faults.status_${dtc.status || 'confirmed'}`)}</span>                      {googleFaultSearchUrl(dtc.code, vehicle) && <a className="fault-search-icon" href={googleFaultSearchUrl(dtc.code, vehicle)} target="_self" rel="noopener noreferrer"
                          onClick={(event) => {
                            if (typeof window.LotoTNative?.googleFaultSearch === 'function') {
                              event.preventDefault();
                              window.LotoTNative.googleFaultSearch(String(dtc.code), String(vehicle?.manufacturer || ''), String(vehicle?.model || ''));
                            }
                          }} aria-label={t('faults.google_search') + ' ' + dtc.code}>
                          <span className="fault-search-icon-visual"><img className="google-search-brand" src="./brands/google.svg" alt="" aria-hidden="true"/></span>
                        </a>}</div>
                      <strong><BidiText>{dtc.description || t('faults.no_description')}</BidiText></strong>
                      {language !== 'en' && dtc.description_language === 'en' && <small className="definition-fallback">{t('faults.definition_en')}</small>}
                      {language === 'ar-DZ' && dtc.description_language === 'fr' && <small className="definition-fallback">{t('faults.definition_fr')}</small>}
                      <div className="fault-code-footer">
                        <small>{[t('faults.type_' + (dtc.type_code || dtc.code?.[0] || 'unknown'), {}, t('faults.type_unknown')), dtc.manufacturer && dtc.manufacturer !== 'GENERIC' ? dtc.manufacturer : null].filter(Boolean).join(' · ')}</small>

                      </div>
                    </article>
                  ))}
                </div>
              ) : (
                <div className="fault-scan-empty"><Icon name="dtc_fault"/><div><strong>{scanPresentation === 'ready' ? t('faults.none_found') : scanPresentation === 'error' ? t('faults.progress_error') : t('faults.scan_needed')}</strong><p>{scanPresentation === 'ready' ? t('faults.none_found_detail') : scanPresentation === 'error' ? t('faults.progress_error_detail') : scanPresentation === 'disconnected' ? t('faults.progress_disconnected_detail') : t('faults.scan_needed_detail')}</p></div></div>
              )}
            </section>



          </section>
  );
}
