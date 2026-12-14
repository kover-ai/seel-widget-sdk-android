# Changelog

## Unreleased
- Docs: add a "Server-side provider (recommended)" README section and an example app `FakeHostProvider` (`USE_FAKE_PROVIDER` in `MainActivity`). Provider mode is added, key `configure` is deprecated, and a provider that throws from `send` or never answers is handled like a key-mode network failure (retry and timeout rules unchanged)
- Add `SeelHostProvider` configure (`SeelWidgetSDK.configure(context, provider[, environment])`): the host app's backend holds the Seel API key. This release only adds the types and configure; requests still use the key until the transport change lands
- Deprecate every `configure(..., String apiKey, ...)` overload on `SeelWidgetSDK` and `SeelClient`: keep the key on your server. A later configure call replaces the earlier mode (key or provider)
- Java callers passing a bare `null` as the second argument, `configure(ctx, null)`, now get an ambiguous-overload compile error; cast it, e.g. `configure(ctx, (SeelHostProvider) null)`
- Security: bump Retrofit and converter-gson to 2.12.0 so gson resolves to 2.13.1 (was 2.8.5, CVE-2022-25647)
- **Breaking (behaviour):** `SeelClient.loadConfiguration` no longer restores the API key. Security: API key is kept in memory only; it is no longer saved to SharedPreferences, and a key saved by earlier versions is deleted on `configure` / `loadConfiguration`. Call `configure` on every app start
- Security: `X-Seel-Api-Key` is redacted from DEVELOPMENT HTTP logs
- Networking: only network failures and 5xx responses are retried (up to 3 attempts, exponential backoff with jitter, about 10s cap per call); 4xx responses are returned at once (OkHttp itself replays a 408 once); event POSTs get no app-level retry (OkHttp's own stale-connection recovery stays on, and every event carries a fresh `event_id` for server dedupe)
- Callbacks from `SeelWidgetSDK.createEvents` and `SeelApiClient` are always delivered on the main thread, including validation errors
- Add optional `seel-widget-sdk-compose` artifact: `SeelWFPWidget` composable over `SeelWFPView`. The shopper's choice is hoisted to the caller and survives rotation, coverage is reported separately, a quote is only refetched when its content or `refreshKey` changes
- Dependencies: declare gson 2.13.1 directly as the floor; all dependencies stay plain version requirements so a host app's newer versions win. New `verifyPublishedDependencies` task (run by `check` and every publish task) fails on a strict pin or a gson floor below 2.13.1
- Add unit tests for retry policy, key storage, callback thread, quote parsing and the Compose wrapper

## Version 1.1.0
- Refine EBTH widget and info modal font weights, sizes, and formatting

## Version 1.0.20
- Add opt-out user config API (`POST /v1/ecommerce/user-configs/{user_id}`) aligned with iOS SDK

## Version 1.0.18
- Add locale-aware currency formatting (`FormatMoney`) aligned with iOS SDK
- Add widget style customization APIs: `setNormalBackgroundColor`, `setSelectedBackgroundColor`, `setDisabledBackgroundColor`, `setCornerRadius`, `setShowDisclaimer`
- Refactor brand-specific defaults with Provider Defaults pattern (OCP compliant)
- Fix disclaimer text duplication and background color not applying correctly
- Fix checkbox toggle not updating background color
- Harden error handling and extract UI strings to resources
- Update README with widget customization documentation

## Version 1.0.3
- Add brand-specific layout system (Provider + Factory pattern)
- Add EBTH brand layouts (widget, info modal, PDP banner)
- Add SeelCheckbox, SeelTooltipView, SeelPDPBannerView components
- Refactor SeelWFPView and SeelWFPInfoActivity to use layout providers
- Align required fields and UI with iOS SDK
- Add image assets to mipmap/

## Version 1.0.1
- Update configuration API

## Version 1.0.0
- Initial release
