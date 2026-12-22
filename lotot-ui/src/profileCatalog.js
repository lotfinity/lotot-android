export function profileMatches(row,query){const text=[row.label,row.key,row.header,row.request,row.module,row.unit].join(' ').toLowerCase();return String(query||'').toLowerCase().trim().split(/\s+/).every(w=>text.includes(w))}
export function profileReading(row,signals,status,matched){
 if(status!=='live'||matched!==row.profile||!row.enabled)return null;
 const id=row.profile==='audi_q3_cuwa'?'VAG_'+row.header+'_'+row.request.slice(2):'PSA_'+row.key.replace(':','_');
 return (signals||[]).find(s=>s.source==='obd'&&s.profile&&s.key===id&&s.value!=null)||null;
}
export function profileStatus(row,vehicle,status,matched,reading){
 if(row.strategy==='uds22_review_held')return 'review_held';
 if(!row.enabled)return 'layout';
 if(status!=='live')return 'offline';
 if(matched!==row.profile)return 'unmatched';
 if(reading)return 'responding';
 const raw=row.profile==='audi_q3_cuwa'?vehicle?.enhanced_support?.[row.key]:vehicle?.peugeot_record_support?.[row.key.split(':')[0]];
 if(['identity_observed','identity_matched','identity_mismatch','identity_unavailable'].includes(raw))return raw;
 if(raw==='module_not_matched')return 'unmatched';
 if(raw==='retry')return 'retry';
 if(raw==='unsupported_or_unavailable'||raw==='unavailable_or_layout_mismatch')return 'unavailable';
 if(raw==='response_valid'||raw==='response_valid_layout_candidate')return 'unverified';
 return 'untested';
}

