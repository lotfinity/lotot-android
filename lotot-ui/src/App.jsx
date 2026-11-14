import { AppearanceSheet } from './components/AppearanceSheet.jsx';
import { BottomNavigation } from './components/Navigation.jsx';
import { ConnectionSheet } from './components/ConnectionSheet.jsx';
import Icon from './icons/Icon.jsx';
import { IconFamilyProvider } from './icons/IconFamilyContext.jsx';
import { OnboardingFlow } from './components/OnboardingFlow.jsx';
import { ServicesSheet } from './components/ServicesSheet.jsx';
import { clampFontScale } from './config/appConfig.js';
import { normalizeIconFamily } from './icons/IconFamilyContext.jsx';
import { t } from './i18n.js';
import { useAppController } from './hooks/useAppController.js';
import { MorePage } from './screens/MorePage.jsx';
import { HealthPage } from './screens/HealthPage.jsx';
import { AiPage } from './screens/AiPage.jsx';
import { LivePage } from './screens/LivePage.jsx';
import { OverviewPage } from './screens/OverviewPage.jsx';

export function App() {
  const ctx = useAppController();
  const { activeTab, aiSession, appearanceOpen, bluetooth, changeLanguagePreference, connectDevice, connectionOpen, demoScenario, finishOnboarding, fontFamily, fontScale, iconFamily, initialOnboarding, languagePreference, medium, onboardingComplete, onboardingOpen, onboardingRequired, openConnection, services, servicesOpen, setActiveTab, setAppearanceOpen, setConnectionOpen, setFontFamily, setFontScale, setIconFamily, setMedium, setOnboardingOpen, setServicesOpen, setTheme, signals, state, status, theme } = ctx;
if (onboardingOpen || !onboardingComplete) {
    return <IconFamilyProvider family={iconFamily}><OnboardingFlow services={services} bluetooth={bluetooth} status={status} signals={signals} initialPermissionState={initialOnboarding} canClose={!onboardingRequired && onboardingComplete} onClose={() => setOnboardingOpen(false)} onComplete={finishOnboarding}/></IconFamilyProvider>;
  }

  return (
    <IconFamilyProvider family={iconFamily}>
    <main className={`app-shell${activeTab === 'ai' ? ' has-ai-page' : ''}`}>
      <header className="topbar">
        <div className="brand" aria-label="LoToTi">
          <img className="brand-app-icon" src="./app-icon.png" alt="" />
        </div>
        <button className={`status-pill nav-interactive ${state.live ? 'is-live' : ''} ${state.lost ? 'is-lost' : ''}`} type="button" onClick={status === 'demo' ? () => setActiveTab('more') : openConnection} aria-label={`${state.label} · ${status === 'demo' ? t('demo.manage_replay') : t('connection.choose')}`}><i/><span>{activeTab === 'ai' ? t('ai.session.header_' + (aiSession === 'demo' && demoScenario.startsWith('replay_') ? 'replay' : aiSession)) : state.label}</span><Icon name="chevron"/></button>
        <div className="topbar-actions">
          <button className="topbar-icon-button topbar-settings" type="button" onClick={() => setAppearanceOpen(true)} aria-label={t('appearance.title')} title={t('appearance.title')}><Icon name="sliders"/></button>
          <button className="topbar-icon-button theme-toggle" type="button" onClick={() => setTheme((current) => current === 'dark' ? 'light' : 'dark')} aria-label={theme === 'dark' ? t('theme.light') : t('theme.dark')} title={theme === 'dark' ? t('theme.light') : t('theme.dark')}><Icon name={theme === 'dark' ? 'sun' : 'moon'}/></button>
        </div>
      </header>

      <div className="page-stack" data-active-page={activeTab}>
        {activeTab === 'overview' && (
          <OverviewPage ctx={ctx}/>
        )}

        {activeTab === 'live' && (
          <LivePage ctx={ctx}/>
        )}

        {activeTab === 'ai' && (
          <AiPage ctx={ctx}/>
        )}

        {activeTab === 'health' && (
          <HealthPage ctx={ctx}/>
        )}

        {activeTab === 'more' && (
          <MorePage ctx={ctx}/>
        )}
      </div>

      <BottomNavigation active={activeTab} onChange={setActiveTab}/>

      <ConnectionSheet open={connectionOpen} onClose={() => setConnectionOpen(false)} bluetooth={bluetooth} medium={medium} setMedium={setMedium} onScan={(selectedMedium) => window.LotoTNative?.scanBluetooth?.(selectedMedium)} onConnect={connectDevice} onDisconnect={() => window.LotoTNative?.disconnectBluetooth?.()}/>
      <ServicesSheet open={servicesOpen} onClose={() => setServicesOpen(false)} services={services} signals={signals} onSave={(payload) => window.LotoTNative?.configureBuiltins?.(JSON.stringify(payload))} onRequestLocation={() => window.LotoTNative?.requestLocationPermission?.()} onPublishNow={() => window.LotoTNative?.publishMqttNow?.()}/>
      <AppearanceSheet open={appearanceOpen} onClose={() => setAppearanceOpen(false)} theme={theme} onThemeChange={setTheme} languagePreference={languagePreference} onLanguageChange={changeLanguagePreference} fontFamily={fontFamily} onFontFamilyChange={setFontFamily} fontScale={fontScale} onFontScaleChange={(value) => setFontScale(clampFontScale(value))} iconFamily={iconFamily} onIconFamilyChange={(value) => setIconFamily(normalizeIconFamily(value))}/>
    </main>
    </IconFamilyProvider>
  );
}
