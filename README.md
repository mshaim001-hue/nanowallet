# NanoWallet

**A private expense & income wallet built from your bank push notifications, read on-device by Gemini Nano.**

Built for the **#BuildHybridAI** hackathon (Firebase AI Logic hybrid inference). License: Apache-2.0.

Every card payment, transfer, salary and cashback already sends you a push from Kaspi, Halyk, Freedom,
Jusan, Revolut and so on. People with several banks and cards never see the whole picture. NanoWallet listens to those
notifications, turns each one into a structured transaction **with Gemini Nano on the phone**, and shows
one dashboard across all banks and cards. The raw notification text stays on the device.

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

Gemini Nano is available on supported devices (e.g. Pixel 9/10, Galaxy S25 series). Elsewhere the same calls go to cloud Gemini.

## Build

1. Android SDK + JDK 17. `./gradlew assembleDebug`
2. Firebase setup: create an Android app `com.nanowallet.app` in your Firebase project, enable **Firebase AI Logic** (Gemini Developer API),
   download `google-services.json` into `app/` (git-ignored; a placeholder template is used if missing).
3. App Check: enforce it for Firebase AI Logic. Debug builds use the debug provider. Either register the token printed in logcat
   (`DebugAppCheckProvider: ... debug token: <uuid>`) under **App Check → Apps → Manage debug tokens**, or put a fixed one in
   `local.properties` as `nanowallet.appCheckDebugToken=<uuid>` and register that. **Never commit tokens.**
4. Optional `local.properties`: `nanowallet.cloudModel=gemini-3.5-flash-lite`, `nanowallet.inferenceMode=PREFER_ON_DEVICE`.

## Try it

1. Install, tap **Grant notification access**, enable NanoWallet.
2. Tap **Simulate** (bell icon in the header): 16 demo bank pushes are posted as real notifications, captured by the listener and parsed.
3. Add some cash with **−** / **+**, pick a period (Day / Week / Month / Year / All, swipe the ring to step) and tap **Analyze month**.
4. Toggle **Strict on-device mode** to guarantee nothing leaves the phone.

Unit tests: `./gradlew testDebugUnitTest` (rule parser, money filter, redaction).
