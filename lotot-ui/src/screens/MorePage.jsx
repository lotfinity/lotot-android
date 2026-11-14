import { DEMO_SCENARIOS } from '../config/appConfig.js';
import Icon from '../icons/Icon.jsx';
import { PageHeader } from '../components/Navigation.jsx';
import { RECORDED_VEHICLES } from '../config/appConfig.js';
import { ServiceTile } from '../components/ServicesSheet.jsx';
import { VehicleBrandMark } from '../components/Navigation.jsx';
import { ageLabel } from '../utils/signalUtils.js';
import { demoScenarioName } from '../config/appConfig.js';
import { fontFamilyOption } from '../config/appConfig.js';
import { iconFamilyOption } from '../config/appConfig.js';
import { languageOption } from '../config/appConfig.js';
import { t } from '../i18n.js';

export function MorePage({ ctx }) {
  const { connected, connectionAction, demoCatalogTab, demoScenario, fontFamily, fontScale, gatewayDetail, iconFamily, languagePreference, lastDevice, nativeAvailable, now, reopenOnboarding, selectDemoScenario, services, setAppearanceOpen, setDemoCatalogTab, setServicesOpen, startSelectedDemo, state, status } = ctx;
  return (
<section className="app-page app-page-more">
            <PageHeader kicker={t('page.more.kicker')} title={t('page.more.title')} detail={t('page.more.detail')}/>
            <section className="builtins-panel">
              <header className="builtins-header"><div><span>{t('service.integrated')}</span><h2>{t('service.sources_cloud')}</h2></div><button type="button" onClick={() => setServicesOpen(true)}><Icon name="sliders"/><span>{t('generic.configure')}</span></button></header>
              <div className="service-grid">
                <ServiceTile icon="location" title={t('service.gps_position')} service={services.gps} detail={services.gps?.last_update ? ageLabel(services.gps.last_update, now) : services.gps?.permission_granted ? t('service.ready_location') : t('service.permission_required')} onClick={() => setServicesOpen(true)}/>
                <ServiceTile icon="phone" title={t('service.phone_sensors')} service={services.sensors} detail={services.sensors?.last_update ? ageLabel(services.sensors.last_update, now) : t('service.accelerometer')} onClick={() => setServicesOpen(true)}/>
                <ServiceTile icon="cloud" title={t('service.cloud_gateway')} kind="mqtt" service={services.mqtt} detail={gatewayDetail} onClick={() => setServicesOpen(true)}/>
              </div>
              <p className="builtins-note">{t('service.note')}</p>
            </section>

            <section className="demo-lab-panel">
              <header className="demo-lab-header">
                <div><span>{t('demo.kicker')}</span><h2>{t('demo.title')}</h2><p>{t('demo.detail')}</p></div>
                <span className={`demo-runtime-badge ${status === 'demo' ? 'is-running' : ''}`}><i/>{status === 'demo' ? t('demo.running') : t('demo.ready')}</span>
              </header>
              <div className="demo-mode-tabs" role="group" aria-label={t('demo.mode_title')}>
                <button type="button" className={demoCatalogTab === 'interactive' ? 'is-active' : ''} onClick={() => {setDemoCatalogTab('interactive');selectDemoScenario('healthy');}}>{t('demo.mode_interactive')}</button>
                <button type="button" className={demoCatalogTab === 'recorded' ? 'is-active' : ''} onClick={() => {setDemoCatalogTab('recorded');selectDemoScenario(RECORDED_VEHICLES[0].id);}}>{t('demo.mode_recorded')}</button>
              </div>
              {demoCatalogTab === 'recorded' ? (
                <>
                  <p className="demo-dataset-note">{t('demo.replay_caution')} <a href="https://github.com/AbouAbdallah-Lounis/OBD-Dataset" target="_blank" rel="noopener noreferrer">DieselOBD · CC BY 4.0</a></p>
                  <div className="demo-vehicle-grid">
                    {RECORDED_VEHICLES.map((item) => (
                      <button type="button" key={item.id} className={`demo-vehicle-option ${demoScenario === item.id ? 'is-active' : ''}`} onClick={() => selectDemoScenario(item.id)}>
                        <span><VehicleBrandMark manufacturer={item.brand}/></span>
                        <div><strong>{item.nameKey ? t(item.nameKey) : item.name}</strong><small dir="ltr">{item.codes}</small></div>
                        {demoScenario === item.id && <Icon name="check"/>}
                      </button>
                    ))}
                  </div>
                </>
              ) : (
                <div className="demo-scenario-grid">
                  {DEMO_SCENARIOS.map((item) => (
                    <button type="button" key={item.id} className={demoScenario === item.id ? 'is-active' : ''} onClick={() => selectDemoScenario(item.id)}>
                      <span><Icon name={item.icon}/></span>
                      <div><strong>{t(item.labelKey)}</strong><small>{t(item.detailKey)}</small></div>
                      {item.code && <code dir="ltr">{item.code}</code>}
                    </button>
                  ))}
                </div>
              )}
              <div className="demo-lab-footer">
                <div><small>{t('demo.selected')}</small><strong>{demoScenarioName(demoScenario)}</strong></div>
                <button type="button" onClick={startSelectedDemo} disabled={!nativeAvailable}><Icon name="play"/><span>{status === 'demo' ? t('demo.apply') : t('demo.start')}</span></button>
              </div>
            </section>

            <section className="appearance-panel">
              <header><div><span>{t('appearance.kicker')}</span><h2>{t('appearance.title')}</h2></div><button type="button" onClick={() => setAppearanceOpen(true)}><Icon name="sliders"/><span>{t('generic.configure')}</span></button></header>
              <button className="appearance-entry" type="button" onClick={() => setAppearanceOpen(true)}>
                <span className="appearance-entry-icon"><Icon name="nav_more"/></span>
                <span className="appearance-entry-copy"><small>{t('appearance.font_and_size')}</small><strong>{languageOption(languagePreference).labelKey ? t(languageOption(languagePreference).labelKey) : languageOption(languagePreference).label} · {t(fontFamilyOption(fontFamily).labelKey)} · {fontScale}% · {t(iconFamilyOption(iconFamily).labelKey)}</strong><em>{t('appearance.entry_detail')}</em></span>
                <Icon name="chevron"/>
              </button>
            </section>

            <section className="actions">
              <button className="primary" type="button" onClick={connectionAction} disabled={!nativeAvailable}><Icon name={status === 'lost' ? 'refresh' : (state.live || connected) ? 'obd_connected' : 'obd_disconnected'}/><span>{connected ? t('action.connection') : status === 'lost' && lastDevice ? t('action.reconnect') : t('action.connect')}</span></button>
              <button className="secondary" type="button" onClick={startSelectedDemo} disabled={!nativeAvailable}><Icon name="play"/><span>{t('action.demo')}</span></button>
              <button className="tools-button" type="button" onClick={reopenOnboarding}><Icon name="health_stable"/><span>{t('action.setup_privacy')}</span><Icon name="chevron"/></button>
              <button className="tools-button" type="button" onClick={() => window.LotoTNative?.openNativeTools?.()} disabled={!nativeAvailable}><Icon name="tool"/><span>{t('action.advanced_settings')}</span><Icon name="chevron"/></button>
            </section>

            <footer className="app-footer">{t('footer.copy')}</footer>
          </section>
  );
}
