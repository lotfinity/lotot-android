# LoToTi UI — edit map

The WebView UI uses React/Vite. **Do not expand `src/main.jsx` again**: it only bootstraps the application.

| Change | Edit here |
| --- | --- |
| Page layout or actions | `src/screens/{Overview,Live,Ai,Health,More}Page.jsx` |
| App navigation, dialogs and onboarding switch | `src/App.jsx` |
| Telemetry state, native event listeners, AI orchestration | `src/hooks/useAppController.js` |
| Opt-in local AI conversation retention + tests | `src/aiConversation.js`, `src/aiConversation.test.js` |
| Next-step diagnostic planner and UI | `src/diagnosticJourney.js`, `src/components/DiagnosticJourney.jsx` |
| First-run setup | `src/components/OnboardingFlow.jsx` |
| Connection / services / appearance dialogs | `src/components/{Connection,Services,Appearance}Sheet.jsx` |
| Reusable gauges, health/drive cards, navigation | `src/components/{Telemetry,Overview}Widgets.jsx`, `Navigation.jsx` |
| Native JS bridge and event compatibility | `src/native/nativeBridge.js` |
| Scenarios and defaults | `src/config/appConfig.js` |
| Signal assessment / formatting | `src/utils/signalUtils.js` |
| Language strings | `src/i18n/{en,fr,ar-DZ}.js` (all languages must have matching keys) |
| CSS | `src/styles/01-06*.css`; **final readability/accessibility overrides** in `07-readability.css` |

Run from `lotot-ui/`: `npm test`, `npm run i18n:check`, and `npm run build`.
The build **regenerates** `androbd/src/main/assets/lotot/index.html` and `lotot.js`, embedding the CSS into HTML via `scripts/postbuild.mjs`. Commit both generated assets with source changes. Do not hand-edit generated assets.

Preserve read-only diagnostic approval, the separation of synthetic from real ECU evidence, and offline/unknown states. Test at narrow phone widths (360–412 px) in addition to JS tests before shipping.
