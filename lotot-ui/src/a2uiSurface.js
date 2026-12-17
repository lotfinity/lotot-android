// Deterministic A2UI compiler: model supplies intent, not executable UI or ECU commands.
export const catalogId='https://a2ui.org/specification/v1_0/catalogs/basic/catalog.json';
const str=(v,n=240)=>typeof v==='string'&&v.trim().length>0&&v.length<=n;
export const pollLabels=Object.freeze({rpm:'Engine RPM',speed:'Vehicle speed',coolant:'Coolant temperature',map:'Intake manifold pressure',maf:'Mass airflow',voltage:'ECU voltage',fuel_rate:'Engine fuel rate',load:'Calculated engine load',iat:'Intake air temperature',throttle:'Throttle position'});
export function validPollScope(ids){return Array.isArray(ids)&&ids.length>=1&&ids.length<=3&&new Set(ids).size===ids.length&&ids.every(id=>typeof id==='string'&&Object.hasOwn(pollLabels,id))}

export function compileInteraction(i,surfaceId){
 if(!/^[a-zA-Z0-9_-]{1,100}$/.test(surfaceId)||!i||!str(i.question)||!['choice','symptom_form','explanation','poll_permission'].includes(i.type))throw Error('invalid interaction');
 const allowed={choice:['type','question','options'],symptom_form:['type','question','options','severityLabel','warningLabel','submitLabel'],explanation:['type','question','body'],poll_permission:['type','question','measurements']}[i.type];
 if(Object.keys(i).some(k=>!allowed.includes(k)))throw Error('unknown field');
 let c=[{id:'root',component:'Column',children:['question']},{id:'question',component:'Text',text:i.question,variant:'body'}],data={};const add=(...nodes)=>c.push(...nodes);const root=c[0].children;
 const options=()=>{if(!Array.isArray(i.options)||i.options.length<2||i.options.length>5||!i.options.every(x=>str(x,100))||new Set(i.options).size!==i.options.length)throw Error('invalid options');return i.options};
 if(i.type==='choice') options().forEach((label,k)=>{let id='option'+k;root.push(id);add({id,component:'Button',child:id+'label',variant:'default',action:{event:{name:'lototi.answer_choice',context:{optionId:String(k)}}}},{id:id+'label',component:'Text',text:label})});
 if(i.type==='symptom_form'){
  if(![i.severityLabel,i.warningLabel,i.submitLabel].every(x=>str(x,100)))throw Error('invalid labels');
  let opts=options();data={selection:["0"],severity:4,warning:false};root.push('choices','severity','warning','submit');
  add({id:'choices',component:'ChoicePicker',variant:'mutuallyExclusive',options:opts.map((label,k)=>({label,value:String(k)})),value:{'@path':'/selection'}},{id:'severity',component:'Slider',label:i.severityLabel,min:1,max:10,steps:9,value:{'@path':'/severity'}},{id:'warning',component:'CheckBox',label:i.warningLabel,value:{'@path':'/warning'}},{id:'submit',component:'Button',child:'submitLabel',variant:'primary',action:{event:{name:'lototi.submit_symptoms',context:{selection:{'@path':'/selection'},severity:{'@path':'/severity'},warning:{'@path':'/warning'}}}}},{id:'submitLabel',component:'Text',text:i.submitLabel});
 }
 if(i.type==='poll_permission'){
  if(!validPollScope(i.measurements))throw Error('invalid measurement scope');
  root.push('scope','allow','deny');
  add({id:'scope',component:'Text',text:'Read-only · 30 seconds · '+i.measurements.map(id=>pollLabels[id]).join(', '),variant:'body'},
   {id:'allow',component:'Button',child:'allowLabel',variant:'primary',action:{event:{name:'lototi.poll_permission',context:{decision:'allow'}}}},{id:'allowLabel',component:'Text',text:'Allow polling'},
   {id:'deny',component:'Button',child:'denyLabel',variant:'default',action:{event:{name:'lototi.poll_permission',context:{decision:'deny'}}}},{id:'denyLabel',component:'Text',text:'Decline'});
 }
 if(i.type==='explanation'){if(!str(i.body,1500))throw Error('invalid body');root.push('body');add({id:'body',component:'Text',text:i.body,variant:'body'})}
 return [{version:'1.0',createSurface:{surfaceId,catalogId}},{version:'1.0',updateComponents:{surfaceId,components:c}},{version:'1.0',updateDataModel:{surfaceId,path:'/',value:data}}];
}
export function validateAction(a,i,id){if(a?.surfaceId!==id)throw Error('wrong surface');let c=a.context;
 if(i.type==='poll_permission'&&validPollScope(i.measurements)&&a.name==='lototi.poll_permission'&&c&&Object.keys(c).length===1&&['allow','deny'].includes(c.decision)&&a.sourceComponentId===(c.decision==='allow'?'allow':'deny'))return {type:'poll_permission',decision:c.decision};
 if(i.type==='choice'&&a.name==='lototi.answer_choice'&&/^\d$/.test(c?.optionId)&&Number(c.optionId)<i.options.length&&a.sourceComponentId==='option'+c.optionId)return {type:'choice',optionId:c.optionId,answer:i.options[Number(c.optionId)]};
 if(i.type==='symptom_form'&&a.name==='lototi.submit_symptoms'&&a.sourceComponentId==='submit'&&Array.isArray(c?.selection)&&c.selection.length===1&&/^\d$/.test(c.selection[0])&&Number(c.selection[0])<i.options.length&&Number.isInteger(c.severity)&&c.severity>=1&&c.severity<=10&&typeof c.warning==='boolean')return {type:'symptom_form',optionId:c.selection[0],severity:c.severity,warning:c.warning};throw Error('invalid action');}

