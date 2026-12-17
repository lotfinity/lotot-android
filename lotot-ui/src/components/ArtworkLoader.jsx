import {useEffect,useRef,useState} from 'react';
import {t} from '../i18n.js';
import Icon from '../icons/Icon.jsx';
import {vehicleAssetSource} from '../config/remoteVehicleAssets.js';

// Each request has its own lifetime: a late decode or old source must never reveal markers.
function ArtworkRequest({source,alt,onFailure,children,icon}){
  const ref=useRef(null);
  const [phase,setPhase]=useState('loading');
  useEffect(()=>{
    const img=ref.current;
    let alive=true,settled=false,decoding=false;
    const finish=ok=>{
      if(!alive||settled)return;
      settled=true;clearTimeout(timeout);
      setPhase(ok?'ready':'error');
      if(!ok)onFailure();
    };
    const loaded=()=>{
      if(decoding||settled)return;
      if(!img.naturalWidth){finish(false);return;}
      decoding=true;
      if(typeof img.decode==='function')img.decode().then(()=>finish(true),()=>finish(false));
      else finish(true);
    };
    const failed=()=>finish(false);
    const timeout=setTimeout(failed,12000);
    img.addEventListener('load',loaded);
    img.addEventListener('error',failed);
    if(img.complete){if(img.naturalWidth)loaded();else failed();}
    return ()=>{alive=false;clearTimeout(timeout);img.removeEventListener('load',loaded);img.removeEventListener('error',failed);};
  },[]); // keyed per source and attempt
  return <>
    <img ref={ref} className="artwork-image" data-artwork-state={phase} src={source} alt={alt} decoding="async" draggable={false}/>
    {phase==='loading'&&<div className="artwork-placeholder" role="status" aria-live="polite"><span className="artwork-spinner" aria-hidden="true"><Icon name={icon}/></span><span>{t('dashboard.artwork_loading')}</span></div>}
    {phase==='ready'&&children}
  </>;
}
export default function ArtworkLoader({bundled,remote,alt,icon,className,ratio,children}){
  const [useBundled,setUseBundled]=useState(false);
  const [attempt,setAttempt]=useState(0);
  const [failed,setFailed]=useState(false);
  const source=useBundled?bundled:vehicleAssetSource(remote,bundled);
  const onFailure=()=>{
    if(source!==bundled){setUseBundled(true);return;}
    setFailed(true);
  };
  return <div className={className+' artwork-stage'} style={{aspectRatio:ratio}} data-artwork-failed={failed?'true':'false'}>
    {failed?<div className="artwork-placeholder artwork-error" role="status"><Icon name={icon}/><span>{t('dashboard.artwork_unavailable')}</span><button type="button" onClick={()=>{setFailed(false);setUseBundled(false);setAttempt(n=>n+1);}}>{t('dashboard.artwork_retry')}</button></div>
    :<ArtworkRequest key={source+':'+attempt} source={source} alt={alt} onFailure={onFailure} icon={icon}>{children}</ArtworkRequest>}
  </div>;
}
