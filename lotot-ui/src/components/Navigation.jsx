import Icon from '../icons/Icon.jsx';
import { PRIMARY_NAV } from '../config/appConfig.js';
import { brandIconSlug } from '../vehicleBrand.js';
import { t } from '../i18n.js';

export function PageHeader({ kicker, title, detail }) {
  return (
    <header className="page-header">
      <div><span>{kicker}</span><h1>{title}</h1></div>
      {detail && <small>{detail}</small>}
    </header>
  );
}

export function BottomNavigation({ active, onChange }) {
  return (
    <nav className="bottom-navigation" aria-label={t('nav.label')}>
      <div className="bottom-navigation-inner">
        {PRIMARY_NAV.map((item) => (
          <button
            type="button"
            key={item.id}
            data-tour={'nav-'+item.id}
            className={`${active === item.id ? 'is-active' : ''} ${item.center ? 'is-center-ai' : ''}`.trim()}
            aria-current={active === item.id ? 'page' : undefined}
            onClick={() => onChange(item.id)}
          >
            <span><Icon name={item.icon}/></span>
            <small>{t(item.labelKey)}</small>
          </button>
        ))}
      </div>
    </nav>
  );
}

export function VehicleBrandMark({ manufacturer, fallback = 'vehicle' }) {
  const slug = brandIconSlug(manufacturer);
  return slug
    ? <img className="vehicle-brand-logo" src={`./brands/${slug}.svg`} alt="" aria-hidden="true" loading="lazy" decoding="async"/>
    : <Icon name={fallback}/>;
}

export function NavigationCue({ label, compact = false }) {
  return <span className={`navigation-cue${compact ? ' is-compact' : ''}`} aria-hidden="true">
    {!compact && <small>{label || t('nav.action.open')}</small>}
    <span className="navigation-cue-arrow"><Icon name="chevron"/></span>
  </span>;
}
