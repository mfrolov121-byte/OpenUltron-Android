# OpenUltron Android 0.4.0
Standalone market news and paper-trading prototype. Not a full port of upstream OpenUltron.

- Select GBP/JPY, EUR/USD, or USD/JPY and refresh to fetch dated publications directly from the relevant official central bank feeds. No account, token, quote provider, or broker.
- News is fetched on demand over HTTPS. News analysis runs locally with an optional compatible MediaPipe .task model; weights are not bundled. Without a model, the app still displays the sources, dates, and headlines.
- Trading is an isolated simulator. No orders, real money, price forecasts, or financial advice. Automatic series are demo-only and stop when the screen closes.
- Separate Android package `ru.max.openultron`; no dependency on Jarvis and no microphone or screen-control permissions.
- Download the debug APK archive from a successful GitHub Actions run. Handset testing is pending.

The market screen has persistent pair selection, a compact/expanded feed switch and an optional local-analysis toggle. Simulator controls are on a separate screen.
