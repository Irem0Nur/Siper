# Siper — Sprint 1 + Sprint 2 increment

Siper is a service that protects Turkcell customers from phone and SMS fraud.
This repository holds the working increment of Sprint 1 (CSE 305, Assignment 3) and Sprint 2 (Assignment 4), Agile option.

| Folder | Contents |
| --- | --- |
| `backend/` | Python (FastAPI) server: subscription, trusted contacts, SMS classifier, link check, caller number check |
| `android/` | Kotlin (Jetpack Compose) Android app |

## User stories delivered in Sprint 1

| Story | Where | How the acceptance criteria are met |
| --- | --- | --- |
| US-01 Subscribe with phone number | `backend/siper/main.py` (`/auth/*`), `ui/OnboardingScreens.kt` | 6-digit verification code (valid for 5 minutes, at most 5 attempts). The subscription date is saved. |
| US-02 Register trusted contacts (1–3) | `/contacts`, `/setup/complete`, `ui/ContactsScreen.kt` | A fourth contact is refused; setup cannot finish without a contact; the last contact cannot be deleted. |
| US-05 Scan incoming SMS | `siper/classifier.py`, `sms/SmsReceiver.kt` | Turkish text classifier (TF-IDF + logistic regression) plus known fraud patterns; a risky SMS shows a red warning notification. |
| US-06 Check links in SMS | `siper/links.py`, `ui/HomeScreen.kt` | Links are checked against a phishing list and warning signs; a warning appears before a dangerous link opens. |
| US-07 Check caller number | `/callers/check`, `call/SiperCallScreeningService.kt` | A warning notification is shown during an incoming call from a number with complaints or a spoofed number. |

## User stories delivered in Sprint 2

| Story | Where | How the acceptance criteria are met |
| --- | --- | --- |
| US-08 Transcribe a recorded call (re-scoped) | `siper/transcriber.py`, `POST /calls/recording`, `ui/HomeScreen.kt` | A call recording (m4a, mp3, wav, ogg, amr; up to 25 MB) is turned into Turkish text with faster-whisper and saved as a Call with its transcript and length. Shared from the phone's recorder or picked in the app. |
| US-10 Risk score and level | `siper/risk.py` | Every SMS, call and recording gets a 0–100 score mapped to LOW / MEDIUM / HIGH; trusted numbers always score low. |
| US-11 Match fraud scenarios | `siper/scenarios.py`, `data/fraud_scenarios.json` | Six scenarios (fake police, gold handover, fake bank, relative in trouble, prize, investment) with key phrases; a match makes the risk high. |
| US-04 Mark trusted numbers | `/trusted-numbers`, `ui/TrustedNumbersScreen.kt` | SMS and calls from trusted numbers and from trusted contacts are always low risk. |
| US-19 Companies' own short links | `siper/links.py`, `data/known_short_links.txt` | A link named after the registered sender (obilet.go.link from obilet.com) and known short-link domains no longer raise the risk. |

Tests: `backend/tests/test_us04_*.py`, `test_us08_*.py`, `test_us10_*.py`, `test_us11_*.py`, `test_us19_*.py` (one file per story, one test per acceptance criterion).

**Speech-to-text model:** the first recording downloads the Whisper "small" model (about 460 MB) from Hugging Face. Set `SIPER_WHISPER_MODEL=base` for a faster, smaller model, or `medium` for better accuracy.

## 1. Run the server

Requires Python 3.11 or newer.

```bash
cd backend
python -m venv .venv
# Windows:      .venv\Scripts\activate
# macOS/Linux:  source .venv/bin/activate
pip install -r requirements.txt

# Train the classifier: our own examples + TurkishSMSCollection (4,751 SMS)
python train_model.py --download

# (Optional) Download USOM's real list of malicious addresses
python scripts/update_phishing_list.py

# Run the tests
python -m pytest

# Start the server
uvicorn siper.main:app --host 0.0.0.0 --port 8000
```

Open `http://localhost:8000/health` in a browser to check that the server is running.
Open `http://localhost:8000/docs` to see and try every endpoint.

If `train_model.py --download` cannot download the dataset, download the file
[here](https://huggingface.co/spaces/NimaKL/spamd/resolve/main/TurkishSMSCollection.csv) and run
`python train_model.py --public-csv TurkishSMSCollection.csv`. The script prints which label it treats
as spam; if that is wrong, pass `--spam-label`.

## 2. Run the Android app

1. Open Android Studio (Ladybug 2024.2 or newer), choose **Open** and select the `android` folder.
2. Wait for the Gradle sync to finish (it takes a few minutes the first time).
3. Create an Android 14 (API 34) emulator in **Device Manager** and press **Run ▶**.
4. The app connects to `http://10.0.2.2:8000` by default; this is the address of your computer's
   server as seen from inside the emulator. You can change it with ⚙ in the top-right corner.

**On a real phone:** the phone and the computer must be on the same Wi-Fi. Enter the computer's local
IP address in ⚙ (on Windows run `ipconfig` and use the IPv4 address, for example
`http://192.168.1.20:8000`). Windows Firewall must allow port 8000.

The app's screens are in Turkish because Siper is built for Turkcell customers.

### Connecting a real phone over USB (recommended)

This is the setup we used for the Sprint 2 phone tests. USB is more reliable than Wi-Fi: it needs no
LAN IP address and no firewall rule.

1. **Start exactly one server**, in its own terminal, and leave that window alone:
   ```bash
   cd backend
   .venv\Scripts\python -m uvicorn siper.main:app --host 127.0.0.1 --port 8000
   ```
   Bind to loopback for USB testing; do not expose the development server or its test verification
   codes to the LAN or internet. Check from a *second* terminal: `curl.exe http://127.0.0.1:8000/health`
   must return `"status":"ok"`.
2. **Turn on USB debugging** on the phone (Settings → About phone → tap *Build number* 7 times →
   Developer options → USB debugging) and connect the cable. Accept the "Allow USB debugging?" prompt.
3. **Forward the port** in the second terminal (Android Studio's *Terminal* tab has `adb`):
   ```bash
   adb -d reverse tcp:8000 tcp:8000
   adb -d reverse --list        # must show: tcp:8000 tcp:8000
   ```
   `-d` means "the USB device". Without it, adb stops with *more than one device/emulator* when the same
   phone is also connected over wireless debugging.
4. **Set the address in the app:** ⚙ (top right) → `http://127.0.0.1:8000` → Kaydet (Save).
5. **Check on the phone:** open `http://127.0.0.1:8000/health` in Chrome. If the page opens, Siper can reach
   the server too.

**If the app says "Sunucuya ulaşılamadı" (server not reachable):**

| What you see | Cause | Fix |
|---|---|---|
| `curl` on the computer also fails | The server is not running (it was stopped, or a command was typed into its window) | Start it again as in step 1, in a window of its own |
| `curl` works, the phone does not | The cable was unplugged, so the port forward is gone | Run `adb -d reverse tcp:8000 tcp:8000` again |
| Some screens work, others behave like Sprint 1 | An old copy of the project is also running on port 8000 | Stop every other `uvicorn` window (Ctrl+C) so only one server is left |
| The address is `http://10.0.2.2:8000` again | "Clear data" in the phone's app settings also resets the server address | Set `http://127.0.0.1:8000` again in ⚙ |
| The first recording upload times out | The server is downloading the Whisper model (about 460 MB) | Wait until the server window shows `200 OK`, then upload again; later uploads take seconds |

Two more things we learned on the phone:

- **Chat (RCS) messages do not reach Siper.** Android lets other apps read only real SMS. To test with a
  friend's message, ask them to send it with their mobile data and Wi-Fi off, or to turn off chat
  features, so it arrives as SMS.
- **Siper scans each message once.** To rescan the inbox after a rule change, first sign out in Siper
  while the backend is reachable so the registered Firebase device can be removed. Only after sign-out
  succeeds, clear the app's data (Settings → Apps → Siper → Storage → Clear data), set the server
  address again and sign in.

## 3. Demo scenario (for the sprint review)

1. **Subscribe (US-01):** enter `0532 111 22 33` as the number and your name. In development mode the
   code is shown on screen; enter it to subscribe.
2. **Trusted contacts (US-02):** "Kurulumu tamamla" (Complete setup) stays disabled until a contact is
   added. Add 1–3 contacts; a fourth cannot be added. Complete the setup.
3. **Permissions:** on the home screen press "SMS ve bildirim izni ver" (grant SMS and notification
   permission) and "Siper'i arama kontrol uygulaması yap" (make Siper the call screening app). The card
   turns green.
4. **SMS (US-05, US-06):** in the emulator's **⋯ → Phone → SMS** panel, send this message:
   `Kargonuz teslim edilemedi, adresinizi guncelleyin: ptt-kargo-teslimat.info/odeme`
   ("Your parcel could not be delivered, update your address: …"). A red notification appears. Tap it,
   then tap the link; a warning appears before the link opens. A normal message
   (`Aksam yemege geliyorum`, "I'm coming for dinner") gives no warning and appears green in the list.
5. **Call (US-07):** use **⋯ → Phone → Call device** to call from `+905550000001`. A notification
   warns about "4 fraud complaints" during the incoming call. `+905550000100` (a verified institution)
   gives no warning.

The sample data (`backend/data/callers_seed.csv`, `phishing_domains.txt`) are made-up records for testing.

## Known limitations (input for the retrospective)

- **The verification code is not sent by SMS.** A real SMS requires an operator SMS gateway. In
  development mode the code is shown in the app (turn it off with `SIPER_DEV_MODE=0`).
- **Turkcell customership is not verified;** any Turkish mobile number can subscribe. This needs an
  operator integration.
- **The classifier is TF-IDF + logistic regression, not BERTurk.** It trains quickly and its results can
  be explained; moving to BERTurk can be done in a later sprint.
- **Links in other apps cannot be blocked.** Android does not tell other apps when a link is tapped in
  the default SMS app. Siper warns with a notification; the link warning works in Siper's own screen.
- **The server connection uses HTTP.** HTTPS is required before release.
