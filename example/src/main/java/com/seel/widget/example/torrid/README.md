# Torrid Checkout+ template (Android)

A working starting point for Torrid's bag and checkout screens: a Torrid-branded Seel card on the bag, a checkbox card on checkout, a read-only card on review, and the Checkout+ / Checkout button pair. Take it, change the look, wire your own navigation. Nothing here needs Seel to change for you to iterate on colours, fonts, layout or spacing.

## 1. What this folder holds

Meant to copy into your app:

| File | What it is |
|---|---|
| `TorridTheme.kt` | `TorridTheme.make()`: the Torrid `SeelTheme` and Checkout+ button copy. Also `TorridCardParts`, small view helpers both cards share. |
| `TorridCartCardLayout.kt` | Bag card: header band, one row per benefit, "Learn more", "Powered by Seel". A `WFPWidgetLayoutProvider`. |
| `TorridCheckoutCardLayout.kt` | Checkout card, `Mode.CHECKBOX` or `Mode.READ_ONLY`. A `WFPWidgetLayoutProvider`. |
| `TorridBagState.kt` | `TorridBagState` holder (the one source of truth for opted-in), `SeelWFPView.bindTo` / `mirrorInto` / `mirrorShownQuoteOnly`, and `toBundle` / `torridBagStateFrom` for saved state. |
| `res/drawable/ic_torrid_*.xml` | `ic_torrid_returns`, `ic_torrid_extra_days`, `ic_torrid_shipping` (benefit icons) and `ic_torrid_checkmark` (checkbox tick). Vectors, tinted in code. |

Reference only (shows how the pieces connect; replace with your real screens):

| File | What it is |
|---|---|
| `TorridScreens.kt` | Compose bag and checkout screens, `TorridCard` (hosts `SeelWFPView`), `TorridReviewCard` (read-only, drawn from the holder), a scenario picker for offline demos. |
| `TorridTemplateActivity.kt` | Activity wiring the screens together, and `TorridTemplateViewModel`, which owns the holder. |
| `TorridFixtures.kt` | A canned quote and request. Drop or replace it: it carries placeholder copy, not real policy copy. |

## 2. Requirements

- SDK: the first release after 1.1.0 that includes `SeelCheckoutPlusView` (Seel will confirm the version). 1.1.0 does not have it.
- Artifacts: `com.seel.widgetsdk:seel-widget-sdk` (views, theme, layout providers, `SeelCheckoutPlusView`) and, because the template screens are Compose, `com.seel.widgetsdk:seel-widget-sdk-compose` (`SeelCheckoutPlus`). View-only apps skip the Compose artifact.
- minSdk 24. Java 17.
- Compose: the SDK's Compose artifact needs runtime and ui 1.5.4 or newer; the example also uses `compose.foundation` 1.5.4 and `activity-compose` 1.8.0. A newer Compose in your app is fine.
- Experimental: `SeelTheme`, `SeelCheckoutPlusCopy`, `SeelCheckoutPlusState`, `SeelCheckoutPlusView`, `SeelCheckoutPlus`, `setLayoutProvider` and `setInfoLayoutProvider` are marked experimental. They can change before the next minor release, so pin the SDK version and read the changelog when you bump it.

```gradle
dependencies {
    implementation 'com.seel.widgetsdk:seel-widget-sdk:<version>'
    implementation 'com.seel.widgetsdk:seel-widget-sdk-compose:<version>'
}
```

## 3. Copy it in

You do not have access to Seel's repository, so Seel sends you this folder. A fork works too if Seel grants access later.

1. Copy the Kotlin files (except fixtures and the example screens if you have your own) into a package in your app module and change the `package` line.
2. Copy `ic_torrid_*.xml` into your `res/drawable`. The layouts reference them as `R.drawable.ic_torrid_*`, so fix the `import ...example.R` line to your own `R`.
3. Before you delete `TorridFixtures`, replace its two uses in `TorridBagState`: pass your real cart subtotal instead of the `TorridFixtures.BAG_SUBTOTAL` default, and return your own message instead of `TorridFixtures.mixedCartReason(productName)`. Real screens use the quote the SDK fetches, not the fixture. If you copy the reference screens too, `TorridCard` in `TorridScreens.kt` also builds its request from the fixture; give it your own `QuotesRequest`.
4. Configure the SDK once at startup, before any screen shows a card (`SeelWidgetSDK.getInstance().configure(context, apiKey)`). The example activity finishes itself when the SDK is not configured, which also covers process restore.

## 4. Theme

`TorridTheme.make()` starts from the defaults and overrides tokens through the real builder:

```kotlin
SeelTheme.defaultTheme().toBuilder()
    .setAccent(0xFF5B4CDB.toInt())
    .setPrimaryButtonBackground(0xFF222222.toInt())
    .setCardCornerRadiusDp(2f)
    .setButtonCornerRadiusDp(2f)
    .setTitleTypeface(Typeface.DEFAULT_BOLD) // BRAND FONT: Torrid swaps in its own Typeface here
    .setTitleTextSizeSp(14f)
    .build()
```

Other setters: `setPrimaryButtonText`, `setSecondaryButtonBackground`, `setSecondaryButtonText`, `setSecondaryButtonBorder`, `setDisabledButtonBackground`, `setDisabledButtonText`, `setTextPrimary`, `setTextSecondary`, `setCardBackground`, `setCardHeaderBackground`, `setCardBorder`, `setLink`, and a `Typeface` plus `TextSizeSp` pair for each of title, body, caption, button title and button subtitle.

Brand font: replace the marked `setTitleTypeface` line, and set the body, caption and button setters the same way, for example `.setBodyTypeface(ResourcesCompat.getFont(context, R.font.torrid_sans)!!)`. `R.font.torrid_sans` is a placeholder: add your own font file under `res/font` and use its name (`context` is any `Context`). Both cards and the button view read fonts from the theme, so one place changes everything.

Button copy is part of the theme too. Placeholders are filled live from the state:

```kotlin
.setCheckoutPlusCopy(
    SeelCheckoutPlusCopy.Builder()
        .setPrimaryTitle("CHECKOUT+ | {total}")
        .setPrimarySubtitle("{subtotal} + {price} {name}")
        .setDisabledTitle("CHECKOUT+")
        .setSecondaryTitle("CHECKOUT | {subtotal}")
        .build()
)
```

Two constants are example-only and live in `TorridTheme`, not in the SDK: `CHECKOUT_CARD_BACKGROUND` (the tinted checkout card fill) and `CHECKBOX_BORDER` (unchecked box outline). Change them freely.

Contrast rule when you change colours: 4.5:1 for text against its background, 3:1 for non-text (borders, the checkbox outline, focus). The disabled button grey is darker than Figma's because the Figma grey fails 4.5:1 against white text.

## 5. Layout providers

A layout provider replaces the built-in card. The interface is `WFPWidgetLayoutProvider` (`com.seel.widget.ui.layout`):

```kotlin
interface WFPWidgetLayoutProvider {
    fun buildLayout(container: ViewGroup, actions: WFPWidgetLayoutActions)
    fun updateLayout(container: ViewGroup, data: WFPWidgetLayoutData)
    fun defaults(): WFPWidgetDefaults
}
```

What you receive:

- `actions.onInfoTapped` (`Runnable`): call it from "Learn more" to open the SDK's info screen.
- `actions.onToggleChanged.onChanged(isOn)`: ask the SDK to flip opt-in. Pass the opposite of the current state.
- `actions.onDisabledTapped` (`Runnable`): for disabled states, unused by the Torrid cards.
- `data.quoteResponse` (`QuotesResponse?`), `data.isLoading`, `data.isToggleOn`, `data.isShowDisclaimer`, `data.toggleStyle`.

To change a card, edit `updateLayout` (what shows) or `buildLayout` (the view tree). Before `buildLayout` the SDK resets the card view itself to plain (visible, no padding, no background, alpha 1, no click listener), so style the container in your provider rather than relying on what the built-in layout left. Keep `updateLayout` idempotent: the SDK calls it on every change, and it is the only place that should read `data`.

Inject it on the view, before `setup`:

```kotlin
SeelWFPView(context).apply {
    setLayoutProvider(provider)   // recomposition passes the same instance, so a repeat call must not rebuild
    bindTo(state)
    setup(request, null)
}
```

Use one provider instance per `SeelWFPView`, because a released view can still run `refreshLayout()` when a late quote lands. In Compose, create the provider inside the card's `AndroidView` factory (as `TorridCard` does with its `newProvider` lambda) so recomposition does not create a new one and no two views share one. `setInfoLayoutProvider(...)` does the same for the info screen opened by "Learn more"; the template sets `TorridInfoLayout`, a pop-out card over a dimmed backdrop (tap outside or the close icon dismisses) in the Torrid design: TORRID wordmark header, title, covered rows, two tiles, Privacy/Terms and "Powered by Seel". Its covered rows are server-driven from `extra_info.coverage_details_text` (`"Title\nCaption"` per entry, entries from index 1 because entry 0 is the checkout card body) with a code fallback when the entries are absent or malformed; the header title (`<widget_title> for <price>`) is server-driven from `extra_info.widget_title`, with the code default "Worry-Free Purchase®" only when there is no quote at all (a quote without `widget_title` shows the SDK default name, "Protection for <price>", because `TorridTheme.make()` sets no default product name); the two tiles, the TORRID wordmark text, tagline and icons are code-owned. It has no opt-in button. Other brands keep the SDK's full-screen default.

Accessibility the cards already meet, keep it when you edit: every tap target at least 48dp (checkbox, "Learn more"; the checkout card body that holds "Learn more" has a 48dp minimum height so short coverage copy cannot shrink it), the checkbox is a real `CheckBox` with a content description and checked state, "Powered by Seel" at least 9sp (the checkout card uses a 9sp corner caption as in Figma, the cart card 10sp), and the body text carries an accessibility action named "Learn more" because TalkBack reads that text as one node.

## 6. Checkout+ and Checkout buttons

In Compose use `SeelCheckoutPlus`; in views use `SeelCheckoutPlusView` (`setTheme`, `setState`, `setOnCheckoutPlusClickListener`, `setOnCheckoutClickListener`).

```kotlin
SeelCheckoutPlus(
    state = state.checkoutPlusState(),
    onCheckoutPlus = { state.setOptedIn(true); onNavigate() },
    onCheckout = { state.setOptedIn(false); onNavigate() },
    // AndroidView wraps its content by default, which shrinks the buttons to their label width.
    modifier = Modifier.fillMaxWidth(),
    theme = theme,
)
```

`SeelCheckoutPlusState` is built by `TorridBagState.checkoutPlusState()` from `setSubtotal`, `setCurrency`, `setQuotePrice`, `setLoading`, `setProductName`, `setOptedIn`, `setEligible` and `setIneligibleReason`. The view only reflects it and reports taps: it never navigates, never calls the network and never changes opted-in. A disabled Checkout+ ignores taps.

One source of truth for opted-in. `TorridBagState` owns it:

- The SDK card reports the shopper's tap through `setOptedInCallback`. `mirrorInto` always copies the quote into the holder, but copies opted-in only when the callback carries a usable quote (accepted, with a finite price; `TorridCardParts.isUsable`): the SDK also reports a forced `false` on a quote error, a rejected quote or a tap while loading, and that is not the shopper's choice. The holder's price is null without an accepted quote, so coverage drops from every label anyway and comes back with the next accepted quote.
- `mirrorInto` then pushes the holder's answer back with `setToggleState` in case the holder refused (for example a mixed cart), and once more on the next main-thread turn, because the info screen's "Opt in" sets the SDK toggle after the callback returns.
- The holder pushes to the card with `setToggleState(state.optedIn)` (done in the `update` block of `TorridCard`).
- The SDK view starts opted in, so `bindTo` calls `setToggleState(state.optedIn)` before `setup`. Without that, the first quote would opt the shopper in.
- `TorridCard` clears the callback in `onRelease` when the card really leaves the screen, so a quote still in flight on it cannot write into the holder. When the release comes from a configuration change (`isChangingConfigurations`) it calls `mirrorShownQuoteOnly` instead, because the SDK's info screen is translucent: a rotation with it open recreates your activity underneath, and its "Opt in" still reaches the holder through the old card. That callback mirrors only a report carrying the quote the card showed (the info screen passes that same object), so a request that lands late on the old card, which carries a new response, cannot undo a choice made on the new card.
- Only the checkbox card hosts a `SeelWFPView` on the checkout screen. The read-only review card (`TorridReviewCard`) draws the holder's quote and opted-in through the same layout provider, so there is one quote request and one writer.
- `TorridTemplateViewModel` owns the holder, so the same instance survives rotation. That matters because the SDK's info screen keeps the opening card's callback across a rotation (and `TorridCard` does not clear it on a configuration change), and that callback writes into the holder it was bound to. For process death the ViewModel saves the subtotal and the shopper's choices through `SavedStateHandle` (`toBundle` / `torridBagStateFrom`). The quote is not saved; it is fetched again.

The host owns navigation. The buttons only call your lambdas. Labels are computed live from the state every time it changes (`{total}` is subtotal plus price in `BigDecimal`), so do not cache button text.

## 7. Server-driven vs code-owned

Comes from the quote (ask Seel to change it, do not patch it in the app):

| Source | Used for |
|---|---|
| `quote.price`, `quote.currency` | Every price shown, including the Checkout+ label. |
| `extra_info.widget_title` | Product name in titles, button copy and the info screen header. |
| `extra_info.widget_disclaimer` | Disclaimer line in the bag card header. |
| `extra_info.display_widget_text` | Benefit rows in the bag card. Each entry is `"Title\nCaption"`, split on the first newline. |
| `extra_info.coverage_details_text` (icons) | Server rows get icons by position: defective, not delivered, delayed, shipping, calendar, then a checkmark for every row after the fifth. Config must keep the rows in that order. |
| `extra_info.coverage_details_text` | Entry 0 is the checkout card body. Entries from index 1 are the info screen's covered rows, each `"Title\nCaption"` split on the first newline; malformed entries are skipped and, with no valid row, the info screen shows its code fallback. |

Convention for `coverage_details_text`: entry 0 is the checkout card body and entries 1 and up are `"Title\nCaption"` rows. The other SDK layouts (default, EBTH) render every entry as a coverage item, and today's real quotes carry short coverage phrases with no newline (for example "Lost in-transit"), so Torrid's server config must follow this convention before server rows show; until then the info screen shows its code fallback.

UI labels are code, not server-driven: "What's covered", "Privacy Policy", "Terms of Service", "Learn more" and "Powered by Seel".

Torrid owns: colours, fonts, corner radii, layout, spacing, icons, the info screen's two tiles, TORRID wordmark text, tagline and fallback covered rows, button copy templates, the eligibility rule and its message, and navigation.

## 8. Do not

- Hardcode prices, totals or price labels. Format the quote's price with `FormatMoney` and let the copy templates fill `{price}`, `{subtotal}` and `{total}`.
- Hardcode figures ($6.00, 90 days, the eligibility sentence) in the cards: card copy comes from `extra_info`. The info screen's covered rows are the only policy copy kept in code, a fallback shown only when `coverage_details_text` has no valid entries from index 1; the fixture's figures are placeholders.
- Keep a second opted-in flag next to `TorridBagState.optedIn`.
- Call `SeelWFPView.setCornerRadius` while these layouts are in use. It replaces the card background and drops the fill and border; set the radius with `setCardCornerRadiusDp` in the theme instead.
- Show Checkout+ when the quote is not usable. The holder's `price` is null unless the quote is accepted, has a finite price and is not loading, and the cards hide any other quote through the same `TorridCardParts.isUsable` rule (the cart card shows a spinner while loading with no quote yet). The checkout checkbox is disabled while a quote loads or when there is no usable one, because the SDK refuses an opt-in then.

## 9. Screenshots

The example module has Paparazzi golden images for the bag, checkout, review and button states (`example/src/test/java/com/seel/widget/example/torrid`). If you keep those tests, run the two tasks as separate commands:

```
./gradlew :example:verifyPaparazziDebug
./gradlew :example:testDebugUnitTest
```

After an intended visual change, re-record the goldens with the Paparazzi record task and review the image diff.
