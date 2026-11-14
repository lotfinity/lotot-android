import { CriticalMetrics } from '../components/TelemetryWidgets.jsx';
import { DriveOverview } from '../components/OverviewWidgets.jsx';
import { HealthOverview } from '../components/OverviewWidgets.jsx';
import Icon from '../icons/Icon.jsx';
import { NavigationCue } from '../components/Navigation.jsx';
import { RECORDED_VEHICLES } from '../config/appConfig.js';
import { VehicleBrandMark } from '../components/Navigation.jsx';
import { t } from '../i18n.js';

export function OverviewPage({ ctx }) {
  const { connected, connectionAction, demoScenario, diagnosticReportedCount, healthIcon, historyOf, lastCapturedAt, lastDevice, liveAlerts, nativeAvailable, navigationGuide, now, overviewOpening, readings, setActiveTab, signals, state, status, valueOf } = ctx;
  return (
<section className="app-page app-page-overview">
            <section className={`connection-summary ${state.live ? 'is-live' : ''} ${state.lost ? 'is-lost' : ''}`} aria-label={t('nav.action.section')}>
              <div className="connection-actions">
                <button type="button" className={`connection-primary nav-interactive nav-route${navigationGuide ? ' is-discoverable' : ''}${overviewOpening ? ' nav-intro nav-intro-1' : ''}`} onClick={status === 'demo' ? () => setActiveTab('more') : connectionAction}
                  aria-label={status === 'demo' ? t('demo.manage_replay') : t('connection.connect_adapter')} disabled={!nativeAvailable}>
                  <span className="connection-icon">{status === 'demo' && demoScenario.startsWith('replay_')
                    ? <VehicleBrandMark manufacturer={RECORDED_VEHICLES.find((item) => item.id === demoScenario)?.brand} fallback="scenario_healthy"/>
                    : <Icon name={status === 'demo' ? 'scenario_healthy' : state.live || connected ? 'obd_connected' : 'obd_disconnected'}/>}</span>
                  <span className="connection-copy"><small>{status === 'demo' ? t('status.demo') : state.label}</small><strong>{status === 'demo' ? t('demo.manage_replay') : connected?.name || (state.lost ? lastDevice?.name || t('connection.lost') : t('connection.connect_adapter'))}</strong></span>
                  <NavigationCue compact/>
                </button>
                <button type="button" className={`connection-readings nav-interactive nav-route${navigationGuide ? ' is-discoverable' : ''}${overviewOpening ? ' nav-intro nav-intro-2' : ''}`} onClick={() => setActiveTab('live')}
                  aria-label={t('nav.action.view_readings')}>
                  <span className="connection-reading-value">{t('connection.live_signals', { count: signals.length })}</span>
                  <span className="connection-reading-label">{t('nav.action.view_readings')}</span>
                  <NavigationCue compact/>
                </button>
              </div>
            </section>

            <section className="overview-dashboard">
              <DriveOverview readings={readings} valueOf={valueOf} historyOf={historyOf}/>
              <HealthOverview alerts={liveAlerts} signals={signals} lastCapturedAt={lastCapturedAt} now={now}
                onOpen={() => setActiveTab('health')} discovery={navigationGuide} opening={overviewOpening}/>
            </section>

            <button type="button" className={`health-card compact-health nav-interactive nav-route${navigationGuide ? ' is-discoverable' : ''} ${liveAlerts.length ? 'has-alerts' : ''}${overviewOpening ? ' nav-intro nav-intro-4' : ''}`} onClick={() => setActiveTab('health')}
              aria-label={t('nav.action.view_faults')}>
              <span className="health-icon"><Icon name={healthIcon}/></span>
              <span className="health-link-copy"><strong>{liveAlerts.length ? t('health.review_alerts') : t('nav.action.view_faults')}</strong><small>{diagnosticReportedCount !== null ? t('nav.action.fault_count', { count: diagnosticReportedCount }) : t('health.review_alerts_detail')}</small></span>
              <NavigationCue label={t('nav.action.open')}/>
            </button>

            <CriticalMetrics readings={readings} valueOf={valueOf}/>
          </section>
  );
}
