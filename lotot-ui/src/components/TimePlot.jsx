import { timeGeometry } from '../timedHistory.js';
import { formatValue } from '../utils/signalUtils.js';
import { t } from '../i18n.js';
export function TimePlot({points=[],now,duration,unit='',nonNegative=false,referenceLabel}) {
 const g=timeGeometry(points,now,duration,15000,nonNegative);
 const labels=[0,.25,.5,.75,1];
 return <div className="time-plot" dir="ltr">
 <svg viewBox="0 0 300 145" preserveAspectRatio="xMidYMid meet" role="img" aria-label={t('ux.time_axis')}>
 {[12,64,116].map((y,i)=><g key={y}><line x1="44" y1={y} x2="290" y2={y} stroke="currentColor" opacity=".15"/><text x="40" y={y+3} textAnchor="end">{formatValue(g.max-(g.max-g.min)*i/2)}</text></g>)}
 {labels.map(f=><g key={f}><line x1={44+246*f} x2={44+246*f} y1="12" y2="116" stroke="currentColor" opacity=".1"/><text x={44+246*f} y="131" textAnchor="middle">{f===1?'0s':'−'+Math.round(duration*(1-f)/1000)+'s'}</text></g>)}
 {g.segments.map((segment,i)=>segment.length===1?<circle key={i} cx={segment[0].x} cy={segment[0].y} r="2" className="time-plot-point"/>:<polyline key={i} points={segment.map(p=>p.x+','+p.y).join(' ')} className="time-plot-line"/>)}
 </svg>
 <small>{g.samples.length} {t('ux.samples')} · {unit||'—'} · {referenceLabel||t('ux.elapsed')}</small>
 {!g.samples.length&&<div className="time-plot-empty">{t('ux.no_samples')}</div>}
 </div>;
}
