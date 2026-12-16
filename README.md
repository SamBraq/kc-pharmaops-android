# KC PharmaOps for Android (source)

One Android app that does two jobs:

1. It opens the KC PharmaOps web app (your GitHub Pages address) full screen, with camera scanning working.
2. On the shop phone it reads M-Pesa "money received" messages by itself and adds each payment (code, amount, time only) to the pharmacy's payments list in the Google Sheet. Staff then tap the matching payment at the till. No typing, no manager PIN.

**Status: source code only. It has not been compiled or tested on a phone.** The build setup now uses the same tool versions as the KEY WORD labour-management Android project, which already builds, so compile problems should be fewer. The message-reading patterns were checked with Java's regex engine on the Pochi and Paybill samples. A developer needs to build, sign and test it using the checklist below.

## Two builds from one code base

| Build | SMS permission | Where it goes |
| --- | --- | --- |
| `direct` | Yes, reads M-Pesa messages | Installed straight onto shop phones (not on Google Play) |
| `play` | None | Can be offered on Google Play with no permission exception |

Google Play only allows the SMS permission for apps that are the default messaging app or get an approved exception, so the `direct` build should not be uploaded to Play unless Google approves an exception. Both builds share all the other code, so there is still just one app to maintain.

## Build it without Android Studio (GitHub Actions)

1. Create a **private** GitHub repository and upload the contents of this folder (keep the `.github` folder).
2. Open the **Actions** tab, choose **Build KC PharmaOps Android APK**, and click **Run workflow**.
3. When it finishes, open the run and download the artifact **KC-PharmaOps-APK**. The unit tests run first, so a message-reading problem stops the build and shows up in the report.
4. The APK is debug-signed. That is fine for installing on your own pilot phones. For wider distribution, create a release key (below).

## Build it in Android Studio


1. Install Android Studio (current stable) and open this folder.
2. Open `gradle.properties` and set `appUrl` to your GitHub Pages address, with the trailing slash.
3. Let Android Studio sync. If it asks, update the plugin and library versions in `build.gradle.kts` and `app/build.gradle.kts` to current ones.
4. Run the unit tests: `./gradlew testDirectDebugUnitTest`. All four parser tests should pass.
5. Create a signing key once (keep it safe, you need the same key for every future update) and build: `./gradlew assembleDirectRelease`, then sign the APK.

## App identity and signing (decide before the first release)

- **Application id:** `com.keywordconsultant.pharmaops`. It is the app's permanent identity. Phones treat a different id as a different app, so it cannot change after release. Using the parent company's namespace keeps your apps together (the labour app uses `com.keywordconsultant.shifts`).
- **Signing key:** create a **separate key for this app**, keep it off GitHub, and keep two safe backups. Losing it means every shop phone must reinstall.
- **Android developer verification.** Google is requiring apps on certified phones, including apps installed outside Google Play, to be registered to a verified developer, with the package name tied to the signing key. It took effect on 30 September 2026 in Brazil, Indonesia, Singapore and Thailand, with a global rollout planned from 2027. Kenya is not in the first group, but plan to verify your company and register this package name and key (through the Android Developer Console or your Play Console) before then. Unregistered apps can still be installed through a developer tool or an advanced flow, so nothing stops working suddenly.

## Put it on a shop phone

1. Copy the signed APK to the phone and open it. Allow "install from this source" when asked.
2. Open KC PharmaOps. Sign in as Owner and set the server address and access key under Reports, Server and sync (the same ones the web app uses).
3. Open the **Payments** tab, tap **Turn on automatic reading**, and allow the Messages permission.
4. Android 13 and later may block the permission for an app installed from outside a store. If so, open Settings, Apps, KC PharmaOps, tap the three dots, choose **Allow restricted settings**, then repeat step 3.
5. Tap **Keep this phone awake for messages** and set the app to Unrestricted. Some phone makes have extra "autostart" or "battery saver" screens. Allow the app in all of them.
6. Keep the phone on a charger at the counter, on Wi-Fi or a data bundle.

## Test it

**On an emulator** (this needs no real M-Pesa payment). With the emulator running:

```
adb emu sms send MPESA "UJO4O0A1X2 Confirmed.You have received Ksh10.00 from Jane Doe on 24/10/26 at 7:05 PM New Pochi balance is Ksh10.00."
adb emu sms send MPESA "Confirmed. KES. 20.00 from Jane Doe received via M-Pesa Ref. UJQ8RBTPMR on 26-10-2026 at 15:37. Thank you."
```

(Use today's date in the message, or the payment will be too old to pick at the till.)

**Checklist on a real shop phone**

- The Payments tab shows "Automatic reading: ON".
- A real Pochi payment appears in the list within about a minute, marked "(auto)".
- A real Paybill payment does too. **If it does not, the Paybill message may come from a different sender name.** The Payments tab then shows "A payment message from sender X was ignored". Add that sender to `SENDERS` in `SmsReceiver.kt` and rebuild.
- With the phone in airplane mode, a payment is read and queued, then uploads when the connection returns ("Waiting to upload" shows the count).
- A wrong access key shows "Upload problem: wrong access key", and payments stay queued until it is fixed.
- A second phone signed in as staff sees the payment, picks it at the till, and the sale shows "verified at the till".
- A payment message for money sent is ignored. Other messages are ignored and never stored.
- The camera scanner starts inside the app.
- Reboot the phone, send another payment, and confirm it is still read without opening the app first.

## What it stores and sends

- Only messages from the sender names in `SENDERS` that match a "money received" pattern are used. Recognised wordings: Pochi ("You have received ... from"), Paybill ("... received via M-Pesa Ref." and "... received for account ... from NAME PHONE"), and a Till wording ("... paid to SHOP from NAME PHONE"). The last two come from sample messages that looked like placeholders, so check them against real messages.
- Kept: the M-Pesa code, the amount, the message time. Dropped: the payer's name and number, the balance, everything else in the message.
- Sent to the pharmacy's own Google script as an ordinary event of type `pay` marked `src: auto`. The script ignores an event it already has, so retries are safe.
- Stored on the phone in private app storage: the server address and key, and the queue of payments not yet uploaded.

## Known limits and open points

- **Not yet compiled or tested.** Expect small fixes. Library versions will need updating.
- **Sender names are unconfirmed.** The code accepts "MPESA" and "M-PESA". Check Paybill and Till messages on a real phone.
- **Fake messages are still possible.** Someone could send a text that looks like it is from M-Pesa. Keep the end-of-day M-Pesa check against the statement.
- **Battery savers can stop the app** on some phones. Test on the actual make you will recommend.
- **The key is stored in plain private storage.** For a wider rollout, move it to Android's Keystore.
- **No automatic updates** for the `direct` build. Install each new APK over the old one, signed with the same key. A later version can add an "update available" check.
- **Dual-SIM phones:** the code reads messages from either SIM.
- **Till messages:** only the "paid to SHOP from NAME PHONE" wording is recognised, and only when the payer's name and number follow. A message that says only "paid to SHOP" is treated as money sent and ignored. Confirm the real Till wording on a shop phone.
- **Google Play:** do not publish the `direct` build. If you apply for an SMS exception and it is refused, nothing needs to change, because the `play` build already has no SMS code.
