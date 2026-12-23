import WorkshopApp from './screens/WorkshopApp.jsx';
export function App(){return window.LotoTNative?.isWorkshopProduct?.()===true?<WorkshopApp/>:<DriverApp/>;}
import GuidedTour from './components/GuidedTour.jsx';
import {TOUR_STEPS,readTourState,writeTourState,tourSafe,shouldOfferTour} from './guidedTour.js';
import SupportButton from './components/SupportButton.jsx';
import {useRef,useState,useEffect} from 'react';
import TripMap,{MapButton} from './screens/TripMap.jsx';
import {tr} from './tripLabels.js';
import { AppearanceSheet } from './components/AppearanceSheet.jsx';
import { BottomNavigation } from './components/Navigation.jsx';
import { ConnectionSheet } from './components/ConnectionSheet.jsx';
import Icon from './icons/Icon.jsx';
import { IconFamilyProvider } from './icons/IconFamilyContext.jsx';
import { OnboardingFlow } from './components/OnboardingFlow.jsx';
import { ServicesSheet } from './components/ServicesSheet.jsx';
import { clampFontScale } from './config/appConfig.js';
import { normalizeIconFamily } from './icons/IconFamilyContext.jsx';
import { t, watchLocalization } from './i18n.js';
import {watchVehicleAssets} from './config/remoteVehicleAssets.js';
import {applyAppearance,watchAppearance} from './config/remoteAppearance.js';
import { useAppController } from './hooks/useAppController.js';
import { MorePage } from './screens/MorePage.jsx';
import { HealthPage } from './screens/HealthPage.jsx';
import { AiPage } from './screens/AiPage.jsx';
import { LivePage } from './screens/LivePage.jsx';
import {useDrivingMode} from './hooks/useDrivingMode.js';
import {DrivingDashboard} from './screens/DrivingDashboard.jsx';
import StatisticsPage from './screens/StatisticsPage.jsx';
import {useDriveStatistics} from './hooks/useDriveStatistics.js';
import {useOverviewPins} from './hooks/useOverviewPins.js';
import './styles/statistics.css';
import {readPilot} from './pilotPreferences.js';
import { OverviewPage } from './screens/OverviewPage.jsx';

function DriverApp() {
  const [localizationRevision,setLocalizationRevision] = useState(0);
  useEffect(() => watchLocalization(() => setLocalizationRevision(x => x + 1)), []);
  const ctx = useAppController(localizationRevision);
  const [pilot,setPilot]=useState(readPilot);
  useEffect(()=>{const sync=()=>{if(!document.hidden)setPilot(readPilot());};document.addEventListener('visibilitychange',sync);window.addEventListener('focus',sync);return()=>{document.removeEventListener('visibilitychange',sync);window.removeEventListener('focus',sync);};},[]);
  const savePilot=p=>{try{if(window.LotoTNative?.setPilotPreferences?.(JSON.stringify(p))){setPilot(p);return true;}}catch{}return false;};
  ctx.pilot=pilot;
  const statistics=useDriveStatistics(ctx);
  const pinned=useOverviewPins();
  const [showStats,setShowStats]=useState(false);
  const [appearancePack,setAppearancePack]=useState(null);
  useEffect(()=>watchAppearance(setAppearancePack),[]);
  useEffect(()=>{applyAppearance(document.documentElement,appearancePack,ctx.theme)},[appearancePack,ctx.theme]);
  const [vehicleAssets,setVehicleAssets]=useState(null);
  useEffect(()=>watchVehicleAssets(setVehicleAssets),[]);
  useEffect(()=>{if(vehicleAssets)document.documentElement.dataset.vehicleAssetsRevision=vehicleAssets.revision;else delete document.documentElement.dataset.vehicleAssetsRevision;},[vehicleAssets]);
  const [mapping,setMapping]=useState(false);
  const [settingsSection,setSettingsSection]=useState('');
  const trip=useRef({});
  const [mapRequest,setMapRequest]=useState(null);
  useEffect(()=>{if(!mapping&&document.querySelector('.page-stack')?.dataset.activePage==='more')document.querySelector('.page-stack')?.scrollTo(0,0);},[settingsSection]);
  const showMap=(query)=>{setMapRequest(typeof query==='string'&&query.trim()?{query:query.trim()}:null);setMapping(true)};
  const openBusinessMap=(items,target,mode)=>{setMapRequest({items,target,mode});setMapping(true)};
  const { activeTab, aiSession, appearanceOpen, bluetooth, changeLanguagePreference, connectDevice, connectionOpen, demoScenario, finishOnboarding, fontFamily, fontScale, iconFamily, initialOnboarding, languagePreference, medium, onboardingComplete, onboardingOpen, onboardingRequired, openConnection, services, servicesOpen, setActiveTab, setAppearanceOpen, setConnectionOpen, setFontFamily, setFontScale, setIconFamily, setMedium, setOnboardingOpen, setServicesOpen, setTheme, signals, state, status, theme } = ctx;
  // Motion is a global foreground safety transition, independent of the current screen or sheet.
  const driving=useDrivingMode(ctx,true);
  const [tourPending,setTourPending]=useState(()=>shouldOfferTour(initialOnboarding.complete,readTourState(localStorage)));
  const [tourStep,setTourStep]=useState(0);
  const safeForTour=tourSafe(driving);
  const tourVisible=tourPending&&onboardingComplete&&!onboardingOpen&&safeForTour&&!connectionOpen&&!appearanceOpen&&!servicesOpen;
  const startTour=()=>{writeTourState(localStorage,'pending');setTourStep(0);setTourPending(true);};
  const closeTour=useRef(null);
  if(!closeTour.current)closeTour.current=result=>{writeTourState(localStorage,result);setTourPending(false);setActiveTab('overview');};
  useEffect(()=>{if(tourPending)writeTourState(localStorage,'pending');},[tourPending]);
  useEffect(()=>{
    if(!tourVisible)return;
    setMapping(false);setShowStats(false);setSettingsSection('');setActiveTab(TOUR_STEPS[tourStep].tab);
  },[tourVisible,tourStep]);

  const leaveDriving=tab=>{if(!driving.exit())return;if(tab){setMapping(false);setActiveTab(tab);}};
  const drivingOverlay=driving.open&&<DrivingDashboard ctx={ctx} mode={driving} onExit={leaveDriving} mapSession={trip.current} onMap={(query)=>{if(driving.exit())showMap(query);}}/>;
  useEffect(()=>{
    if(!tourVisible&&!driving.open&&!mapping&&!showStats&&!(activeTab==='more'&&settingsSection))return;
    const back=()=>{if(tourVisible){closeTour.current('skipped');return;}if(driving.open){driving.exit();return;}if(appearanceOpen)setAppearanceOpen(false);else if(servicesOpen)setServicesOpen(false);else if(connectionOpen)setConnectionOpen(false);else if(mapping)setMapping(false);else if(showStats)setShowStats(false);else setSettingsSection('');};
    window.lototiMapBack=back;
    return()=>{if(window.lototiMapBack===back)delete window.lototiMapBack;};
  },[tourVisible,driving.open,driving.locked,mapping,servicesOpen,connectionOpen,appearanceOpen,activeTab,settingsSection,showStats]);
  useEffect(()=>{if(driving.open||window.matchMedia('(prefers-reduced-motion: reduce)').matches)return;const el=document.querySelector('.page-stack');el?.animate?.([{opacity:.45,transform:'translateY(7px) scale(.992)'},{opacity:1,transform:'none'}],{duration:220,easing:'cubic-bezier(.2,.8,.2,1)'});},[activeTab,mapping,driving.open,showStats]);
  if (onboardingOpen || !onboardingComplete) {
    return <IconFamilyProvider family={iconFamily}><div inert={driving.open?'':undefined} aria-hidden={driving.open||undefined}><OnboardingFlow pilot={pilot} savePilot={savePilot} services={services} bluetooth={bluetooth} status={status} signals={signals} initialPermissionState={initialOnboarding} canClose={!onboardingRequired && onboardingComplete} onClose={() => setOnboardingOpen(false)} onComplete={finishOnboarding}/></div>{drivingOverlay}<SupportButton language={ctx.language} locked={driving.locked}/></IconFamilyProvider>;
  }

  return (
    <IconFamilyProvider family={iconFamily}>
    <main inert={driving.open||tourVisible?'':undefined} aria-hidden={driving.open||tourVisible||undefined} className={`app-shell${!mapping && activeTab === 'ai' ? ' has-ai-page' : ''}`}>
      {(mapping || activeTab !== 'ai') && <header className="topbar">
        {mapping?<button className="map-back" aria-label={tr('back')} onClick={()=>setMapping(false)}>‹ {tr('map')}</button>:<div className="brand"  aria-label="LoToTi">
          <img className="brand-app-icon" src="./app-icon.png" alt="" />
        </div>}
        <button data-tour="connect" className={`status-pill nav-interactive ${state.live ? 'is-live' : ''} ${state.lost ? 'is-lost' : ''} state-${state.kind}`} type="button" onClick={status === 'demo' ? () => {setMapping(false);setActiveTab('more')} : openConnection} aria-label={`${state.label} · ${status === 'demo' ? t('demo.manage_replay') : t('connection.choose')}`}><i/><span>{state.label}</span><Icon name="chevron"/></button>
        <div className="topbar-actions">
          {!mapping&&activeTab==='live'&&driving.preference!=='technical'&&<button type="button" className="map-shortcut" aria-label={t('driving.title')} onClick={driving.enter}><Icon name="speed"/></button>}
          <MapButton onClick={()=>mapping?setMapping(false):showMap()}/>
        </div>
      </header>}

      {ctx.dynamicAudiLab && <div role="status" style={{flex:"0 0 auto",padding:"6px 9px",fontSize:"12px",border:"1px solid var(--line)",borderRadius:"8px",color:"var(--accent)"}}>AUDI DYNAMIC LAB · simulated vehicle</div>}
      {ctx.recordedAudiReplay && <div role="status" style={{flex:"0 0 auto",padding:"6px 9px",fontSize:"12px",border:"1px solid var(--line)",borderRadius:"8px",color:"var(--accent)"}}>RECORDED AUDI REPLAY · not a live car</div>}
      <div className="page-stack" data-active-page={mapping?'map':activeTab}>
        {mapping?<TripMap ctx={ctx} session={trip.current} launch={mapRequest} onDraft={text=>{if(ctx.aiBusy||ctx.aiQuestion.trim())return;ctx.setAiQuestion(text);setMapping(false);setActiveTab("ai")}}/>:<>
        {activeTab === 'overview' && (
          showStats?<StatisticsPage stats={statistics} now={ctx.now} onBack={()=>setShowStats(false)}/>:<OverviewPage savePilot={savePilot} ctx={ctx} vehicleAssets={vehicleAssets} driving={driving} showMap={showMap} onStats={()=>setShowStats(true)} stats={statistics} pinned={pinned}/>
        )}

        {activeTab === 'live' && (
          <LivePage ctx={ctx} pinned={pinned}/>
        )}

        {activeTab === 'ai' && (
          <AiPage ctx={ctx} showMap={showMap} openBusinessMap={openBusinessMap}/>
        )}

        {activeTab === 'health' && (
          <HealthPage ctx={ctx}/>
        )}

        {activeTab === 'more' && (
          <MorePage ctx={ctx} driving={driving} vehicleAssets={vehicleAssets} section={settingsSection} setSection={setSettingsSection} onTour={startTour}/>
        )}
      </>}</div>

      <BottomNavigation active={activeTab} onChange={tab=>{setShowStats(false);setMapping(false);setSettingsSection('');setActiveTab(tab)}}/>

      <ConnectionSheet open={connectionOpen} onClose={() => setConnectionOpen(false)} bluetooth={bluetooth} medium={medium} setMedium={setMedium} onScan={(selectedMedium) => window.LotoTNative?.scanBluetooth?.(selectedMedium)} onConnect={connectDevice} onDisconnect={() => window.LotoTNative?.disconnectBluetooth?.()}/>
      <ServicesSheet open={servicesOpen} onClose={() => setServicesOpen(false)} services={services} signals={signals} onSave={(payload) => window.LotoTNative?.configureBuiltins?.(JSON.stringify(payload))} onRequestLocation={() => window.LotoTNative?.requestLocationPermission?.()} onPublishNow={() => window.LotoTNative?.publishMqttNow?.()}/>
      <AppearanceSheet open={appearanceOpen} onClose={() => setAppearanceOpen(false)} theme={theme} onThemeChange={setTheme} languagePreference={languagePreference} onLanguageChange={changeLanguagePreference} fontFamily={fontFamily} onFontFamilyChange={setFontFamily} fontScale={fontScale} onFontScaleChange={(value) => setFontScale(clampFontScale(value))} iconFamily={iconFamily} onIconFamilyChange={(value) => setIconFamily(normalizeIconFamily(value))}/>
    </main>
    {drivingOverlay}
    <SupportButton language={ctx.language} locked={driving.locked || activeTab === 'ai'} tourActive={tourVisible}/>
    {tourVisible&&<GuidedTour step={tourStep} onStep={setTourStep} onClose={closeTour.current}/>}
    </IconFamilyProvider>
  );
}
