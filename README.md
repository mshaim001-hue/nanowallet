# NanoWallet

**A private expense & income wallet built from your bank push notifications, read on-device by Gemini Nano through Firebase AI Logic hybrid inference.**

Built for the **#BuildHybridAI 2026** hackathon (Android). License: [Apache-2.0](LICENSE).

- Demo video (≤ 3 min, English): **https://youtu.be/sWHeb36u5o4** <!-- replace after YouTube upload -->
- Test build (APK): **https://github.com/mshaim001-hue/nanowallet/releases/download/v1.0/NanoWallet-v1.0.apk**

## The problem

People pay with many cards across several banks: Google Pay taps, Google Play and in-app purchases, subscriptions,
transfers, salary, cashback. Each bank app analyses only its own card, so nobody sees the whole picture. Classic
budgeting apps either need manual entry or bank-API/open-banking access (often not available, and a privacy risk).

## The solution

Every one of those events already produces a push notification on the phone. NanoWallet listens to those notifications,
turns each one into a structured transaction **with Gemini Nano on the phone**, and shows one dashboard across all
banks, cards and currencies: no bank login, no API keys, no account. The raw notification text stays on the device.
Only anonymised totals ever reach the cloud model, and only for the optional monthly insight.

**Who it's for:** anyone with more than one bank or card, especially in multi-bank markets (e.g. Kazakhstan: Kaspi,
Halyk, Freedom, Jusan; also Revolut and others). **Value:** a complete, private picture of where money goes, with zero setup.

Cash has no push, so the red **−** and green **+** buttons add cash expenses and income by hand (keypad, category,
note, date). They are stored next to the parsed pushes with a `MANUAL` badge and count in every total, the category
ring and the month insights.

## How it uses Firebase AI Logic (hybrid inference)

| Step | Where it runs | Firebase AI Logic mode |
|---|---|---|
| Capture bank pushes (`NotificationListenerService`), pre-filter money-looking ones | device, no AI | n/a |
| **Parse each notification → `@Generable ParsedNotification`** (amount, currency, merchant, category, card, income/expense) | **Gemini Nano on-device**; cloud Gemini only if the phone has no Nano | `PREFER_ON_DEVICE` |
| Strict privacy switch: notification text never leaves the phone | Gemini Nano only; local rules if Nano is missing | `ONLY_ON_DEVICE` |
| **"Analyze month"**: summary + insights + saving tip from **aggregates only** | cloud Gemini; falls back to Nano when offline | `PREFER_IN_CLOUD` |

* Every transaction and the insights card show a badge from the response's **`inferenceSource`**:
  `ON_DEVICE` (Nano), `IN_CLOUD` (cloud Gemini) or `RULES` (deterministic offline parser, used only if no model is reachable).
* Structured output uses `@Generable` + KSP (`firebase-ai-ksp-processor`) and `generateObject()`, the schema form supported on-device.
* Gemini Nano runs only in the foreground, so the listener just **queues** notifications in Room; the queue is parsed
  when the app is opened ("collect during the day, count when you look").
* Before any model call, card / account numbers, IBANs, phones and e-mails are masked (`Redactor`). That matters for the cloud fallback.
* "Analyze month" sends only totals per category / card / currency and top merchants, never raw notifications.
* On-device limits respected: one short single-turn prompt per notification (well under ~4000 input tokens), ≤200 output tokens.

## Code map

```
app/src/main/java/com/nanowallet/app/
  ai/HybridModels.kt         the three Firebase AI Logic models (PREFER_ON_DEVICE / ONLY_ON_DEVICE / PREFER_IN_CLOUD)
  ai/ParsedNotification.kt   @Generable structured output schema
  ai/TransactionParser.kt    notification -> transaction, reads inferenceSource, falls back to RuleBasedParser
  ai/InsightsAnalyzer.kt     "Analyze month" from aggregates
  ai/OnDeviceModelManager.kt checks / downloads Gemini Nano (AICore) at start
  ai/Redactor.kt             masks identifiers before any model call
  ai/RuleBasedParser.kt      deterministic offline last resort
  notif/BankNotificationListener.kt  NotificationListenerService -> on-device queue
  notif/MoneyFilter.kt       only money-looking notifications are kept (chats, OTP codes are ignored)
  data/                      Room: pending queue + transactions, WalletRepository (parsing loop)
  demo/DemoNotifications.kt  "Simulate": 16 realistic bank pushes (RU/EN, 5 banks, promo + OTP that must be ignored)
  ui/WalletScreen.kt         Compose + Material 3 main screen: period tabs, balance, category ring, list, AI cards
  ui/DonutChart.kt           Canvas ring chart (no chart library)
  ui/EntryScreen.kt          manual cash expense / income entry (Origin.MANUAL)
  ui/Categories.kt           shared category set (keys = the parser's Category enum)
app/src/debug|release/.../AppCheckSetup.kt   App Check: debug provider / Play Integrity
```

## Stack

Kotlin, Jetpack Compose (Material 3), Room, Firebase AI Logic `firebase-ai:18.2.0` +
`firebase-ai-ondevice:16.0.0-beta08` (Gemini Nano via ML Kit Prompt API / AICore), Firebase App Check, minSdk 26, targetSdk 36.

Gemini Nano runs on Android devices supported by AICore (see the Firebase AI Logic hybrid docs for the current list).
On other devices the same `PREFER_ON_DEVICE` calls go to cloud Gemini; with no network the deterministic rule parser keeps the app working.

## Architecture

```
bank push ─► BankNotificationListener ─► MoneyFilter ─► Room queue (on device)
                                                         │  app in foreground
                                                         ▼
                                     Redactor (mask card / IBAN / phone / e-mail)
                                                         ▼
          Firebase AI Logic hybrid model, InferenceMode.PREFER_ON_DEVICE (or ONLY_ON_DEVICE in strict mode)
            generateObject(ParsedNotification.firebaseAISchema())  ─► Gemini Nano on device
                                                                    └► cloud Gemini (fallback only)
                                                         ▼  (model unavailable/failed)
                                                  RuleBasedParser (RULES)
                                                         ▼
                              Room transactions ─► Compose dashboard (badge from inferenceSource)
                                                         ▼  "Analyze"
          aggregates only (totals per category / card / currency, top merchants)
          ─► Firebase AI Logic, InferenceMode.PREFER_IN_CLOUD ─► cloud Gemini (Nano when offline)
```

Firebase products used: **Firebase AI Logic** (`Firebase.ai(backend = GenerativeBackend.googleAI())`, Gemini Developer API backend,
`OnDeviceConfig`, `OnDeviceExtension`, `generateObject`, `generateContent`, `inferenceSource`) and **Firebase App Check**
(debug provider in debug builds, Play Integrity in release builds).

## Build

1. Android SDK (compileSdk 37) + JDK 17. `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.
2. Firebase setup: create an Android app `com.nanowallet.app` in your Firebase project, enable **Firebase AI Logic** (Gemini Developer API),
   download `google-services.json` into `app/` (git-ignored; a placeholder template is used if missing, so the project still compiles).
3. App Check: enforce it for Firebase AI Logic. Debug builds use the debug provider. Either register the token printed in logcat
   (`DebugAppCheckProvider: ... debug token: <uuid>`) under **App Check → Apps → Manage debug tokens**, or put a fixed one in
   `local.properties` as `nanowallet.appCheckDebugToken=<uuid>` and register that. **Never commit tokens.**
4. Optional `local.properties`: `nanowallet.cloudModel=gemini-3.5-flash-lite`, `nanowallet.inferenceMode=PREFER_ON_DEVICE`.

## Testing instructions (judges)

No account, login or bank connection is needed.

1. Download and install [`NanoWallet-v1.0.apk`](https://github.com/mshaim001-hue/nanowallet/releases/download/v1.0/NanoWallet-v1.0.apk)
   on an Android 8.0+ phone (allow "install unknown apps"). A phone with Gemini Nano (AICore) shows the on-device path; any other phone uses the hybrid fallback.
2. Open NanoWallet. On the empty ring tap **Run demo**: 16 realistic bank pushes (RU/EN, 5 banks, several cards, plus a promo and an OTP that must be ignored)
   are parsed and the category ring fills in. Each row carries a badge: `ON_DEVICE`, `IN_CLOUD`, `RULES` or `MANUAL`.
3. Real pipeline: **⋮ → Grant notification access** and enable NanoWallet in Android settings, then tap the **bell** icon
   (or **⋮ → Simulate 16 bank pushes**). The pushes are posted as real Android notifications, captured by the
   `NotificationListenerService`, queued and parsed.
4. Add cash with the red **−** / green **+** buttons (keypad, category, note, date).
5. Switch period (Day / Week / Month / Year / All, or swipe the ring) and tap **Analyze** for the insight built from aggregates only (needs network for the cloud model).
6. Toggle **Strict on-device mode** (privacy card): parsing then uses `ONLY_ON_DEVICE`, so notification text never leaves the phone.
7. **⋮ → Clear all data** resets the app.

Unit tests: `./gradlew testDebugUnitTest` (rule parser, money filter, redaction).

## Built during the hackathon

NanoWallet was created from scratch during the #BuildHybridAI submission period (first commit 29 Nov 2026); no pre-existing app code.
It uses only open-source libraries listed in `app/build.gradle.kts` and was built with the help of AI coding assistants.
