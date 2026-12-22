import {Headset} from 'lucide-react';
import {t} from '../i18n.js';
import '../styles/support.css';
export default function SupportButton({language,locked=false,tourActive=false}){
 if(locked||typeof window.LotoTNative?.openSupport!=='function')return null;
 return <button data-tour="support" tabIndex={tourActive?-1:undefined} aria-hidden={tourActive||undefined} className="lototi-support-fab" type="button" aria-label={t('support.title')} title={t('support.title')} onClick={()=>window.LotoTNative.openSupport(language||'en')}><Headset size={20}/></button>;
}
