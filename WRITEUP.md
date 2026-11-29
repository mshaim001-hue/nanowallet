# How NanoWallet uses Firebase AI Logic hybrid inference

NanoWallet is a private expense and income wallet built from bank push notifications. A `NotificationListenerService` (`BankNotificationListener`) captures incoming notification text on the device. A local pre-filter (`MoneyFilter`) drops chats, OTP codes, and promos, so only money-looking messages are queued on-device in Room.

The thesis is on-device first: Gemini Nano, via Firebase AI Logic hybrid inference, parses each notification into a structured transaction on the phone. Unredacted bank text is never sent off the device. Cloud Gemini is a fallback for parsing when Nano is unavailable, and the preferred model for monthly insights, used only on aggregates. Target devices are Android phones with Gemini Nano available through AICore; on any other phone the same `PREFER_ON_DEVICE` call transparently uses cloud Gemini. The submitted test build is a debug APK with Firebase App Check in debug mode and a registered debug token (accepted by the hackathon rules); the token is never committed to the repository.

Dependencies are `firebase-ai:18.2.0` and `firebase-ai-ondevice:16.0.0-beta08`, using the Gemini Developer API backend (`Firebase.ai(backend = GenerativeBackend.googleAI())`). No API key is embedded in the app.

## How hybrid inference is used

Three Firebase AI Logic models are configured in `HybridModels`, each with an `OnDeviceConfig` whose inference mode matches the job:

- **Parsing (default).** `TransactionParser` calls `generateObject()` on a `@Generable` data class, `ParsedNotification`. KSP (`firebase-ai-ksp-processor`) generates `ParsedNotification.firebaseAISchema()`. The schema is one short object: transaction flag, direction, amount, currency, merchant, category, and account. Default mode is `InferenceMode.PREFER_ON_DEVICE`: Nano runs locally when available; the same call falls back to cloud Gemini only if the phone has no on-device model. Temperature is 0; on-device `maxOutputTokens` is 200.

- **Strict on-device mode.** A dashboard toggle switches parsing to a second model with `InferenceMode.ONLY_ON_DEVICE`, so notification text is never sent to the cloud.

- **Final fallback.** If the model call fails, a deterministic `RuleBasedParser` extracts what it can. Those rows are labelled `RULES`.

- **Monthly analysis.** “Analyze month” (`InsightsAnalyzer`) uses a third model with `InferenceMode.PREFER_IN_CLOUD` and `generateContent()`. The prompt contains only aggregates — totals by currency, category, and card, plus top merchants — never raw notifications or individual transactions. Offline, the same call can fall back to Nano.

- **Provenance badges.** Every transaction row and the insights card show a badge taken from Firebase AI Logic’s `inferenceSource` field: `ON_DEVICE`, `IN_CLOUD`, or `RULES` (set locally when the rule parser ran).

Before any model call, `Redactor` masks emails, IBANs, phone numbers, and long card or account numbers, keeping the last four digits of a card. Because Gemini Nano runs only in the foreground, the listener queues notifications and the app drains the queue when opened. At startup, `OnDeviceModelManager` uses the SDK’s `OnDeviceExtension` to check for and download the on-device model when needed.

## Why hybrid

On-device Nano keeps raw bank notification text on the phone and still works offline. Cloud Gemini is a better fit for a longer monthly write-up, but only after the data has been reduced to aggregates. Redaction plus the aggregates-only insights prompt is a second line of defense: even the cloud path never receives full card numbers, IBANs, phones, emails, or raw transaction text. Parsing is a short, structured, privacy-sensitive task — a good fit for Nano. Insights are a longer free-text task — a good fit for the cloud model, with Nano as the offline fallback.

## Working within on-device constraints

- **Text only, single turn.** Each parse is one short prompt (redacted title and body, truncated to 200 and 800 characters) plus a system instruction. There is no function calling, no multi-turn chat, and no image input.

- **Short structured output.** Parsing uses `@Generable` / `generateObject()` rather than free-form JSON. Schema fields are limited to `String`, `Boolean`, and enums, the types the on-device schema translation supports reliably. Output is capped at 200 tokens, under the recommended on-device budget of 256.

- **Insights output budget.** The cloud insights call allows up to 700 tokens; the on-device fallback is capped at 256, and the prompt asks for a short, plain-text reply.

- **Foreground only.** Capture is decoupled from inference via the Room queue, so Nano is never asked to run in the background.

The primary path — reading a bank notification and recording a transaction — can complete entirely on the device. Hybrid inference makes the fallback and monthly analysis explicit, visible, and still privacy-preserving.
