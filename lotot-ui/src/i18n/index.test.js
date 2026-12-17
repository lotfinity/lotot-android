import test from 'node:test';
import assert from 'node:assert/strict';
globalThis.document = { documentElement: { lang: 'en', dataset: {} } };
globalThis.window = {};
const { t, setLanguage, getLanguageDirection } = await import('./index.js');
test('language switching changes text and direction without reloading', () => {
  setLanguage('fr-CA');
  assert.equal(t('appearance.language'), 'Langue');
  assert.equal(document.documentElement.dir, 'ltr');
  setLanguage('ar_DZ');
  assert.equal(document.documentElement.lang, 'ar-DZ');
  assert.equal(document.documentElement.dir, 'rtl');
  assert.equal(t('faults.definition_en'), 'التعريف بالإنجليزية');
  setLanguage('en');
  assert.equal(document.documentElement.dir, 'ltr');
});
test('missing sensor translations honor empty and native-label fallbacks', () => {
  for (const language of ['en', 'fr', 'ar-DZ']) {
    setLanguage(language);
    assert.equal(t('signal.unknown_pid', {}, ''), '');
    assert.equal(t('signal.unknown_pid', {}, 'Native sensor label'), 'Native sensor label');
    assert.equal(t('signal.unknown_pid', {}, '') || 'Native sensor label', 'Native sensor label');
    assert.equal(t('signal.unknown_pid'), 'signal.unknown_pid');
  }
});
test('diagnostic code and reading placeholders survive translation', () => {
  setLanguage('fr');
  assert.equal(t('temperature.normal_range', {min:70, max:105}), 'Plage normale : 70–105 °C');
  setLanguage('ar-DZ');
  assert.ok(t('temperature.normal_range', {min:70, max:105}).includes('70'));
  assert.equal(t('faults.type_P'), 'المحرك وناقل الحركة');
  assert.equal(getLanguageDirection('ar-DZ'), 'rtl');
});

test('remote translation updates override known keys, preserve bundled fallback and reject bad placeholders', async () => {
  const { acceptLocalization } = await import('./index.js');
  const { EN } = await import('./en.js');
  const { FR } = await import('./fr.js');
  const { AR_DZ } = await import('./ar-DZ.js');
  const dictionaries = { en: EN, fr: FR, 'ar-DZ': {...AR_DZ, 'generic.active':'نشط تجريبي'} };
  assert.equal(acceptLocalization({schema:1, revision:'a'.repeat(64), dictionaries}),true);
  setLanguage('ar-DZ');
  assert.equal(t('generic.active'),'نشط تجريبي');
  assert.equal(t('signal.unknown_pid',{},'Native label'),'Native label');
  assert.equal(acceptLocalization({schema:1, revision:'b'.repeat(64), dictionaries:{...dictionaries,'ar-DZ':{...AR_DZ,'temperature.normal_range':'broken'}}}),false);
  assert.equal(t('generic.active'),'نشط تجريبي');
  assert.equal(acceptLocalization({schema:1, revision:'a'.repeat(64), dictionaries}),false);
  assert.equal(acceptLocalization({schema:1, revision:'c'.repeat(64), dictionaries:{en:{'generic.active':'ACTIVE'},fr:{'generic.active':'ACTIF'},'ar-DZ':{'generic.now':'الآن'}}}),true);
  assert.equal(t('generic.active'),'نشط');
  assert.equal(t('generic.now'),'الآن');
  setLanguage('en');
});
