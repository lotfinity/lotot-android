import { DEFAULT_FONT_FAMILY } from '../config/appConfig.js';
import { DEFAULT_FONT_SCALE } from '../config/appConfig.js';
import { DEFAULT_ICON_FAMILY } from '../icons/IconFamilyContext.jsx';
import { FONT_FAMILIES } from '../config/appConfig.js';
import { ICON_FAMILIES } from '../config/appConfig.js';
import Icon from '../icons/Icon.jsx';
import { LANGUAGE_OPTIONS } from '../config/appConfig.js';
import { clampFontScale } from '../config/appConfig.js';
import { fontFamilyOption } from '../config/appConfig.js';
import { t } from '../i18n.js';
import { useEffect } from 'react';

export function AppearanceSheet({ open, onClose, theme, onThemeChange, languagePreference, onLanguageChange, fontFamily, onFontFamilyChange, fontScale, onFontScaleChange, iconFamily, onIconFamilyChange }) {
  useEffect(() => {
    if (!open) return undefined;
    document.body.classList.add('sheet-open');
    return () => document.body.classList.remove('sheet-open');
  }, [open]);

  if (!open) return null;
  const selectedFamily = fontFamilyOption(fontFamily);
  const changeScale = (value) => onFontScaleChange(clampFontScale(value));

  return (
    <div className="sheet-backdrop appearance-backdrop" role="presentation" onClick={onClose}>
      <section className="connection-sheet appearance-sheet" role="dialog" aria-modal="true" aria-label={t('appearance.title')} onClick={(event) => event.stopPropagation()}>
        <div className="sheet-handle"/>
        <header className="sheet-header">
          <div><span>{t('appearance.kicker')}</span><h2>{t('appearance.title')}</h2></div>
          <button className="icon-button" type="button" onClick={onClose} aria-label={t('generic.close')}><Icon name="close"/></button>
        </header>

        <div className="appearance-preview" style={{ fontFamily: '"Noto Sans Arabic UI", ' + selectedFamily.stack }}>
          <span>{t('appearance.preview_kicker')}</span>
          <strong>{t('appearance.preview_title')}</strong>
          <p>{t('appearance.preview_body')}</p>
          <div><b>92</b><small>km/h</small><em>{fontScale}%</em></div>
          <div className="appearance-icon-preview" aria-hidden="true">
            <i><Icon name="nav_overview" family={iconFamily}/></i><i><Icon name="nav_live" family={iconFamily}/></i><i className="is-ai"><Icon name="nav_ai" family={iconFamily}/></i><i><Icon name="sensor_voltage" family={iconFamily}/></i><i><Icon name="health_stable" family={iconFamily}/></i>
          </div>
        </div>

        <section className="appearance-setting-block language-setting-block">
          <div className="appearance-setting-title"><span><Icon name="type"/></span><div><strong>{t('appearance.language')}</strong><small>{t('appearance.language_detail')}</small></div></div>
          <div className="appearance-choice-grid language-choice-grid">
            {LANGUAGE_OPTIONS.map((item) => (
              <button type="button" key={item.id} className={languagePreference === item.id ? 'is-selected' : ''} onClick={() => onLanguageChange(item.id)}>
                <strong dir={item.dir || 'auto'}>{item.labelKey ? t(item.labelKey) : item.label}</strong>
                <small dir="ltr">{item.id === 'system' ? t(item.detailKey) : item.id}</small>
              </button>
            ))}
          </div>
        </section>

        <section className="appearance-setting-block">
          <div className="appearance-setting-title"><span><Icon name={theme === 'dark' ? 'moon' : 'sun'}/></span><div><strong>{t('appearance.theme')}</strong><small>{t('appearance.theme_detail')}</small></div></div>
          <div className="appearance-choice-grid theme-choice-grid">
            <button type="button" className={theme === 'dark' ? 'is-selected' : ''} onClick={() => onThemeChange('dark')}><Icon name="moon"/><span>{t('appearance.dark')}</span></button>
            <button type="button" className={theme === 'light' ? 'is-selected' : ''} onClick={() => onThemeChange('light')}><Icon name="sun"/><span>{t('appearance.light')}</span></button>
          </div>
        </section>

        <section className="appearance-setting-block">
          <div className="appearance-setting-title"><span><Icon name="type"/></span><div><strong>{t('appearance.font_family')}</strong><small>{t('appearance.font_family_detail')}</small></div></div>
          <div className="appearance-choice-grid font-choice-grid">
            {FONT_FAMILIES.map((item) => (
              <button type="button" key={item.id} className={fontFamily === item.id ? 'is-selected' : ''} onClick={() => onFontFamilyChange(item.id)} style={{ fontFamily: '"Noto Sans Arabic UI", ' + item.stack }}>
                <b>Aa</b><span>{t(item.labelKey)}</span>
              </button>
            ))}
          </div>
        </section>

        <section className="appearance-setting-block icon-family-block">
          <div className="appearance-setting-title"><span><Icon name="nav_more"/></span><div><strong>{t('appearance.icon_family')}</strong><small>{t('appearance.icon_family_detail')}</small></div></div>
          <div className="appearance-choice-grid icon-family-choice-grid">
            {ICON_FAMILIES.map((item) => (
              <button type="button" key={item.id} className={`icon-family-choice ${iconFamily === item.id ? 'is-selected' : ''}`} onClick={() => onIconFamilyChange(item.id)}>
                <span className="icon-family-samples" aria-hidden="true"><i><Icon name="nav_overview" family={item.id}/></i><i><Icon name="nav_ai" family={item.id}/></i><i><Icon name="sensor_pressure" family={item.id}/></i><i><Icon name="health_stable" family={item.id}/></i></span>
                <span className="icon-family-copy"><strong>{t(item.labelKey)}</strong><small>{t(item.detailKey)}</small></span>
                {item.recommended && <em>{t('appearance.icon_recommended')}</em>}
              </button>
            ))}
          </div>
        </section>

        <section className="appearance-setting-block text-scale-block">
          <div className="appearance-setting-title"><span><Icon name="sliders"/></span><div><strong>{t('appearance.text_size')}</strong><small>{t('appearance.text_size_detail')}</small></div><output>{fontScale}%</output></div>
          <div className="font-scale-control">
            <button type="button" onClick={() => changeScale(fontScale - 5)} disabled={fontScale <= 90} aria-label={t('appearance.smaller')}>A−</button>
            <input type="range" min="90" max="140" step="5" value={fontScale} onChange={(event) => changeScale(event.target.value)} aria-label={t('appearance.text_size')} aria-valuetext={`${fontScale}%`}/>
            <button type="button" onClick={() => changeScale(fontScale + 5)} disabled={fontScale >= 140} aria-label={t('appearance.larger')}>A+</button>
          </div>
          <div className="font-scale-labels"><span>90%</span><span>{t('appearance.recommended')}</span><span>140%</span></div>
        </section>

        <div className="appearance-actions">
          <button type="button" className="secondary" onClick={() => { onFontFamilyChange(DEFAULT_FONT_FAMILY); onFontScaleChange(DEFAULT_FONT_SCALE); onIconFamilyChange(DEFAULT_ICON_FAMILY); }}>{t('appearance.reset')}</button>
          <button type="button" className="primary" onClick={onClose}>{t('generic.done')}</button>
        </div>
      </section>
    </div>
  );
}
