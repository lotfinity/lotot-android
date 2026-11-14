import test from 'node:test';
import assert from 'node:assert/strict';
// The i18n module initializes from the browser environment at import time.
globalThis.window = {};
globalThis.document = { documentElement: { lang: 'en', dataset: {} } };
globalThis.localStorage = { getItem: () => null, setItem: () => {} };
const { readNativeOnboardingState } = await import('./appConfig.js');

function withPreviewState(nativeState, localComplete, run) {
  const previousWindow = globalThis.window;
  const previousStorage = globalThis.localStorage;
  globalThis.window = nativeState ? { LotoTNative: { getOnboardingState: () => nativeState } } : {};
  globalThis.localStorage = { getItem: (key) => key === 'lototi-onboarding-complete' ? localComplete : null };
  try { run(); } finally {
    if (previousWindow === undefined) delete globalThis.window; else globalThis.window = previousWindow;
    if (previousStorage === undefined) delete globalThis.localStorage; else globalThis.localStorage = previousStorage;
  }
}

test('browser preview respects completed onboarding saved locally', () => {
  withPreviewState(null, '1', () => assert.equal(readNativeOnboardingState().complete, true));
});

test('native onboarding state takes precedence when it has an explicit completion flag', () => {
  withPreviewState(JSON.stringify({ complete: false, current_version: 3 }), '1', () => {
    assert.deepEqual(readNativeOnboardingState(), { complete: false, current_version: 3 });
  });
});

test('missing native completion flag falls back to local onboarding state', () => {
  withPreviewState('{}', '1', () => assert.equal(readNativeOnboardingState().complete, true));
});
