# LexiFlow B1–C2

Natywna aplikacja Android do nauki języka angielskiego (**B1–B2** oraz **C1–C2**, wymowa brytyjska `en-GB` i amerykańska `en-US`), stworzona w **Kotlin**, **Jetpack Compose**, **Material 3**, **Room** i **DataStore**.

**Aktualna wersja:** `v1.50.0` (build `56`) · `minSdk 26` · `targetSdk 36` · Room `v7` · `SEED_VERSION = 19` (**1580** unikalnych ilustracji haseł + **24** tła tematyczne = **1604** grafik WebP offline) · 7-dniowy trial + jednorazowy zakup `lexiflow_pro_unlock` (`19,99 zł` przez Google Play Billing v7)

## Główne funkcje

- **Katalog 2 000 haseł B1–C2 (offline):** 1 000 haseł **B1–B2** (`seed_b1_b2.json`) + 1 000 haseł **C1–C2** (`seed_c1_c2.json`) w **20** ścieżkach tematycznych (słowa, idiomy, phrasal verbs, kolokacje, zdania w kontekście i pułapki dla Polaków).
- **Wybór poziomu w Profilu i Ustawieniach:** tryb **B1–B2**, **C1–C2** lub łączony **B1–C2 (2 000 haseł)** respektowany przez Słownik, SRS, Quizy, Roleplay, Czytnik, Audio Commute, eksport CSV, cache MP3, widget i przypomnienia.
- **Mapa wiedzy (Triage):** szybka klasyfikacja słów (*Ucz się / W nauce / Znam*), auto-odtwarzanie, cofanie decyzji i dedykowane ilustracje 3D.
- **Powtórki SRS (SM-2 + Leech detector + fuzzing ±10%):** fiszki 3D, Cloze, kolokacje, dyktando, aktywne przywołanie `PL → EN` oraz shadowing z nagraniem własnego głosu.
- **Mówienie i studio lektorów (UK / US / PL):** kompaktowa lista rozwijana głosów z odsłuchem `▶` / `0.7×` obok, arkusz grupowany *Offline/Online* z odsłuchem w każdym wierszu, rotacja lektorów UK oraz systemowy `SpeechRecognizer`.
- **Quiz Arena:** `Blitz 60s`, `3D Visual`, `Synonimy i rejestr`, `Mini-test FCE / CPE`, `Upgrade A2 → B2 / B2 → C2`, `Match Pairs`, `Wyzwanie Dnia`, quiz `Pułapki PL` i quiz idiomów.
- **Writing Lab i AI Roleplay:** ocena zdań oraz konwersacje na żywo (4 scenariusze B1–B2 + 5 C1–C2 + własny scenariusz) z obsługą dostawców **Gemini / Claude / OpenAI / Custom HTTPS** (klucze API szyfrowane w Android Keystore).
- **Czytelnia (Article Reader):** wbudowane mikro-artykuły offline (B1–B2 i C1–C2), pobieranie artykułów z publicznych adresów `https://` (ochrona SSRF), zapisywanie w Room oraz lektor akapit po akapicie.
- **Audio Commute:** usługa pierwszoplanowa (`mediaPlayback`) z playlistami, timerem snu, szybką oceną słów z powiadomienia i pełną obsługą akcentu `UK`/`US`.
- **Widget (`previewLayout`) i Quick Lookup (`PROCESS_TEXT`):** codzienne słowo na ekranie głównym z adaptacyjną wysokością, odsłuchem `UK`/`US` i szybkim podglądem zaznaczonego tekstu z innych aplikacji.
- **Kopia zapasowa i eksport:** pełny backup `.json` (v4, bez kluczy API) oraz eksport/import `CSV/TSV` zgodny z Anki (z ochroną przed formula injection).
- **Interfejs i dostępność:** motywy **Glass Minimal** (palety *Neon Crimson* i *Classic Blue*, tryb jasny i ciemny) oraz **Neon Pulse**, język **PL / EN**, skalowanie czcionki do `145%`, wsparcie TalkBack oraz opcjonalna haptyka i efekty dźwiękowe.

## Struktura projektu

- `app/src/main/java/com/engapp/lexiflow/data/` — Room `v6` (`LexiFlowDatabase`, migracje 1→6), DataStore + Keystore (`SettingsStore`), `SeedImporter`, klienty sieciowe (`AiService`, `ArticleWebFetcher`, `FreeDictionaryClient`).
- `app/src/main/java/com/engapp/lexiflow/domain/` — silniki SRS, quizów, analizy artykułów, oceny wymowy, TTS/audio, CSV/JSON backup i repozytorium.
- `app/src/main/java/com/engapp/lexiflow/commute/` — `AudioCommuteService` i `CommuteSessionManager`.
- `app/src/main/java/com/engapp/lexiflow/ui/` — ekrany Compose, motywy, komponenty i lokalizacja `PL/EN`.
- `app/src/main/assets/` — `seed_b1_b2.json`, `seed_c1_c2.json` oraz wbudowane ilustracje WebP (`art/`).
- `app/src/test/java/com/engapp/lexiflow/` — testy jednostkowe (`234+` testów, w tym walidacja pełnego katalogu `2 000` haseł).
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
