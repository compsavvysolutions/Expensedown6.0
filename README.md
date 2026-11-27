# ExpenceDown (Android)

By Compsavvy – *where technology meets business*. Logo: the Compsavvy corner brackets framing a down arrow.

Kotlin • Jetpack Compose (Material 3) • Room • ML Kit on-device OCR • Navigation with glide transitions.
Min Android 8.0 (API 26), targets Android 15 (API 35).

## Build
1. Install **Android Studio Ladybug (2024.2) or newer**.
2. *File → Open* → select this folder. Let Gradle sync (Android Studio creates the Gradle wrapper itself).
3. Run on a phone/emulator, or *Build → Build APK(s)*.
4. Unit tests: right-click `app/src/test` → *Run Tests* (they encode real OCR output from the supplied screenshots).

If sync reports a version mismatch, let Android Studio apply the suggested AGP / Kotlin upgrade.

## How the features map to your list
| Request | Where |
|---|---|
| Glide page transitions | `ui/Nav.kt` (direction-aware slide + fade) |
| Logo / icon | adaptive icon combining the Compsavvy brackets with a down arrow (`res/drawable/ic_launcher_foreground.xml`), full logo on splash/welcome |
| Register + time-based welcome | `ui/screens/Onboarding.kt` ("Good morning/afternoon/evening/night, <Name>", "from Compsavvy") |
| Screenshot reading | `core/Ocr.kt` (ML Kit) + `core/Parsing.kt` `ScreenshotParser` |
| Paid vs received | "Paid to/Payment to" + "Debited from" = expense; "Received from" + "Credited to" = income (never counted as expense); "Failed" rows skipped |
| Approve each / add without checking | `ui/screens/Review.kt`, switch on Import, Review and Settings; doubtful entries always ask |
| Animations | scanning laser, success tick, staggered cards, animated charts, gauges |
| UPI auto-entry | `capture/PaymentListener.kt` (notifications) + `capture/SmsReceiver.kt` (bank SMS) – enable in Settings |
| Gemini, all languages | Share → ExpenceDown, or select text → "Add to ExpenceDown"; optional Gemini API key for every language |
| Dashboard / reports | Home + Reports (donut, bars, 6-month trend, top places), CSV export |
| Optional limits | Limits screen; dashboard gauges turn amber at 75%, red + pulsing when exceeded; nothing shown if unset |
| Profile photo | Register + Profile, shown on dashboard |
| Extras | recurring expenses, merchant-category learning, duplicate detection, search/filter, swipe-delete + undo, app lock, dark mode, voice input |

## Honest limits
* Android cannot read other UPI apps' data directly; notifications + SMS are the supported route and need user permission.
  Google Play restricts SMS permission – fine for personal/sideloaded use, needs a declaration for Play Store release.
* Gemini cannot push data into apps. Use Share / text-selection (or the optional API key for multilingual parsing).
* The Gemini key is stored in app-private SharedPreferences (not encrypted).
* Screenshot layouts other than the PhonePe-style rows (Paid to / Received from) may need parser tweaks – send samples.

## Continuous integration
`.github/workflows/android.yml` runs the unit tests and builds a debug APK on every push (download it from the
workflow's *Artifacts*). To create a Gradle wrapper for local use, run `gradle wrapper` once in Android Studio's terminal.

## Privacy
No data leaves the phone except optional Gemini calls (only when you add an API key). Never commit API keys or keystores.

## Get the APK from GitHub (no Android Studio needed)
1. Push this repo to GitHub (branch `main`).
2. Open the **Actions** tab → **Android CI** → it starts automatically (or click **Run workflow**).
3. When it turns green (usually 5–12 minutes; first run is slowest), open the run → **Artifacts** → download
   `expencedown-debug-apk` → unzip → copy `app-debug.apk` to your phone and install (allow "install unknown apps").
The debug APK is signed with a debug key – fine for personal use. A Play Store release needs your own keystore.
