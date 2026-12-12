# TalkieTalkie — AI Spoken-English Voice Tutor

An Android (Kotlin + Jetpack Compose) spoken-English practice app powered by **Google Gemini Live API** (`gemini-4-live` with automatic `gemini-3.8-live` fallback), tailored for Indian learners with **Marathi**, **Hindi**, and **Simple English** support.

## Features
- **Live Free Talk:** Tap **Start Talk** for continuous, varied everyday English conversations with token-saving sliding-window memory and gentle in-chat corrections.
- **3-Step Guided Lessons (20 Lessons):**
  - `10` Basic + `10` Intermediate lessons
  - **Step 1:** Grammar & usage pattern in Marathi/Hindi/English
  - **Step 2:** Line-by-line 2-voice AI demo chat (Male & Female voices with cached audio replay)
  - **Step 3:** Jump straight into live speaking practice
- **Roleplay Lab (16 Scenarios across 5 Categories):** Basic Day-to-Day, Interview Level, Office (Non-Tech), Admin & Ops, and Business Scenes with varied openings and difficulty-tiered memory.
- **Scorecards, Mistake Bank & Voice Coach:** Deterministic scoring saved locally in Room, unmastered mistake review, and a short spoken coaching summary in your selected help language after each talk.

## Tech Stack
- **UI:** Kotlin, Jetpack Compose, Material 3, AndroidX SplashScreen
- **AI / Audio:** Gemini Live WebSocket (`BidiGenerateContent` via OkHttp), 16 kHz PCM mic + 24 kHz PCM playback
- **Storage:** Room (attempts & mistakes), DataStore Preferences

## Getting Started
1. Clone this repo and open it in **Android Studio**.
2. Add your Google AI Studio key either:
   - In `local.properties` as `GEMINI_API_KEY=your_key_here`, **or**
   - Directly inside the app's **Settings** dialog.
3. Build & run on Android 8.0+ (`minSdk 26`):
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```

## Credits
Created by **Rohit** · Powered by **Google Gemini**
