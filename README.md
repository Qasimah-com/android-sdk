# Qasimha Checkout for Android

New to Qasimha? Start with [Getting started](../../docs/getting-started.md).

`com.qasimha:checkout-android` presents a Qasimha hosted checkout from a merchant app and reports
the outcome. Your server creates the checkout session with a server SDK and hands the app a
`paymentUrl`; the SDK opens it (Custom Tab by default, an embedded WebView on request), watches
for the return to your app and gives you a typed result. It holds no secret key, makes no API
call with one, stores nothing and tracks nothing.

The optional `QasimhaPromoView` shows "split into 4 monthly payments of [symbol] 300" on product
and cart screens, fed by the public plans endpoint with your publishable key.

- Kotlin, minSdk 24, compileSdk 35, AndroidX only (`androidx.browser`, `androidx.appcompat`,
  `androidx.core`). No other runtime dependency.
- The equivalent of the web widget and the server SDKs' `merchantUrl` contract: the same three
  return URLs, the same `orderId` / `orderReferenceId` / `status` parameters.

## Minimum setup

Each item is **Required**; nothing else is needed to take a payment. The levels (**Required**,
**Conditional**, **Recommended**, **Optional**, **Do not send**) and the server side are in
[Integration requirements](../../docs/integration-requirements.md).

1. **Your server** creates the session with its secret key and `merchantUrl.success` and
   `.failure` (and `.cancel` if you want a separate one), returns `orderId`, `paymentUrl` and
   those URLs to the app, and later confirms the order with `orders.get`. The app never holds
   the secret key.
2. Add the dependency and the `qasimhaReturnScheme` manifest placeholder ([Install](#install)).
3. Make the return URLs open your app: App Links **or** a custom scheme
   ([Returning to your app](#returning-to-your-app)).
4. Launch the checkout with `paymentUrl` and the return URLs
   ([Starting a checkout](#starting-a-checkout)).
5. On every result, ask your server to read the order before you show "paid".

Optional, and safe to skip on a first integration: `MerchantUrl.cancel`, `presentation`,
`language`, `webViewAllowedHosts`, `QasimhaPromoView` (and its publishable key), product flavours
per environment.

## Install

Version 0.1.0 is not yet published to Maven Central. Build it from the integrations repository
that Qasimha shared with you; the library is the `:checkout` module of the Gradle project in
`mobile/android`. See [Installation](../../docs/installation.md) for every package.

### From Maven local

1. Publish the library to your local Maven repository (`~/.m2/repository`). It needs JDK 17 or
   later and the Android SDK (`local.properties` with `sdk.dir=`, or `ANDROID_HOME`):

   ```sh
   cd path/to/integrations-repository/mobile/android
   echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
   ./gradlew :checkout:publishToMavenLocal
   ```

   This writes `com/qasimha/checkout-android/0.1.0/` (AAR, POM, Gradle module metadata and a
   sources JAR).

2. Add `mavenLocal()` to your app's `settings.gradle.kts`:

   ```kotlin
   dependencyResolutionManagement {
       repositories {
           mavenLocal()
           google()
           mavenCentral()
       }
   }
   ```

3. Add the dependency to your app module:

   ```kotlin
   dependencies {
       implementation("com.qasimha:checkout-android:0.1.0")
   }
   ```

Maven local is per machine: every developer machine and CI runner has to run step 1 too.

### As a composite build

Alternatively, let Gradle build the library from source with your app. In `settings.gradle.kts`:

```kotlin
includeBuild("../integrations-repository/mobile/android") {
    dependencySubstitution {
        substitute(module("com.qasimha:checkout-android")).using(project(":checkout"))
    }
}
```

Keep the same `implementation("com.qasimha:checkout-android:0.1.0")` line. The included project
needs its own `local.properties` (or `ANDROID_HOME`), and brings its own Android Gradle Plugin
(8.11.1) and Kotlin (2.2.20) versions; if your app uses different versions and Gradle reports a
plugin conflict, use Maven local instead.

### Once published

```kotlin
dependencies {
    implementation("com.qasimha:checkout-android:0.1.0")
}
```

with `mavenCentral()` in your repositories.

### Manifest placeholder

**Required.** Add the manifest placeholder to your app module even if you use App Links (the library manifest
needs it to build; see [Returning to your app](#returning-to-your-app)):

```kotlin
android {
    defaultConfig {
        manifestPlaceholders["qasimhaReturnScheme"] = "myshop"
    }
}
```

## Configuration

[Configuration](../../docs/configuration.md) covers keys and environments for every package;
[Return URLs](../../docs/return-url-contract.md) gives the full return-URL rules.

### Keys and environments

- **No secret key in the app (Required).** Your server holds the secret key (`sk_test_…` or `sk_live_…`),
  creates the checkout session and returns the `paymentUrl` and the `merchantUrl` it used. The
  app passes both to `CheckoutOptions` unchanged. There is no environment setting for the
  checkout: the `paymentUrl` already points at the environment your server used.
- **Publishable key (Conditional: only if you use the promo view).** `QasimhaPromoView` needs a publishable key:
  `pk_test_…` for sandbox, `pk_live_…` for production. The environment follows the key prefix:

  | Environment | Key | API host |
  |---|---|---|
  | Sandbox | `pk_test_…` | `https://api-uat.qasimha.com` |
  | Production | `pk_live_…` | `https://api.qasimha.com` |

  Have your backend return the key, or set it per build. (Recommended) Build sandbox and production as
  separate product flavours, each with its own key and return scheme:

  ```kotlin
  android {
      buildFeatures { buildConfig = true }

      flavorDimensions += "environment"
      productFlavors {
          create("sandbox") {
              dimension = "environment"
              applicationIdSuffix = ".sandbox"
              manifestPlaceholders["qasimhaReturnScheme"] = "myshop-sandbox"
              buildConfigField("String", "QASIMHA_PUBLISHABLE_KEY", "\"pk_test_XXXXXXXX\"")
          }
          create("production") {
              dimension = "environment"
              manifestPlaceholders["qasimhaReturnScheme"] = "myshop"
              buildConfigField("String", "QASIMHA_PUBLISHABLE_KEY", "\"pk_live_XXXXXXXX\"")
          }
      }
  }
  ```

  ```kotlin
  promo.publicKey = BuildConfig.QASIMHA_PUBLISHABLE_KEY
  ```

  A per-build-type `buildConfigField` works the same way if you separate environments by build
  type instead. Use the sandbox key with a sandbox backend and the live key with a production
  backend.

### Return URLs

Use App Links (`https://shop.example/qasimha/return`, verified with `assetlinks.json`) or a custom
scheme (`myshop://qasimha/return`, from the `qasimhaReturnScheme` placeholder); both are set up
under [Returning to your app](#returning-to-your-app). Sandbox and production flavours can use
different schemes (above) or different App Link hosts (an intent filter in
`src/sandbox/AndroidManifest.xml`). Your server must create each session with the return URLs of
the build that asked for it. Whatever comes back, confirm the order on your server with
`orders.get` before showing "paid".

## Flow

1. Your server creates the session (`POST /pay/session/create` through a Qasimha server SDK) with
   `merchantUrl.success` and `merchantUrl.failure` (and `merchantUrl.cancel` if you want a
   separate one), and returns `paymentUrl` to the app.
2. The app calls `QasimhaCheckout` with the same URLs.
3. The shopper completes the journey; the hosted page navigates to one of your URLs with
   `orderId`, `orderReferenceId` and `status` appended.
4. The SDK detects that navigation, closes the presentation and reports `Success`, `Failure` or
   `Cancelled`.
5. **Your app asks your server, and your server asks Qasimha** (`GET /merchant/orders/{orderId}`)
   before anything is shown as paid or shipped. The return URL is a navigation, not a proof.

## Starting a checkout

Modern API (survives process death, recommended). This is the smallest call that works. `cancel`
is needed only when your server sent a cancel URL different from `failure`; `presentation` and
`language` are optional:

```kotlin
class CheckoutActivity : AppCompatActivity() {
    private val checkout = registerForActivityResult(QasimhaCheckoutContract()) { result ->
        when (result) {
            is CheckoutResult.Success -> confirmWithMyServer(result.orderId)
            is CheckoutResult.Failure -> showFailure(result.status)
            CheckoutResult.Cancelled -> showCart()
        }
    }

    fun pay(paymentUrl: String) {
        checkout.launch(
            CheckoutOptions(
                paymentUrl = paymentUrl,
                merchantUrl = MerchantUrl(
                    success = "https://shop.example/qasimha/return?order=1001",
                    failure = "https://shop.example/qasimha/return?order=1001",
                ),
            ),
        )
    }
}
```

Callback API:

```kotlin
QasimhaCheckout.start(activity, options) { result -> /* same handling */ }
```

The callback lives in memory; if Android kills the process while the checkout is open it is lost
and the checkout simply ends. Prefer the contract.

Java:

```java
QasimhaCheckout.start(this, options, result -> { /* ... */ return Unit.INSTANCE; });
```

### `CheckoutOptions`

| Parameter | Required | Rule |
|---|---|---|
| `paymentUrl` | **Required** | Absolute `https` URL from your server. The SDK appends `lang=` from `language`. |
| `merchantUrl.success` / `.failure` | **Required** | Absolute, no fragment, at most 1024 characters. Either `https` with a host, or a custom app scheme of at least 3 characters (`myshop://qasimha/return`). `http`, `javascript`, `data`, `file`, `blob`, `vbscript`, `intent`, `content`, `android-app` and `about` are refused. Pass exactly the values you sent when creating the session. |
| `merchantUrl.cancel` | **Conditional**: required when your server sent a cancel URL different from `failure`; otherwise leave it out (default: `failure`) | Same rules. |
| `webViewAllowedHosts` | **Conditional**: required in practice with `WEB_VIEW`, where the journey stops at any host not listed; ignored with `CUSTOM_TAB` (default empty) | Extra hosts the embedded page may navigate to (PSP, Nafath). Exact host names, or `*.example.com` for every subdomain (never the apex). |
| `presentation` | **Optional** (default `CUSTOM_TAB`) | `CUSTOM_TAB` or `WEB_VIEW`. |
| `language` | **Optional** (default `"ar"`) | `"ar"` or `"en"`. |

A value that breaks a rule throws `IllegalArgumentException` from the constructor.

### `CheckoutResult`

| Result | Meaning |
|---|---|
| `Success(orderId, orderReferenceId)` | The return URL said `status=confirmed` and carried an `orderId`. Confirm it server-side. |
| `Failure(status, orderId, orderReferenceId)` | `status` is `declined`, `expired` or `failed` from the checkout, or an SDK status: `ssl_error` (WebView TLS failure), `network_error` (WebView could not reach the page), `no_browser` (no browser installed for the Custom Tab), `malformed` (`confirmed` without an `orderId`), `unknown` (no status on a success/failure URL). Any other status string is passed through lowercased. |
| `Cancelled` | `status=cancelled`, the cancel URL without a status, the shopper closed the Custom Tab, or pressed back out of the WebView. |

`cancel` defaults to `failure` when omitted, as on the server. The shopper who cancels then
returns on the failure URL: the result is `Cancelled` only when that URL carries
`status=cancelled`, and any other status on it is a `Failure`.

`Success` is never produced without an `orderId`, so `confirmed` on a URL that lacks one surfaces
as `Failure("malformed")`. Do not show "paid" on any result; the server confirmation decides.

What the app must do with the result:

| Result | Required |
|---|---|
| `Success` | **Required**: send `orderId` to your server; show "paid" only when your server says the order is `Confirmed`. |
| `Failure` | Show "not completed". **Recommended**: confirm with your server when you have an `orderId`. |
| `Cancelled` | Return to the cart. **Recommended**: confirm with the `orderId` your server returned at session creation; a payment can complete even when the return link was lost. |

## Custom Tab or WebView

**`Presentation.CUSTOM_TAB` (default).** The hosted checkout opens in the system browser sheet
(Chrome Custom Tabs, or the default browser). The shopper gets the platform's TLS, autofill and
cookie isolation, and the journey's third-party pages (PSP hosted payment, Nafath app switch, App
Links into the Qasimha app) work as in a browser. When the sheet is closed without returning to
your app the result is `Cancelled`. Use this unless you have a reason not to.

**`Presentation.WEB_VIEW` (opt-in).** `QasimhaCheckoutActivity` hosts a hardened `WebView`:

- JavaScript and DOM storage on; file access, content access, geolocation, multiple windows and
  zoom off; mixed content never allowed; no `addJavascriptInterface`; Safe Browsing on;
  third-party cookies off; camera/microphone and geolocation prompts denied.
- Navigation allow-list: the `paymentUrl` host, the `https` hosts of your return URLs and
  `webViewAllowedHosts`. Only `https` is ever loaded; anything else (including `http`,
  `intent://` and app-switch schemes) is dropped silently, so a Nafath **app** hand-off does not
  work here (the Nafath web flow does when its host is allow-listed).
- A TLS error cancels the request and ends the checkout with `Failure("ssl_error")`; HTTP basic
  auth prompts are cancelled; a main-frame connection failure ends with `Failure("network_error")`.
- Back goes back in the page history, then ends with `Cancelled`.
- The return URLs are intercepted inside the WebView, so App Links and custom schemes
  need no manifest work in this mode.

## Returning to your app

Only `CUSTOM_TAB` needs this: the browser has to bring the shopper back into your app. Two
supported ways; one of them is required.

| Entry | Required |
|---|---|
| `manifestPlaceholders["qasimhaReturnScheme"]` in the app module | **Required** in every build, in both presentation modes and with both kinds of return URL |
| Verified `https` intent filter on `QasimhaReturnActivity` or on your own activity, and `assetlinks.json` on the return host | **Conditional**: required when your return URLs are `https` and you use `CUSTOM_TAB` |
| `QasimhaCheckout.handleReturn(uri)` from your activity's `onNewIntent` | **Conditional**: required when the `https` intent filter is on your own activity |
| Return URLs of the form `<scheme>://qasimha/...` | **Conditional**: required when you use a custom scheme; the host must be `qasimha` |
| App Links rather than a custom scheme | **Recommended** for production |

### (a) App Links (`https`, recommended)

Your return URLs are pages on your own domain that are verified App Links into your app. Either
let the library's receiver handle them by adding an intent-filter to it in your manifest (the
manifest merger merges by activity name):

```xml
<activity android:name="com.qasimha.checkout.QasimhaReturnActivity">
    <intent-filter android:autoVerify="true">
        <action android:name="android.intent.action.VIEW" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.BROWSABLE" />
        <data android:scheme="https" android:host="shop.example" android:pathPrefix="/qasimha/return" />
    </intent-filter>
</activity>
```

or keep the link on your own activity and forward it:

```kotlin
override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    val data = intent.data ?: return
    if (!QasimhaCheckout.handleReturn(data)) handleMyOwnDeepLink(data)
}
```

`handleReturn` returns `false`, doing nothing, when no checkout is open or the URL is not one of
its return URLs, so your other deep links keep working. Publish `assetlinks.json` for the domain
as usual; an unverified link opens in the browser instead of your app, and the checkout ends as
`Cancelled` when the shopper closes the sheet.

### (b) Custom scheme

Set the placeholder and use `<scheme>://qasimha/...` return URLs:

```kotlin
manifestPlaceholders["qasimhaReturnScheme"] = "myshop"
```

```kotlin
MerchantUrl(
    success = "myshop://qasimha/return",
    failure = "myshop://qasimha/return",
    cancel = "myshop://qasimha/cancel",
)
```

The library's `QasimhaReturnActivity` is registered for `myshop://qasimha` only, so the rest of
your scheme is untouched. Custom schemes are not verified by the OS: another app can register the
same scheme and receive the return URL (which carries only the order id, the reference and the
status — never a secret, and never a proof of payment). `https` App Links are the secure choice.

If your app kept the placeholder for App Links only, set it to something unique (for example your
application id); leaving the custom-scheme receiver registered is harmless.

### How the return reaches the SDK

`QasimhaCustomTabActivity` (`singleTask`, translucent) launches the tab; the return activity starts
it again with `CLEAR_TOP | SINGLE_TOP`, which closes the browser sheet on top of it and delivers
the URL through `onNewIntent`. If the process was killed while the sheet was open there is no
pending checkout: the App Link arrives at your activity as a normal deep link with `orderId`,
`orderReferenceId` and `status` in the query, and your server can still confirm the order.

## On-site messaging: `QasimhaPromoView`

```xml
<com.qasimha.checkout.QasimhaPromoView
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    app:qasimhaAmount="1200"
    app:qasimhaLang="ar" />
```

```kotlin
promo.publicKey = BuildConfig.QASIMHA_PUBLISHABLE_KEY
promo.amount = "300.50"
promo.lang = "en"
promo.textView.textSize = 16f
promo.refresh()
```

The view is **Optional**. When you use it:

| Attribute / property | Required |
|---|---|
| `app:qasimhaPublicKey` / `publicKey` | **Required** (the view stays hidden without a valid key) |
| `app:qasimhaAmount` / `amount` | **Required** (the view stays hidden without a valid amount) |
| `app:qasimhaLang` / `lang` | **Optional** (default `ar`) |
| `textView` styling, `refresh()` | **Optional**; call `refresh()` after changing the text size |

The key can also be set in the layout with `app:qasimhaPublicKey`; setting it from code keeps
the sandbox and production keys in the build configuration.

- Calls `GET {api}/api/v1/widget/plans?amount=1200.00&currency=SAR&lang=ar` with header
  `X-Public-Key`, a 5-second timeout, no redirects, no cookies, response capped at 64 KB. The
  host follows the key prefix: `pk_live_` → `https://api.qasimha.com`, `pk_test_` →
  `https://api-uat.qasimha.com`.
- Renders the first plan the API returns as "قسّمها على 4 دفعات شهرية بقيمة [symbol] 300" /
  "Split into 4 monthly payments of [symbol] 300". Money is the riyal **symbol** (a vector
  drawable tinted with the text colour) to the **left** of the number inside a left-to-right
  isolate, in Arabic and English alike; Latin digits, thousands separator, halalas only when
  non-zero. The word ريال, the codes SAR/SR and U+FDFC never appear on screen (the accessibility
  description spells the currency for screen readers).
- Fails closed — the view is `GONE` with no text — when the key is not `^pk_(test|live)_[A-Za-z0-9]+$`,
  the amount is not `^\d{1,9}(\.\d{1,2})?$` and greater than zero, the request fails, times out
  or is not 2xx, the envelope has `success != true` or `currency != "SAR"`, `plans` is empty, or
  the amount is outside `[minAmount, maxAmount]`. It never invents a number.
- Nothing is cached; every attribute change re-fetches. Style through `textView`; the symbol is
  sized from the text size at render time, so call `refresh()` after changing it.

## ProGuard / R8

The AAR ships `consumer-rules.pro`, which keeps the public API (`com.qasimha.checkout.*` and the
`CheckoutResult` subclasses) and lets R8 shrink and obfuscate the internals with the rest of your
app. Nothing in the SDK uses reflection. No mapping file or crash report ever leaves your app
through the SDK.

## Permissions and privacy

The library manifest adds `android.permission.INTERNET` and nothing else. No storage, no
analytics, no device fingerprinting, no advertising id, no certificate pinning (TLS validation is
the platform's). The WebView shares your app's WebView cookie jar as any WebView does; the SDK
does not read or persist it.

## Compliance notes

- **PCI DSS:** no card data passes through the SDK or your app; payment happens on the hosted
  page and its PSP. A merchant using this SDK stays in SAQ-A scope.
- **Application shielding:** root detection, anti-tamper, anti-hooking and RASP are your app's
  decision and are recommended for apps that take payments. The SDK does not perform them and
  holds nothing that would need them.
- **Confirm on your server:** the return URL can be typed by anyone. Fulfil only after
  `GET /merchant/orders/{orderId}` reports the order as paid.

## Example app

`example/` is a merchant app with a text field for `paymentUrl` (created by your server; the app
never embeds a secret key), a Custom Tab / WebView switch, the result text, and a promo view fed by
a publishable key you type in. Its return URLs use the custom scheme `qasimhaexample://qasimha/...`.

## Development

```
./gradlew :checkout:assembleRelease :checkout:testReleaseUnitTest :example:assembleDebug
./gradlew :checkout:lintRelease
./gradlew :checkout:publishToMavenLocal
```

`local.properties` with `sdk.dir=` is required and git-ignored. Unit tests are plain JVM tests
(no emulator, no Robolectric) covering return-URL matching and parsing, the navigation allow-list,
option validation, money formatting, promo copy and the fail-closed behaviour of the plans client.

## Reporting a vulnerability

Report privately to Qasimha Integration Support (customercare@qasimha.com). Do not open a public
issue.
