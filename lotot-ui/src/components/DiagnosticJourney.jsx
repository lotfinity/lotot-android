import React from 'react';
import Icon from '../icons/Icon.jsx';
import { t } from '../i18n.js';

/** Action-first diagnostic entry: one next step, not another telemetry dashboard. */
export function DiagnosticJourney({ journey, isDemo, onAction }) {
  const active = journey?.stage || 1;
  const mode = journey?.mode || 'connect';
  const action = journey?.action;
  return (
    <section className="diagnostic-journey" aria-label={t('journey.label')}>
      <div className="journey-topline">
        <span>{t('journey.label')}</span>
        <span>{isDemo ? t('journey.demo') : t('journey.readonly')}</span>
      </div>
      <div className="journey-stages" aria-hidden="true">
        {[1, 2, 3].map((stage) => <span key={stage} className={stage < active ? 'is-done' : stage === active ? 'is-current' : ''}/>) }
      </div>
      <div className="journey-body">
        <div className="journey-copy">
          <small>{t('journey.progress', { step: active })}</small>
          <strong>{t(`journey.${mode}.title`)}</strong>
          <p>{t(`journey.${mode}.detail`)}</p>
        </div>
        {action && <button type="button" onClick={onAction} aria-label={t(`journey.${action}.action`)}>
          {t(`journey.${action}.action`)}<Icon name="chevron"/>
        </button>}
      </div>
    </section>
  );
}
