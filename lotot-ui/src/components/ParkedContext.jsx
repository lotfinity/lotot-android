import {useEffect,useState} from 'react';
import {currentPosition,valid} from '../trip.js';
import {kmBetween} from '../towDemo.js';
import {formatValue} from '../utils/signalUtils.js';
import {t} from '../i18n.js';
import {dashboardReading} from '../dashboardAssets.js';
function savedHome(){try{const v=JSON.parse(localStorage.getItem('lototi.map.saved')||'{}').home;return valid(v?.point)?v:null;}catch{return null;}}
export function ParkedContext({ctx,mode,onMap}){
 const fix=currentPosition(ctx.services?.gps,ctx.now);
 const home=savedHome(), distance=fix&&home?kmBetween(fix,home.point):null;
 const ambient=dashboardReading(ctx.presentation.ecu,['ambient_air_temperature','ambient_temperature']);
 const [weather,setWeather]=useState(null),[busy,setBusy]=useState(false);
 const area=fix?fix.map(n=>n.toFixed(2)).join(','):null;
 useEffect(()=>{setWeather(null)},[area]);
 async function loadWeather(){
  if(!area||busy)return;
  // Non-commercial development preview only, explicitly requested and rounded to ~1 km.
  const [lat,lon]=area.split(',');
  setBusy(true);
  try{
   const r=await fetch('https://api.open-meteo.com/v1/forecast?latitude='+lat+'&longitude='+lon+'&current=temperature_2m,weather_code',{credentials:'omit',referrerPolicy:'no-referrer',signal:AbortSignal.timeout(10000)});
   if(!r.ok)throw Error('weather');
   const c=(await r.json()).current;
   if(!Number.isFinite(c?.temperature_2m)||!Number.isInteger(c?.weather_code))throw Error('weather');
   setWeather({area,temp:c.temperature_2m,code:c.weather_code});
  }catch{setWeather({area,error:true});}finally{setBusy(false);}
 }
 const cell=(label,value)=><div key={label}><small>{t(label)}</small><strong>{value}</strong></div>;
 const w=weather?.area===area?weather:null;
 const code=w?.code;
 const condition=code===0?'clear':code<=3?'cloudy':code<=48?'fog':code<=67?'rain':code<=77?'snow':code<=82?'rain':code<=86?'snow':'storm';
 return <section className="parked-context" aria-label={t('driving.parked')}>
 {cell('driving.ambient',ambient?formatValue(ambient.value,0)+' °C':'—')}
 <button onClick={onMap}><small>{t('driving.location')}</small><strong>{fix?fix.map(n=>n.toFixed(3)).join(', '):t('ux.unavailable')}</strong></button>
 {cell('driving.home_distance',distance==null?'—':formatValue(distance,1)+' km')}
 {cell('driving.last_trip',mode.trip.last?formatValue(mode.trip.last.km,2)+' km':'—')}
 {cell('driving.last_fuel',mode.trip.last?.litres!=null?formatValue(mode.trip.last.litres,2)+' L':'—')}
 {import.meta.env.DEV&&<button disabled={!area||busy} onClick={loadWeather}><small>{t('driving.weather')} · Open-Meteo</small><strong>{busy?t('dashboard.artwork_loading'):w?.error?t('dashboard.artwork_retry'):w?formatValue(w.temp,0)+' °C · '+t('driving.weather.'+condition):t('driving.weather_request')}</strong><small>{t('driving.weather_privacy')}</small></button>}
 </section>;
}
