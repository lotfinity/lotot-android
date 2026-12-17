// Development-only metadata. Never serialize React props, state, input values, HTML or page text.
const STYLE_KEYS = ['display','position','box-sizing','width','height','min-width','max-width','min-height','max-height','padding','margin','gap','row-gap','column-gap','border','border-radius','background-color','color','font-family','font-size','font-weight','line-height','text-align','opacity','overflow','overflow-x','overflow-y','flex-direction','flex-grow','flex-shrink','align-items','justify-content','grid-template-columns','grid-template-rows','transform','z-index','object-fit','aspect-ratio','visibility','box-shadow','stroke','stroke-width','fill'];
const safeName = v => typeof v==='string' ? v.replace(/[^\w .:/@-]/g,'').slice(0,160) : '';
function sourceOf(f){
  const s=f?._debugSource;
  if(!s?.fileName)return null;
  const file=s.fileName.replaceAll('\\','/');
  const at=file.lastIndexOf('/src/');
  if(at<0)return null;
  return 'src/'+file.slice(at+5)+':'+(s.lineNumber||'?')+':'+(s.columnNumber||'?');
}
export function reactInfo(el){
  const key=Object.keys(el).find(k=>k.startsWith('__reactFiber$'));
  let f=key?el[key]:null;
  const chain=[], seen=new Set();
  const elementSource=sourceOf(f);
  for(let i=0;f&&i<60;i++,f=f.return){
    const t=f.type;
    const n=typeof t==='function'?(t.displayName||t.name):typeof t==='object'&&t?(t.displayName||t.render?.displayName||t.render?.name||t.type?.name):null;
    if(n&&!seen.has(n)){seen.add(n);chain.push({name:safeName(n),source:sourceOf(f)});}
  }
  return {elementSource,components:chain.slice(0,10)};
}
export function selectorFor(el){
  const parts=[];
  for(let node=el;node?.nodeType===1&&parts.length<12;node=node.parentElement){
    const tag=node.localName;
    if(node.id&&/^[\w-]+$/.test(node.id)&&document.getElementById(node.id)===node){parts.unshift('#'+CSS.escape(node.id));break;}
    const classes=Array.from(node.classList||[]).filter(x=>/^[\w-]+$/.test(x)).slice(0,4).map(x=>'.'+CSS.escape(x)).join('');
    const siblings=Array.from(node.parentElement?.children||[]).filter(x=>x.localName===tag);
    parts.unshift(tag+classes+(siblings.length>1?':nth-of-type('+(siblings.indexOf(node)+1)+')':''));
    if(node.id==='root'||tag==='body')break;
  }
  return parts.join(' > ');
}
function attributes(el){
  const result={};
  for(const a of el.attributes){
    if(!/^(id|class|role|type|dir|lang|aria-(pressed|expanded|selected|disabled|hidden)|data-(dashboard-pack|artwork-state|artwork-failed|active-page))$/.test(a.name))continue;
    result[a.name]=a.value.slice(0,300);
  }
  // Inline styles: geometry and appearance only; omit URLs and arbitrary CSS content.
  if(el.style)for(const k of STYLE_KEYS){
    const v=el.style.getPropertyValue(k);
    if(v&&!/url\(|attr\(/i.test(v))(result.inlineStyle??={})[k]=v;
  }
  return result;
}
function matchedRules(el){
  const found=[];
  const walk=(rules,source)=>{
    for(const rule of rules||[]){
      if(found.length>=40)return;
      if(rule.selectorText&&rule.style){
        try{
          if(el.matches(rule.selectorText)){
            const declarations={};
            for(const k of STYLE_KEYS){const v=rule.style.getPropertyValue(k);if(v&&!/url\(|attr\(/i.test(v))declarations[k]=v+(rule.style.getPropertyPriority(k)?' !important':'');}
            if(Object.keys(declarations).length)found.push({selector:rule.selectorText,source,declarations});
          }
        }catch{}
      }else if(rule.cssRules){
        if(rule.conditionText&&rule.constructor?.name==='CSSMediaRule'&&!matchMedia(rule.conditionText).matches)continue;
        if(rule.conditionText&&rule.constructor?.name==='CSSSupportsRule'&&!CSS.supports(rule.conditionText))continue;
        walk(rule.cssRules,source);
      }
    }
  };
  for(const sheet of document.styleSheets){
    try{
      const source=sheet.ownerNode?.getAttribute('data-vite-dev-id')||sheet.href||'inline';
      const at=source.lastIndexOf('/src/');
      walk(sheet.cssRules,at>=0?'src/'+source.slice(at+5):'inline stylesheet');
    }catch{}
  }
  return found;
}
export function inspectElement(el){
  const rect=el.getBoundingClientRect(), cs=getComputedStyle(el);
  const round=n=>Math.round(n*10)/10;
  const computed={};
  for(const k of STYLE_KEYS){const v=cs.getPropertyValue(k);if(v&&!/url\(|attr\(/i.test(v))computed[k]=v;}
  return {tool:'LoToTi development inspector',element:el.localName,selector:selectorFor(el),...reactInfo(el),attributes:attributes(el),dimensions:{x:round(rect.x),y:round(rect.y),width:round(rect.width),height:round(rect.height),viewportWidth:innerWidth,viewportHeight:innerHeight,devicePixelRatio:window.devicePixelRatio},computedStyles:computed,matchedRules:matchedRules(el),note:'Structure and styles only. React props, state, input values, page text and URLs omitted.'};
}
