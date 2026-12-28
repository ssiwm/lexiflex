# Generator 3D Artworków Offline (1 000/1 000)

Skrypt [`generate_all_art.py`](./generate_all_art.py) pozwala wygenerować i na stałe wbudować do APK unikalne ilustracje 3D (512×512 WebP, ~30–40 KB/szt.) dla **wszystkich 1 000 słówek, idiomów i phrasal verbs** z `app/src/main/assets/seed_c1_c2.json`.

## Wymagania
- Python 3.10+
- Pillow: `pip install pillow`
- Klucz API: `GEMINI_API_KEY` (Google AI Studio — obsługuje Imagen 3 z fallbackiem do Gemini 2.5 Flash Image) **lub** `OPENAI_API_KEY` (`gpt-image-1`).

## Użycie (PowerShell)

```powershell
# Dokończ Band 1 (poziom 1-100)
$env:GEMINI_API_KEY="TWÓJ_KLUCZ"
python tools\generate_all_art.py --provider gemini --band 1 --limit 50

# Wygeneruj kolejne 100 grafik przez OpenAI
$env:OPENAI_API_KEY="TWÓJ_KLUCZ"
python tools\generate_all_art.py --provider openai --limit 100 --delay 1.0

# Dokończ wszystkie brakujące pozycje (można przerwać i wznowić w dowolnym momencie)
python tools\generate_all_art.py --provider gemini
```

Skrypt zapisuje `artAssetKey` w `seed_c1_c2.json` po każdym obrazku, więc przerwanie jest całkowicie bezpieczne.

## Wbudowanie nowych grafik do APK
```powershell
.\gradlew.bat assembleDebug --no-daemon
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
*(Aby zmusić zainstalowaną aplikację do ponownego zsynchronizowania nowych `artAssetKey` po masowym dopieczeniu grafik, zwiększ `SEED_VERSION` w `SeedImporter.kt`.)*
