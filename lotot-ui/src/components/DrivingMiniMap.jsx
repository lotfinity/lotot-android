import {mapHints} from '../voiceContext.js';
import {useEffect,useRef,useState} from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import {Navigation,Search} from 'lucide-react';
import {currentPosition,valid} from '../trip.js';
import {tr} from '../tripLabels.js';
import {t} from '../i18n.js';
import VoiceButton from './VoiceButton.jsx';
export default function DrivingMiniMap({ctx,locked,onMap,session}){
 const el=useRef(null),map=useRef(null),[query,setQuery]=useState(''),[tileError,setTileError]=useState(false);
 const fix=currentPosition(ctx.services?.gps,Date.now()), destination=session?.b, route=session?.route;
 useEffect(()=>{
  const m=L.map(el.current,{zoomControl:false,attributionControl:true,dragging:false,touchZoom:false,doubleClickZoom:false,scrollWheelZoom:false,boxZoom:false,keyboard:false}).setView(fix||destination?.point||[0,0],fix||destination?14:2);
  map.current=m; L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{attribution:'&copy; OpenStreetMap contributors',maxZoom:19,updateWhenIdle:true,keepBuffer:1}).on('tileerror',()=>setTileError(true)).on('tileload',()=>setTileError(false)).addTo(m);
  const ro=new ResizeObserver(()=>m.invalidateSize({pan:false}));ro.observe(el.current);
  return()=>{ro.disconnect();m.remove();map.current=null;};
 },[]);
 useEffect(()=>{
  const m=map.current;if(!m)return;
  const layer=L.layerGroup().addTo(m);
  if(fix){L.circleMarker(fix,{radius:6,color:'#caff00',fillColor:'#caff00',fillOpacity:1}).addTo(layer);m.setView(fix,15,{animate:false});}
  if(valid(destination?.point))L.circleMarker(destination.point,{radius:5,color:'#fff',fillOpacity:.9}).addTo(layer);
  if(route?.line?.length>1&&route.line.every(valid))L.polyline(route.line,{color:'#caff00',weight:4}).addTo(layer);
  return()=>layer.remove();
 },[fix?.join(),destination?.point?.join(),route]);
 return <section className="drive-map">
  <form onSubmit={e=>{e.preventDefault();if(!locked)onMap(query);}}>
   <button type="submit" disabled={locked} aria-label={tr('search')}><Search size={16}/></button>
   <input value={query} onChange={e=>setQuery(e.target.value)} placeholder={tr('where')} aria-label={tr('where')} disabled={locked} maxLength={120}/>
   <VoiceButton hints={mapHints(fix,ctx.language)} language={ctx.language} disabled={locked} onResult={text=>setQuery(text.slice(0,120))}/>
  </form>
  <div className="drive-map-canvas" ref={el}/>
  <small><Navigation size={12}/>{tileError?t('driving.map_offline'):!fix?tr('waiting'):destination?.name||t('driving.no_destination')}</small>
 </section>;
}
