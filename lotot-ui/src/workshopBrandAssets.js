import commons from './data/workshop-commons-brands.json' with {type:'json'};
import {brandIconSlug} from './vehicleBrand.js';
import {FITMENTS,DISPLAY_MAKES,canonicalMake,makeSearchText} from './workshopVehicleCatalog.js';
const normalize=s=>String(s??'').normalize('NFKD').replace(/[\u0300-\u036f]/g,'').toLowerCase().trim();
const byMake=new Map(Object.entries(commons).map(([make,record])=>[normalize(canonicalMake(make)),record]));
const counts=new Map();for(const f of FITMENTS){const make=canonicalMake(f.brand);counts.set(make,(counts.get(make)||0)+1)}
// Reviewed, pinned Simple Icons assets already staged for Workshop 208.
const added=new Set(['acura','astonmartin','bentley','bugatti','cadillac','chrysler','ferrari','generalmotors','infiniti','lada','lamborghini','man','maserati','mazda','mclaren','mg','mini','polestar','porsche','ram','smart','suzuki','vauxhall','volvo']);
const darkMono=new Set(['Jeep','Subaru','Land Rover','Chery']);
export function brandAsset(make){
 make=canonicalMake(make);const extra=byMake.get(normalize(make));
 if(extra&&/^[a-z0-9-]+\.(svg|png|jpg)$/.test(extra.asset))return {...extra,src:'./brands/'+extra.asset,provider:'commons',monochrome:darkMono.has(make)};
 const slug=brandIconSlug(make),extraSlug=normalize(make).replace(/[^a-z0-9]/g,'');
 const asset=slug?slug+'.svg':added.has(extraSlug)?'si-'+extraSlug+'.svg':null;
 return asset?{src:'./brands/'+asset,asset,provider:'simple-icons',monochrome:true,source:'https://simpleicons.org/',artist:'Simple Icons contributors; brand mark belongs to its owner',license:'Simple Icons v16.36.0 asset (project CC0; individual brand rights apply)'}:null;
}
export function brandInitials(make){const words=canonicalMake(make).split(/[\s-]+/).filter(Boolean);if(!words.length)return '?';return Array.from(words.length>1?words[0][0]+words[1][0]:words[0]).slice(0,2).join('').toUpperCase()}
export function makeLetter(make){const initial=normalize(make).charAt(0).toUpperCase();return /^[A-Z]$/.test(initial)?initial:'#'}
export function makeTiles(query=''){
 const words=normalize(query).split(/\s+/).filter(Boolean);return DISPLAY_MAKES.filter(m=>words.every(w=>makeSearchText(m).includes(w))).map(make=>({make,count:counts.get(make)||0,asset:brandAsset(make),letter:makeLetter(make)}));
}
export const brandAssetCredits=()=>DISPLAY_MAKES.filter(m=>brandAsset(m)).map(make=>({make,...brandAsset(make)}));
