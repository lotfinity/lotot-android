export const TOUR_KEY='lototi.guided-tour.v1';
export const TOUR_STEPS=Object.freeze([
 {id:'connect',tab:'overview',target:'[data-tour="connect"]'},
 {id:'overview',tab:'overview',target:'[data-tour="nav-overview"]'},
 {id:'live',tab:'live',target:'[data-tour="nav-live"]'},
 {id:'health',tab:'health',target:'[data-tour="nav-health"]'},
 {id:'ai',tab:'ai',target:'[data-tour="nav-ai"]'},
 {id:'maps',tab:'overview',target:'[data-tour="maps"]'},
 {id:'settings',tab:'more',target:'[data-tour="nav-more"]'},
 {id:'support',tab:'more',target:'[data-tour="support"]'}
]);
export function readTourState(storage){try{return storage.getItem(TOUR_KEY)||'';}catch{return '';}}
export function writeTourState(storage,value){try{storage.setItem(TOUR_KEY,value);}catch{}}
export function tourSafe(driving){return !driving.open&&!driving.motionLocked&&!['moving','creeping'].includes(driving.state?.kind);}
export function shouldOfferTour(initialComplete,saved){return saved==='pending'||(!initialComplete&&!['done','skipped'].includes(saved));}
export function spotlightRect(r,width,height,pad=5){
 if(!r||r.width<=0||r.height<=0)return null;
 const x=Math.max(0,r.left-pad),y=Math.max(0,r.top-pad),right=Math.min(width,r.right+pad),bottom=Math.min(height,r.bottom+pad);
 return right>x&&bottom>y?{x,y,width:right-x,height:bottom-y}:null;
}
