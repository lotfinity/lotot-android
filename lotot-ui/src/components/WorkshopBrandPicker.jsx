import React,{useEffect,useMemo,useState} from 'react';
import {brandAsset,brandInitials,makeTiles} from '../workshopBrandAssets.js';
import Icon from '../icons/Icon.jsx';
import './workshop-brand-picker.css';

export function WorkshopBrandMark({make,small=false}){
 const asset=brandAsset(make);const [failed,setFailed]=useState(false);
 useEffect(()=>setFailed(false),[make,asset?.src]);
 return <span className={'ws-brand-mark'+(small?' small':'')+(asset&&!failed?' has-mark':'')+(asset?.monochrome?' mono':'')} aria-hidden="true">
  {asset&&!failed?<img src={asset.src} alt="" loading="lazy" decoding="async" onError={()=>setFailed(true)}/>:<span>{brandInitials(make)}</span>}
 </span>;
}
export function WorkshopBrandPicker({make,query,onSelect,onBack,onBrowseAll,labels,disabled=false}){
 const tiles=useMemo(()=>makeTiles(query),[query]);
 const [letter,setLetter]=useState('');
 useEffect(()=>setLetter(''),[query,make]);
 const letters=useMemo(()=>[...new Set(tiles.map(x=>x.letter))].sort((a,b)=>a==='#'?1:b==='#'?-1:a.localeCompare(b)),[tiles]);
 const visible=letter?tiles.filter(x=>x.letter===letter):tiles;
 if(make)return <div className="ws-make-selected"><WorkshopBrandMark make={make}/><div><small>{labels.manufacturer}</small><b>{make}</b><small>{makeTiles().find(x=>x.make===make)?.count||0} {labels.fitmentsCount}</small></div><button className="ws-btn ws-change-make" onClick={onBack}>{labels.changeMake}</button></div>;
 if(query.trim()&&!tiles.length)return null;
 return <section className="ws-make-section" aria-label={labels.manufacturers}>
  <div className="ws-make-heading"><h2>{labels.manufacturers}</h2><small>{tiles.length} {labels.brandsCount}</small></div>
  {!query.trim()&&<div className="ws-alphabet" role="group" aria-label={labels.alphabetical}><button type="button" aria-pressed={!letter} onClick={()=>setLetter('')}>{labels.all}</button>{letters.map(x=><button type="button" key={x} aria-pressed={letter===x} onClick={()=>setLetter(x)}>{x}</button>)}</div>}
  {!query.trim()&&<button type="button" className="ws-btn ws-browse-vehicles" onClick={onBrowseAll}>{labels.browseAll}<Icon name="chevron"/></button>}
  <div className="ws-make-grid">{visible.map(({make,count})=><button type="button" key={make} className="ws-make-tile" data-make={make} disabled={disabled} onClick={()=>onSelect(make)}>
   <WorkshopBrandMark make={make}/><strong>{make}</strong><small>{count}</small>
  </button>)}</div>
 </section>;
}
