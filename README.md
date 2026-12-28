# LexiFlow C1–C2

Natywna aplikacja Android do nauki zaawansowanego języka angielskiego (**C1 → C2**, brytyjska wymowa `en-GB`), stworzona w **Kotlin**, **Jetpack Compose**, **Material 3**, **Room** i **DataStore**.

**Aktualna wersja:** `v1.39.0` (build `39`) · `minSdk 26` · `targetSdk 36` · Room `v6` · `SEED_VERSION = 11` (560 / 1 000 unikalnych grafik 3D offline)

## Główne funkcje

- **Katalog 1 000 haseł C1–C2 (offline):** 600 słów, 200 idiomów i 200 phrasal verbs, 3 000 zdań w kontekście, 4 115 kolokacji, 639 pułapek dla Polaków oraz 10 ścieżek tematycznych (`app/src/main/assets/seed_c1_c2.json`).
- **Mapa wiedzy (Triage):** szybka klasyfikacja słów (*Ucz się / W nauce / Znam*), auto-odtwarzanie UK, cofanie decyzji i dedykowane ilustracje 3D.
- **Powtórki SRS (SM-2 + Leech detector + fuzzing ±10%):** fiszki 3D, Cloze, kolokacje, dyktando UK, aktywne przywołanie `PL → EN` oraz shadowing z nagraniem własnego głosu.
- **Mówienie i wymowa (`en-GB`):** systemowy `SpeechRecognizer`, ewaluator wymowy z obsługą wariantów UK/US i kontrakcji oraz dyktowanie w Roleplayu.
- **Quiz Arena:** `Blitz 60s`, `3D Visual`, `Synonimy i rejestr`, `CPE Use of English`, `Upgrade B2 → C2`, `Match Pairs`, `Wyzwanie Dnia`, quiz `Pułapki PL` i quiz idiomów.
- **Writing Lab i AI Roleplay:** ocena zdań oraz konwersacje na żywo z obsługą dostawców **Gemini / Claude / OpenAI / Custom HTTPS** (klucze API szyfrowane przez AES-256-GCM w Android Keystore).
- **Czytelnia (Article Reader):** 10 wbudowanych mikro-artykułów offline, pobieranie artykułów z publicznych adresów `https://` (ochrona SSRF), zapisywanie w Room oraz brytyjski lektor akapit po akapicie.
- **Audio Commute:** usługa pierwszoplanowa (`mediaPlayback`) z playlistami, timerem snu i szybką oceną słów z powiadomienia.
- **Widget i Quick Lookup (`PROCESS_TEXT`):** codzienne słowo na ekranie głównym oraz szybki podgląd zaznaczonego tekstu z innych aplikacji.
- **Kopia zapasowa i eksport:** pełny backup `.json` (v4, bez kluczy API) oraz eksport/import `CSV/TSV` zgodny z Anki (z ochroną przed formula injection).
- **Interfejs i dostępność:** motywy **Apple Minimal (Silk Gradient 135°)** i **WordUp Neon** (tryb jasny i ciemny), język **PL / EN**, skalowanie czcionki do `145%`, wsparcie TalkBack oraz opcjonalna haptyka i efekty dźwiękowe.

## Struktura projektu

- `app/src/main/java/com/engapp/lexiflow/data/` — Room `v6` (`LexiFlowDatabase`, migracje 1→6), DataStore + Keystore (`SettingsStore`), `SeedImporter`, klienty sieciowe (`AiService`, `ArticleWebFetcher`, `FreeDictionaryClient`).
- `app/src/main/java/com/engapp/lexiflow/domain/` — silniki SRS, quizów, analizy artykułów, oceny wymowy, TTS/audio, CSV/JSON backup i repozytorium.
- `app/src/main/java/com/engapp/lexiflow/commute/` — `AudioCommuteService` i `CommuteSessionManager`.
- `app/src/main/java/com/engapp/lexiflow/ui/` — ekrany Compose, motywy, komponenty Apple HIG / Silk Gradient i lokalizacja `PL/EN`.
- `app/src/main/assets/` — `seed_c1_c2.json` oraz wbudowane ilustracje WebP (`art/`).
- `app/src/test/java/com/engapp/lexiflow/` — testy jednostkowe (`196` testów, w tym walidacja pełnego katalogu).
- `tools/` — skrypt offline do generowania brakujących grafik 3D ([`tools/generate_all_art.py`](./tools/generate_all_art.py)).

## Budowanie i testy

Wymagane: JDK 17+ i Android SDK (`compileSdk 36`).

```powershell
# Uruchomienie wszystkich testów jednostkowych i budowa APK debug
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon

# Instalacja na podłączonym urządzeniu / emulatorze
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Na Linux/macOS użyj `./gradlew testDebugUnitTest assembleDebug --no-daemon`.
