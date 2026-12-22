import {valid} from './trip.js';
import {kmBetween} from './towDemo.js';
let nearby=null;
export function cachePlaces(fix,data){
 if(!valid(fix))return;
 const names=new Set(),cities=new Set();
 for(const feature of data?.features||[]){
  const point=feature.geometry?.coordinates?.slice().reverse(),p=feature.properties;
  if(!valid(point)||kmBetween(fix,point)>25||!p)continue;
  for(const [bucket,value] of [[cities,p.city],[names,p.district],[names,p.osm_key==='tourism'?p.name:null]]){
   const label=value?.split(';')[0].trim();
   if(label&&label.length<=38&&!/[0-9@]/.test(label))bucket.add(label);
  }
 }
 if(cities.size)nearby={fix,at:Date.now(),terms:[...cities,...names].slice(0,3)};
}
export function mapHints(fix,language,items=[]){
 const terms=[];
 if(valid(fix)){
  if(kmBetween(fix,[36.19,5.41])<22)
   terms.push(...(language?.startsWith('ar')?['سطيف','عين الفوارة','بارك مول']:['Sétif','la fontaine Aïn El Fouara','Park Mall']));
  if(nearby&&Date.now()-nearby.at<1800000&&kmBetween(fix,nearby.fix)<8)terms.push(...nearby.terms);
  for(const p of items)if(valid(p?.point)&&kmBetween(fix,p.point)<25&&p.name){
   const label=p.name.split(',')[0].trim();
   if(label.length<=38&&!/[0-9@]/.test(label))terms.push(label);
  }
 }
 return {mode:'map',terms:[...new Set(terms)].slice(0,3)};
}
export function aiHints(vehicle,history=[]){
 const name=[vehicle?.manufacturer,vehicle?.model].filter(Boolean).join(' ');
 const vocab=(history.slice(-3).map(m=>m.text||'').join(' ').match(/\b(?:ABS|FAP|DSG|EGR|DPF|AdBlue|turbo|injecteurs|gasoil|diesel|essence|carburant|litres|dinars|consommation)\b/gi)||[]);
 return {mode:'ai',terms:[...new Set([name,...vocab].filter(Boolean))].slice(0,7)};
}

// Keep the original transcript visible. Only normalize a submitted place search.
export function destination(text){
 const q=text.trim().replace(/^(?:emm[eè]ne[- ]moi (?:[aà]|au|vers)|conduis[- ]moi [aà]|take me to|navigate to|ديني ل|روح ل)\s*/iu,'').replace(/^(?:la fontaine |the )/iu,'').replace(/,?\s+à\s+/igu,' ').replace(/[.!?؟]+$/u,'').trim();
 return q||text.trim();
}
export function compareDraft(lang,q,list){
 const lead=lang==='fr'?'Quelle destination correspond à ma demande ? Compare uniquement ces résultats. En cas de doute, demande une précision.':
 lang?.startsWith('ar')?'أي وجهة تناسب طلبي؟ قارن غير هاذ النتائج وإذا ما كنتش متأكد اسألني.':
 'Which destination matches my request? Only compare these results. Ask me if unsure.';
 return lead+'\n'+JSON.stringify([q,...list.slice(0,4).map(x=>x.name.slice(0,95))]);
}
