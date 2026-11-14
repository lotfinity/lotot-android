import { CATEGORIES } from '../config/appConfig.js';
import Icon from '../icons/Icon.jsx';
import { Search as LucideSearch } from 'lucide-react';
import { PageHeader } from '../components/Navigation.jsx';
import { SignalCard } from '../components/TelemetryWidgets.jsx';
import { signalKey } from '../utils/signalUtils.js';
import { t } from '../i18n.js';

export function LivePage({ ctx }) {
  const { category, categoryCounts, favorites, filteredSignals, history, now, query, setCategory, setQuery, signals, toggleFavorite } = ctx;
  return (
<section className="app-page app-page-live">
            <PageHeader kicker={t('page.live.kicker')} title={t('page.live.title')} detail={t('page.live.detail', { count: signals.length })}/>
            <section className="data-panel">
              <header className="data-panel-header">
                <div><span>{t('explorer.kicker')}</span><h2>{t('explorer.title')}</h2></div>
                <strong>{filteredSignals.length}/{signals.length}</strong>
              </header>

              <label className="search-box">
                <LucideSearch aria-hidden="true"/>
                <input value={query} onChange={(event) => setQuery(event.target.value)} placeholder={t('explorer.search')} />
                {query && <button type="button" onClick={() => setQuery('')} aria-label={t('generic.clear')}><Icon name="close"/></button>}
              </label>

              <nav className="category-tabs" aria-label={t('explorer.categories')}>
                {CATEGORIES.map((item) => {
                  const count = item.id === 'all' ? signals.length : item.id === 'favorites' ? favorites.filter((key) => signals.some((signal) => signalKey(signal) === key)).length : (categoryCounts[item.id] || 0);
                  if (!['all', 'favorites'].includes(item.id) && count === 0) return null;
                  return <button type="button" key={item.id} className={category === item.id ? 'is-active' : ''} onClick={() => setCategory(item.id)}><Icon name={item.icon}/><span>{t(item.labelKey)}</span><em>{count}</em></button>;
                })}
              </nav>

              <div className="signal-grid">
                {filteredSignals.map((signal) => (
                  <SignalCard key={signalKey(signal)} signal={signal} favorite={favorites.includes(signalKey(signal))} onToggleFavorite={toggleFavorite} history={history} now={now}/>
                ))}
                {!filteredSignals.length && (
                  <div className="empty-signals"><Icon name="activity"/><strong>{signals.length ? t('explorer.none_match') : t('explorer.waiting')}</strong><p>{signals.length ? t('explorer.adjust') : t('explorer.valid_later')}</p></div>
                )}
              </div>
            </section>
          </section>
  );
}
