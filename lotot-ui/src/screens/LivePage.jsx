import { SensorDetail, moduleLabel } from '../components/SensorDetail.jsx';
import { groupModules } from '../liveDetail.js';
import { ProfileCatalog } from '../components/ProfileCatalog.jsx';
import { TimePlot } from '../components/TimePlot.jsx';
import { useState, useEffect } from 'react';
import { liveSource, readingsForSource, liveSourceCounts } from '../liveSources.js';
import { CATEGORIES } from '../config/appConfig.js';
import Icon from '../icons/Icon.jsx';
import { Search as LucideSearch } from 'lucide-react';
import { PageHeader } from '../components/Navigation.jsx';
import { SignalCard } from '../components/TelemetryWidgets.jsx';
import { signalKey, signalLabel, formatValue, ageLabel, isNumericReading, categoryFor } from '../utils/signalUtils.js';
import { t } from '../i18n.js';

export function LivePage({ ctx, pinned }) {
  const { timedHistory, category, favorites, filteredSignals, history, now, query, setCategory, setQuery, signals, toggleFavorite, liveSourceFilter:source, setLiveSourceFilter:setSource } = ctx;
  const [view, setView] = useState(() => {const v=localStorage.getItem('lotot-live-view'); return ['compact','cards','graphs'].includes(v) ? v : 'compact';});
  const [workspace,setWorkspace] = useState('live');
  const [detailKey,setDetailKey]=useState(null);
  const [moduleFilter,setModuleFilter]=useState('all');
  const [selected,setSelected] = useState(()=>{try {const v=JSON.parse(localStorage.getItem('lotot-live-plots')||'[]');return Array.isArray(v)?v.filter(k=>typeof k==='string').slice(0,24):[];}catch{return [];}});
  const [picker,setPicker] = useState(false);
  const [duration,setDuration]=useState(60000);
  const counts=liveSourceCounts(signals);
  const scope=readingsForSource(signals,source);
  const modules=source==='enhanced'?groupModules(scope):[];
  const activeModule=modules.find(m=>m.id===moduleFilter);
  const moduleKeys=activeModule?new Set(activeModule.signals.map(signalKey)):null;
  const visible=readingsForSource(filteredSignals,source).filter(s=>!moduleKeys||moduleKeys.has(signalKey(s)));
  const detail=scope.find(s=>signalKey(s)===detailKey);
  useEffect(()=>{if(workspace==='detail'&&!detail){setWorkspace('live');setDetailKey(null);}},[workspace,detail]);
  const openDetail=s=>{setDetailKey(signalKey(s));setWorkspace('detail');};
  const scopeKeys=new Set(scope.map(signalKey));
  const selectedHere=selected.filter(k=>scopeKeys.has(k));
  const moduleScope=activeModule?activeModule.signals:scope;
  const moduleScopeKeys=moduleKeys||scopeKeys;
  const moduleSelected=selectedHere.filter(k=>moduleScopeKeys.has(k));
  const categoryCounts=moduleScope.reduce((out,s)=>{const c=categoryFor(s);out[c]=(out[c]||0)+1;return out;},{});
  const sourceLabel=v=>v==='standard'?'OBD-II':v==='enhanced'?t('ux.enhanced_sensors'):v==='phone'?t('ux.phone_data'):t('ux.source_unknown');
  const chooseSource=v=>{setSource(v);setCategory('all');setModuleFilter('all');setDetailKey(null);};
  const chooseView=v=>{setView(v);localStorage.setItem('lotot-live-view',v);};
  const togglePlot=k=>setSelected(old=>{const next=old.includes(k)?old.filter(x=>x!==k):old.filter(x=>scopeKeys.has(x)).length<6?[...old,k].slice(-24):old;localStorage.setItem('lotot-live-plots',JSON.stringify(next));return next;});
  const graphSignals=scope.filter(s=>(!moduleKeys||moduleKeys.has(signalKey(s)))&&selectedHere.includes(signalKey(s)) && !s.status_text && isNumericReading(s.value));
  const sourceName=s=>s.profile?(s.lid!=null?'PSA · '+Number(s.lid).toString(16).toUpperCase():s.profile==='EA288_CUWA_candidate'?'VAG · '+String(s.ecu_address||''):'Enhanced')+' · '+t('profile.candidate_value'):s.source==='obd'?'OBD-II':s.source==='motion'||s.source==='gps'?t('ux.phone_data'):t('ux.source_unknown');
  return (
<section className="app-page app-page-live">
            <PageHeader kicker={t('page.live.kicker')} title={t('page.live.title')} detail={t('page.live.detail', { count: signals.length })}/>
            {workspace==='detail'&&detail ? <SensorDetail key={detailKey} signal={detail} now={now} points={timedHistory[(liveSource(detail)==='phone'?'phone:':'ecu:')+signalKey(detail)]||[]} favorite={favorites.includes(detailKey)} onFavorite={toggleFavorite} onBack={()=>setWorkspace('live')} pinned={pinned}/> : workspace==='profiles' ? <ProfileCatalog ctx={ctx} onBack={()=>setWorkspace('live')}/> : <section className="data-panel">
              <button className="ux-row-button" type="button" onClick={()=>setWorkspace('profiles')}>{t('ux.ecu_profiles_modules')} <Icon name="chevron"/></button>
              <div className="ux-live-summary"><b>{sourceLabel(source)}</b><span>{visible.length}/{moduleScope.length}</span></div>
              <div className="ux-segments" role="group">{['compact','cards','graphs'].map(v=><button type="button" key={v} aria-pressed={view===v} onClick={()=>chooseView(v)}>{t('ux.'+v)}</button>)}</div>
              <div className="ux-segments ux-source-segments live-source-tabs" role="group">{['standard','enhanced','phone',...(counts.other||source==='other'?['other']:[])].map(v=><button type="button" key={v} aria-pressed={source===v} onClick={()=>chooseSource(v)}><span>{sourceLabel(v)}</span><b>{counts[v]}</b></button>)}</div>

              {source==='enhanced'&&modules.length>0&&<div className="live-module-filter"><label>{t('live.modules')}</label><div className="live-module-tabs">{[{id:'all',kind:'all',signals:scope},...modules].map(m=><button type="button" key={m.id} aria-pressed={m.id===(activeModule?.id||'all')} onClick={()=>{setModuleFilter(m.id);setCategory('all');}}><span>{m.id==='all'?t('category.all'):moduleLabel(m)}</span><small>{m.address||''} · {m.signals.length}</small></button>)}</div></div>}
              <label className="search-box">
                <LucideSearch aria-hidden="true"/>
                <input value={query} onChange={(event) => setQuery(event.target.value)} placeholder={t('explorer.search')} />
                {query && <button type="button" onClick={() => setQuery('')} aria-label={t('generic.clear')}><Icon name="close"/></button>}
              </label>

              <nav className="category-tabs" aria-label={t('explorer.categories')}>
                {CATEGORIES.map((item) => {
                  const count = item.id === 'all' ? moduleScope.length : item.id === 'favorites' ? favorites.filter((key) => moduleScopeKeys.has(key)).length : (categoryCounts[item.id] || 0);
                  if (!['all', 'favorites'].includes(item.id) && count === 0) return null;
                  return <button type="button" key={item.id} className={category === item.id ? 'is-active' : ''} onClick={() => setCategory(item.id)}><Icon name={item.icon}/><span>{t(item.labelKey)}</span><em>{count}</em></button>;
                })}
              </nav>

              {view==='graphs' ? <>
                <button type="button" className="ux-row-button" aria-expanded={picker} onClick={()=>setPicker(!picker)}>{t('ux.plot_select')} · {selectedHere.length}/6 <Icon name="chevron"/></button>
                {(picker||moduleSelected.length===0) && <div className="ux-plot-picker">{visible.filter(s=>isNumericReading(s.value)).map(s=><label key={signalKey(s)}><input type="checkbox" checked={selected.includes(signalKey(s))} disabled={selectedHere.length>=6&&!selected.includes(signalKey(s))} onChange={()=>togglePlot(signalKey(s))}/><span>{signalLabel(s)}</span></label>)}</div>}
                <div className="ux-segments" role="group" aria-label={t('ux.time_axis')}>{[30000,60000,300000].map(ms=><button key={ms} type="button" aria-pressed={duration===ms} onClick={()=>setDuration(ms)}>{ms===300000?'5 min':ms/1000+' s'}</button>)}</div>
                <small className="ux-graph-hint">{t('ux.time_axis')} · {t('ux.graph_max')}</small>
                {graphSignals.map(s=><article key={signalKey(s)} className="ux-graph"><div><button type="button" className="sensor-graph-open" onClick={()=>openDetail(s)}>{signalLabel(s)}</button><b dir="ltr">{formatValue(s.value)} {s.unit}</b></div><TimePlot points={timedHistory[(['motion','gps'].includes(s.source)?'phone:':'ecu:')+signalKey(s)]||[]} now={now} duration={duration} unit={s.unit}/><small>{sourceName(s)} · <bdi>{ageLabel(s.updated_at,now)}</bdi></small></article>)}
                {selectedHere.filter(k=>(!moduleKeys||moduleKeys.has(k))&&!graphSignals.some(s=>signalKey(s)===k)).map(k=><button className="ux-row-button" key={k} onClick={()=>togglePlot(k)}>{k} · {t('ux.unavailable')} ×</button>)}
                {!moduleSelected.length&&<p className="ux-graph-hint">{t('ux.graph_empty')}</p>}
              </> : <div className="live-module-groups">
                {(source==='enhanced'?groupModules(visible):[{id:'all',signals:visible}]).map(group=><section className="live-module-group" key={group.id}>{source==='enhanced'&&<h3>{moduleLabel(group)} <bdi>{group.address}</bdi><small>{group.signals.length}</small></h3>}<div className={view==='cards'?'signal-grid ux-card-grid':'ux-sensor-list'}>{group.signals.map(signal=>view==='cards'?<SignalCard key={signalKey(signal)} signal={signal} favorite={favorites.includes(signalKey(signal))} onToggleFavorite={toggleFavorite} history={history} now={now} onOpen={()=>openDetail(signal)}/>:<article className="ux-sensor-row" key={signalKey(signal)}><button type="button" className="ux-sensor-label sensor-detail-open" onClick={()=>openDetail(signal)}><strong>{signalLabel(signal)}</strong><small>{sourceName(signal)} · <bdi>{ageLabel(signal.updated_at,now)}</bdi>{signal.source==='obd'&&now-Number(signal.updated_at)>30000?' · '+t('ux.stale'):''}</small></button><b className="ux-sensor-value" dir="ltr">{formatValue(signal.value)} <small>{signal.unit}</small></b><button type="button" className={favorites.includes(signalKey(signal))?'is-favorite':''} aria-label={t(favorites.includes(signalKey(signal))?'explorer.remove_favorite':'explorer.add_favorite')} onClick={()=>toggleFavorite(signalKey(signal))}><Icon name="star"/></button></article>)}</div></section>)}
                {!visible.length&&<div className="empty-signals"><strong>{scope.length?t('explorer.none_match'):t('explorer.waiting')}</strong></div>}
              </div>}
            </section>}
          </section>
  );
}
