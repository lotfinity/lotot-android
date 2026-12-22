import {mapHints,cachePlaces,destination,compareDraft} from '../voiceContext.js';
import VoiceButton from '../components/VoiceButton.jsx';
import {fleetAnchor,nearbyTow,kmBetween} from '../towDemo.js';
import TripFuel from '../components/TripFuel.jsx';
import {useEffect,useRef,useState} from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import {Map as MapIcon,Search,ArrowUpDown,LocateFixed,Home,Briefcase,ArrowRight,Clock,ChevronDown,ChevronUp,X,Truck,Phone,MapPin,UserRound,Star,MessageCircle} from 'lucide-react';
import {currentPosition,valid,places,routeUrl,parseRoute,request} from '../trip.js';
import {tr} from '../tripLabels.js';
import '../styles/trip.css';

export function MapButton({onClick}){
 return <button data-tour="maps" className="map-shortcut" aria-label={tr('map')} onClick={onClick}><MapIcon size={22}/></button>
}
const storageKey='lototi.map.saved';
function getSaved(){
 try{return Object.fromEntries(Object.entries(JSON.parse(localStorage.getItem(storageKey)||'{}')).filter(([k,v])=>['home','work'].includes(k)&&valid(v?.point)&&typeof v.name==='string'))}catch{return {}}
}
const marker=(at,type)=>L.marker(at,{interactive:false,icon:L.divIcon({className:'trip-pin '+type,iconSize:[22,22],iconAnchor:[11,11]})});
export default function TripMap({ctx,session,onDraft,launch}){
 const host=useRef(),map=useRef(),tiles=useRef(),pick=useRef(),pending=useRef(),drag=useRef(),input=useRef();
 const [a,setA]=useState(launch&&!launch.query?null:session.a),[b,setB]=useState(launch?.target?{name:launch.target.name,point:launch.target.point}:launch&&!launch.query?null:session.b),[route,setRoute]=useState(launch&&!launch.query?null:session.route);
 const [layerMode,setLayerMode]=useState(launch&&!launch.query?'business':'normal'),[selected,setSelected]=useState(launch?.target||null);
 const [autoRoute,setAutoRoute]=useState(launch?.mode==='route'),[demoContact,setDemoContact]=useState(null);
 const [small,collapse]=useState(false),[field,setField]=useState('to'),[query,setQuery]=useState(launch?.query||''),[editing,edit]=useState(!!launch?.query);
 const [results,setResults]=useState([]),[msg,notify]=useState(''),[bad,setBad]=useState(false),[saved,setSaved]=useState(getSaved);
 const [follow,setFollow]=useState(!launch||!!launch.query),[clock,tick]=useState(Date.now);
 const gps=ctx.services.gps;
 const fix=currentPosition(gps,Math.max(clock,Date.now()));
 const recent=session.recent||[];
 const businesses=launch?.items||[];
 const anchor=useRef(null);
 anchor.current=fleetAnchor(anchor.current,fix);
 const tow=layerMode==='tow'?nearbyTow(fix,clock,20,anchor.current):[];
 const displayName=item=>ctx.language?.startsWith('ar')&&item.nameAr?item.nameAr:item.name;
 const displayed=layerMode==='business'?businesses:layerMode==='tow'?tow:[];
 const lastFleetAnchor=useRef(anchor.current);
 useEffect(()=>{if(layerMode==='tow'&&lastFleetAnchor.current!==anchor.current){pending.current?.abort();pending.current=null;setSelected(null);setB(null);setRoute(null);setAutoRoute(false);setDemoContact(null);if(fix)map.current?.setView(fix,13,{animate:false});}lastFleetAnchor.current=anchor.current;},[anchor.current,layerMode]);
 const chosen=displayed.find(x=>x.id===selected?.id);
 const distance=chosen&&fix?kmBetween(fix,chosen.point):null;
 function showLayer(mode){
  reset();setLayerMode(mode);setSelected(null);setDemoContact(null);setFollow(false);setRoute(null);setB(null);setAutoRoute(false);edit(false);collapse(false);
  if(mode==='tow'&&fix)map.current.setView(fix,13,{animate:false});
  else if(mode==='normal'&&fix){setFollow(true);map.current.setView(fix,14,{animate:false});}
 }
 function chooseItem(item){reset();setRoute(null);setB(null);setAutoRoute(false);setSelected(item);setDemoContact(null);setFollow(false);collapse(false);map.current.setView(item.point,15,{animate:false});}
 function navigateItem(item){
  if(!fix){ctx.setServicesOpen(true);return;}
  reset();setFollow(false);setA({name:tr('here'),point:fix,gps:true});setB({name:item.name,point:[...item.point]});setRoute(null);setAutoRoute(true);edit(false);
 }

 const reset=()=>{pending.current?.abort();pending.current=null;notify('');setResults([]);setQuery('');};
 function select(place,direction=field){
  map.current.stop();
  reset();edit(false);collapse(false);setRoute(null);setFollow(false);
  if(direction==='from'){setA(place);setField('to');}
  else {setB(place);setField(a?'to':'from');session.recent=[place,...recent.filter(p=>p.name!==place.name)].slice(0,5);}
  if(place)map.current.setView(place.point,14,{animate:false});
 }
 pick.current=({latlng:{lat,lng}})=>{if(layerMode==='normal'&&valid([lat,lng]))select({point:[lat,lng],name:tr('pin')+' '+lat.toFixed(4)+', '+lng.toFixed(4)})};
 useEffect(()=>{
  const m=map.current=L.map(host.current,{zoomControl:false,attributionControl:false,worldCopyJump:true}).setView(launch?.target?.point||fix||b?.point||(!a?.gps&&a?.point)||[0,0],fix||b||(!a?.gps&&a)?14:2);
  tiles.current=L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,keepBuffer:1,updateWhenIdle:true}).on('tileerror',()=>setBad(true)).on('tileload',()=>setBad(false)).addTo(m);
  m.on('click',e=>pick.current(e));
  if(launch?.mode==='all'&&businesses.length)m.fitBounds(L.latLngBounds(businesses.map(x=>x.point)),{padding:[35,35],maxZoom:15});
  const ro=new ResizeObserver(()=>m.invalidateSize({pan:false}));ro.observe(host.current);
  const timer=setInterval(()=>tick(Date.now()),3000);
  return ()=>{clearInterval(timer);pending.current?.abort();ro.disconnect();m.remove()};
 },[]);
 useEffect(()=>{Object.assign(session,{a,b,route})},[a,b,route]);
 useEffect(()=>{
  if(!fix){if(a?.gps){setA(null);setRoute(null);pending.current?.abort();pending.current=null;}return;}
  if(a?.gps&&a.point.join()!==fix.join()){pending.current?.abort();pending.current=null;setRoute(null);notify('');}
  if(follow&&!ctx.servicesOpen){map.current.setView(fix,Math.max(14,map.current.getZoom()),{animate:false});}
  if(follow||a?.gps||autoRoute)setA({name:'GPS · '+fix.map(n=>n.toFixed(5)).join(', '),point:fix,gps:true});
 },[follow,ctx.servicesOpen,fix?.join(),gps.enabled,gps.permission_granted,autoRoute]);
 useEffect(()=>{
  const layer=L.layerGroup().addTo(map.current);
  if(a&&!a.gps)marker(a.point,'origin').addTo(layer);
  if(fix)marker(fix,'origin').addTo(layer);
  if(b&&(layerMode==='normal'||route))marker(b.point,'goal').addTo(layer);
  if(route){
   const path=L.polyline(route.line,{color:'#caff00',weight:5,interactive:false}).addTo(layer);
   requestAnimationFrame(()=>{if(host.current)map.current.fitBounds(path.getBounds(),{padding:[34,34],maxZoom:16,animate:false})});
  }
  return ()=>{layer.remove()};
 },[a,b,route,small,fix?.join(),layerMode]);
 useEffect(()=>{
  const layer=L.layerGroup().addTo(map.current);
  for(const item of displayed){
   const icon=L.divIcon({className:'service-pin '+(layerMode==='tow'?'tow-pin':'business-pin')+(chosen?.id===item.id?' selected':''),html:layerMode==='tow'?'🚚':'●',iconSize:[32,32],iconAnchor:[16,16]});
   L.marker(item.point,{icon,bubblingMouseEvents:false,title:item.name,alt:item.name}).on('click',()=>chooseItem(item)).addTo(layer);
  }
  return ()=>layer.remove();
 },[layerMode,launch,clock,fix?.join(),chosen?.id]);
 useEffect(()=>{
  if(autoRoute&&a?.gps&&b&&fix&&a.point.join()===fix.join()){
   setAutoRoute(false);load('route');
  }
 },[autoRoute,a,b,fix?.join()]);

 function locate(){
  reset();edit(false);collapse(false);
  if(!gps.enabled||!gps.permission_granted){setFollow(true);ctx.setServicesOpen(true);return}
  setFollow(true);
  if(fix)map.current.setView(fix,14,{animate:false});
 }
 function focus(target){
  reset();setFollow(false);setField(target);collapse(false);edit(true);setRoute(null);
  requestAnimationFrame(()=>input.current?.focus());
 }
 async function load(mode){
  if(pending.current)return;
  setFollow(false);map.current.stop();
  const ctrl=new AbortController();pending.current=ctrl;
  const timeout=setTimeout(()=>{if(pending.current===ctrl){ctrl.abort();pending.current=null;notify(mode==='search'?'error':'failed')}},15000);
  notify('loading');setResults([]);
  try{
   const data=await request(mode==='search'?'https://photon.komoot.io/api/?limit=6&q='+encodeURIComponent(destination(query)):routeUrl(a.point,b.point),ctrl.signal);
   if(ctrl.signal.aborted)return;
   if(mode==='search'){cachePlaces(fix,data);const list=places(data);setResults(list);notify(list.length?'':'empty')}
   else {setRoute(parseRoute(data));notify('')}
  }catch{if(!ctrl.signal.aborted)notify(mode==='search'?'error':'failed')}
  finally{clearTimeout(timeout);if(pending.current===ctrl)pending.current=null}
 }
 function storePlace(k,v){
  const next={...saved,[k]:v||undefined};
  try{localStorage.setItem(storageKey,JSON.stringify(next));setSaved(next);notify(v?'saved':'')}catch{notify('storage')}
 }
 const row=(target,place)=><button className="trip-field" onClick={()=>focus(target)}><i className={target}/><span dir="auto">{place?.name||tr(target==='from'?'start':'where')}</span></button>;
 return <section className="trip">
 <div className="trip-layer-bar"><button aria-pressed={layerMode==='normal'} onClick={()=>showLayer('normal')}><MapIcon/>{tr('map')}</button><button aria-pressed={layerMode==='tow'} onClick={()=>showLayer('tow')}><Truck/>{tr('tow')}</button>{businesses.length>0&&<button aria-pressed={layerMode==='business'} onClick={()=>showLayer('business')}><MapPin/>{tr('businesses')}</button>}</div>
  {b&&!editing&&!small&&<div className="trip-endpoints"><div>{row('from',a)}{row('to',b)}</div>
  <button aria-label={tr('swap')} disabled={!a} onClick={()=>{reset();setRoute(null);setA(b);setB(a);setFollow(false)}}><ArrowUpDown/></button>
  <button aria-label={tr('clear')} onClick={()=>{reset();setRoute(null);setB(null);setField('to')}}><X/></button></div>}
  <div className="trip-canvas">
   <div ref={host} className="trip-map" dir="ltr"/>
   <div className="trip-credit" dir="ltr"><a href="https://www.openstreetmap.org/copyright">© OpenStreetMap</a></div>
   {small&&<button className="trip-floating" onClick={()=>focus('to')}><Search/>{b?.name||tr('where')}</button>}
   <button className="trip-locate" aria-label={tr('gps')} onClick={locate}><LocateFixed/></button>
   {bad&&<button className="trip-error" onClick={()=>tiles.current.redraw()}>{tr('tiles')}</button>}
  </div>
  <div className={'trip-sheet'+(small?' folded':'')}>
   <button className="trip-handle" aria-expanded={!small} aria-label={tr('map')} onTouchStart={e=>drag.current=e.touches[0].clientY} onTouchEnd={e=>{const dy=e.changedTouches[0].clientY-drag.current;if(Math.abs(dy)>15){collapse(dy>0);input.current?.blur()}}} onClick={()=>collapse(!small)}>{small?<ChevronUp/>:<ChevronDown/>}</button>
   {!small&&<>
   {layerMode!=='normal'&&<section className="service-sheet">
    {layerMode==='tow'&&<><div className="tow-heading"><strong>{tr('tow')} · {tow.length}</strong><small className="test-fleet-label">{tr('testFleet')}</small></div><small>{fix?tr('towAvailable'):tr('waiting')}</small></>}

    {layerMode==='business'&&<><strong>{tr('businesses')} · {businesses.length}</strong><small>{tr('businessNotice')}</small><button onClick={()=>{if(businesses.length)map.current.fitBounds(L.latLngBounds(businesses.map(x=>x.point)),{padding:[35,35],maxZoom:15});}}>{tr('showAll')}</button></>}
    {chosen&&<div className="service-detail"><div className="operator-profile">{chosen.source==='demo'&&<span className="operator-avatar"><UserRound size={25}/></span>}<div><strong dir="auto">{displayName(chosen)}</strong><small>{chosen.vehicle||chosen.category}{distance!=null?' · '+distance.toFixed(2)+' km':''}</small>{chosen.rating&&<small className="operator-rating"><Star size={13} fill="currentColor"/> {chosen.rating.toFixed(1)} ({chosen.reviews}) · {tr('available')}</small>}</div></div>{chosen.address&&<small dir="auto">{chosen.address}</small>}<div className="trip-row">{chosen.source==='demo'?<button onClick={()=>setDemoContact(chosen.id)}><MessageCircle/>{tr('contact')}</button>:chosen.phone&&<a className="service-call" href={'tel:'+chosen.phone}><Phone size={18}/>{tr('call')}</a>}<button disabled={!fix} onClick={()=>navigateItem(chosen)}><ArrowRight/>{tr('preview')}</button></div>{demoContact===chosen.id&&<small role="status">{tr('demoContactNotice')}</small>}</div>}
    <div className="service-list">{displayed.map(item=><button key={item.id} className="service-row" aria-pressed={chosen?.id===item.id} onClick={()=>chooseItem(item)}>{item.source==='demo'&&<span className="operator-avatar"><UserRound size={20}/></span>}<span className="operator-main">{displayName(item)}<small>{item.vehicle||item.category}{item.rating?' · ★ '+item.rating.toFixed(1):''}</small></span><bdi>{fix?kmBetween(fix,item.point).toFixed(2)+' km':'—'}</bdi></button>)}</div>
   </section>}
   {layerMode==='normal'&&(editing?<form onSubmit={e=>{e.preventDefault();input.current.blur();if(query.trim())load('search')}}><input ref={input} dir="auto" value={query} placeholder={tr(field==='from'?'start':'where')} maxLength={120} onChange={e=>{reset();setQuery(e.target.value)}}/><VoiceButton hints={mapHints(fix,ctx.language,[...results,...businesses])} language={ctx.language} onResult={text=>{reset();setQuery(text.slice(0,120))}}/><button disabled={!query.trim()} aria-label={tr('search')}><Search/></button><button type="button" aria-label={tr('back')} onClick={()=>{reset();edit(false);setField(b&&!a?'from':'to')}}><X/></button></form>
   :!b?<><button className="trip-field" onClick={()=>focus('to')}><Search/>{tr('where')}</button>
   <div className="trip-row">{['home','work'].map(k=><div key={k}><button onClick={()=>saved[k]?select(saved[k],'to'):focus('to')}>{k==='home'?<Home/>:<Briefcase/>}{tr(k)}</button>{saved[k]&&<button aria-label={tr('clear')+' '+tr(k)} onClick={()=>storePlace(k,null)}><X/></button>}</div>)}</div>
   {recent.length>0&&<details><summary>{tr('recent')}</summary>{recent.map(p=><button key={p.name} onClick={()=>select(p,'to')}><Clock/>{p.name}</button>)}</details>}</>:null)}
   {layerMode==='normal'&&editing&&results.length>1&&ctx.aiState.configured&&!ctx.aiBusy&&!ctx.aiQuestion.trim()&&<button className="trip-field" type="button" onClick={()=>onDraft(compareDraft(ctx.language,query,results))}>{ctx.language==='fr'?'Comparer avec LoToTi AI':ctx.language?.startsWith('ar')?'قارن مع LoToTi AI':'Compare with LoToTi AI'}</button>}
   {layerMode==='normal'&&editing&&results.map(p=><button className="place-result" key={p.name} onClick={()=>select(p)} dir="auto">{p.name}</button>)}
   {editing&&!msg&&!results.length&&<small>{tr('pick')}</small>}
   {!fix&&<small>{tr('waiting')}</small>}
   {msg&&<small role="status">{tr(msg)}</small>}
   {!editing&&b&&!route&&<>
    <div className="trip-row"><small>{tr('save')}</small>{['home','work'].map(k=><button key={k} disabled={!!saved[k]} onClick={()=>storePlace(k,b)}>{tr(k)}</button>)}</div>
    {a?<button className="trip-go" disabled={msg==='loading'} onClick={()=>load('route')}>{tr('preview')} <ArrowRight/></button>:<button className="trip-go" onClick={locate}>{tr(gps.enabled&&gps.permission_granted?'gps':'settings')}</button>}
   </>}
   {route&&!editing?<div className="trip-summary"><button aria-label={tr('edit')} onClick={()=>setRoute(null)}><b>{route.minutes} {tr('min')}</b> · {route.km.toFixed(1)} {tr('km')}</button><a className="trip-go" href={'https://www.google.com/maps/dir/?api=1&travelmode=driving&origin='+a.point.join(',')+'&destination='+b.point.join(',')}>{tr('external')} ↗</a></div>:<small>{tr('notice')}</small>}
   {route&&!editing&&<TripFuel ctx={ctx} session={session} km={route.km} clock={clock} route={route} map={map} onDraft={onDraft}/>}
   </>}
  </div>
 </section>
}
