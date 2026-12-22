# AutoCare Hub: Firebase Setup and Run Guide

This guide takes you from an empty Firebase account to the app running on a phone or emulator. Do the sections in order. Steps marked **(optional)** can be skipped for a class demo.

| Section | Topic |
|---|---|
| A | What you need |
| B | Create the Firebase project and connect the Android app |
| C | Authentication |
| D | Cloud Firestore and its security rules |
| E | Cloud Storage, and making the first admin |
| F | Notifications: local reminders, FCM, optional Cloud Function |
| G | Build and run the app |
| H | Testing without a real project, and troubleshooting |

> **Important:** the project ships **without** `app/google-services.json`. That file belongs to *your* Firebase project, and nobody can make a valid one for you. Section B shows how to download it. Do not commit someone else's file, and never put a service-account (admin) key in the app.

---

## A. What you need

| Tool | Version used | Notes |
|---|---|---|
| Android Studio | Recent stable (AGP 9.4.1 project) | Includes the Android SDK and an emulator |
| JDK | 21 for Gradle | Android Studio's bundled JDK also works |
| Android SDK | Platform 37 installed | Android Studio → SDK Manager |
| Google account | — | To create the Firebase project |
| Node.js + Firebase CLI | Node 22+, `npm i -g firebase-tools` | Only for deploying rules from the command line, the optional Cloud Function, and the emulator tests (section H) |

A device or emulator running Android 7.0 (API 24) or newer, with Google Play services.

---

## B. Create the Firebase project and connect the Android app

1. Open <https://console.firebase.google.com> → **Create a project**. Give it a name, for example `autocare-hub`. Google Analytics is not needed.
2. On the project overview, click the **Android** icon (**Add app**).
3. **Android package name:** `com.autosync.autocarehub`. This must match exactly, or the build fails with *"No matching client found for package name"*.
4. App nickname: anything. **Debug signing certificate SHA-1:** not needed, because the app uses only email/password sign-in.
5. Click **Register app**, then **Download google-services.json**.
6. Put the file at `AutoCareHub/app/google-services.json`, next to `app/build.gradle.kts`.
7. Skip the console's "Add Firebase SDK" step: the Gradle files already contain the Google Services plugin and the Firebase BoM.

The `google-services.json` file contains your project's *client* identifiers. These are not secret in the way a server key is, but every team should use its own project. Real protection comes from the security rules in sections D and E.

---

## C. Authentication

1. Console → **Build → Authentication → Get started**.
2. **Sign-in method** tab → **Email/Password** → enable the first switch (not "Email link") → **Save**.
3. (Optional) **Templates** tab → *Password reset*: change the sender name or language. The app's "Forgot password?" link on the login screen calls `sendPasswordResetEmail`.

How the app uses Auth:

- Register creates the Auth user, then writes `users/{uid}` with `role: "user"`. The rules reject any other role at creation.
- Splash restores the session if the user is still signed in and "remember me" was on.
- Passwords are sent only to Firebase Auth. They are never written to Firestore, SharedPreferences or logs.

---

## D. Cloud Firestore and its security rules

1. Console → **Build → Firestore Database → Create database**.
2. Choose a location near your users, for example `asia-south1` (Mumbai). This **cannot be changed later**.
3. Start in **production mode**. You will replace the rules in the next step.
4. Publish the project's rules. Use one of these methods:
   - **Console:** open the **Rules** tab, delete everything, paste the full contents of `AutoCareHub/firestore.rules`, and click **Publish**.
   - **CLI**, from the `AutoCareHub` folder:
     ```bash
     firebase login
     firebase use --add            # choose your project
     firebase deploy --only firestore
     ```
     This also deploys `firestore.indexes.json`.

**Indexes:** no composite indexes are needed. The app combines only equality filters (for example `userId` + `vehicleId`), which Firestore serves from its automatic single-field indexes, and sorts lists on the device. If a future change adds `orderBy` to a filtered query and the app shows a *"FAILED_PRECONDITION: The query requires an index"* error, Logcat contains a link that creates the index.

**What the rules enforce:**

| Collection | Read | Write |
|---|---|---|
| `users/{uid}` | Yourself; admins can read anyone and list all | Create yourself only with `role == "user"`. Update only `fullName`, `phone`, `profileImageUrl`, `fcmToken`, `updatedAt` (so no self-promotion and no e-mail change). `phone` must be E.164 (e.g. `+923001234567`) or empty, `fullName` 2–100 characters, and `profileImageUrl` an http(s) URL or an inline JPEG of at most 70,000 characters. Admins may change `fullName`, `phone`, `role`. Only admins delete. |
| `vehicles`, `serviceRecords`, `expenses`, `reminders` | The owner (queries must include `whereEqualTo("userId", uid)`) or admin | Owner only, `userId` must be yours and cannot be changed. Fields are type- and range-checked (for example year 1950–2100, mileage ≥ 0, amount > 0, valid reminder status). Photo fields: an http(s) URL, or an inline JPEG up to 170,000 (vehicle) or 310,000 (receipt) characters. |
| `serviceProviders` | Any signed-in user | Admin only, rating 0–5, phone in E.164 form |

---

## E. Cloud Storage, and making the first admin

### E1. Cloud Storage (profile, vehicle and receipt images)

> **Plan note:** Firebase now requires the **Blaze (pay-as-you-go)** plan to create a Cloud Storage bucket. Blaze still includes a no-cost usage tier, which is enough for a class project, but it needs a billing account. Set a **budget alert** in Google Cloud Billing if you upgrade.
> **Without Storage (free Spark plan)**, photos still work: the app saves a small compressed JPEG inside the Firestore document instead (profile ≤ 320 px, vehicle ≤ 800 px, receipt ≤ 1100 px). As soon as Storage is enabled, new photos go to Storage automatically, with no code change.
> **Important:** whenever `firestore.rules` changes, paste the new file into Firestore → **Rules** and click **Publish** again, otherwise the new phone and photo checks are not active.

1. Console → **Build → Storage → Get started** (upgrade to Blaze if prompted) → pick the same region as Firestore.
2. Publish `AutoCareHub/storage.rules`: paste it into the **Rules** tab and click **Publish**, or run `firebase deploy --only storage`.

The rules allow each user to write only under `users/{their uid}/…`, only images (`image/*`) under 5 MB. Owners and admins can read and delete. The app compresses images before upload.

### E2. Making the first admin

The app cannot make anyone admin by itself; that is deliberate. To make the first admin:

1. Register normally in the app.
2. Console → **Firestore Database → Data → users →** open the document whose `email` is yours.
3. Change the field `role` from `user` to `admin` (string) and save.
4. In the app, close it completely and open it again (or log out and in). Admins start on the **Admin Panel**, and the drawer shows an *Admin Panel* item.

After that, the admin can promote others from **Admin Panel → Manage users → (user) → Role**. An admin cannot change their own role or delete their own data from the app.

*(Advanced alternative)* The rules also accept a custom claim `admin: true`. Setting one needs the Admin SDK on a trusted machine. **Never** add a service-account key to the Android project.

### E3. Seeding demo providers

Admin Panel → **Demo data → Add demo providers** adds five fictional providers. Each has a name starting with "Demo -", a placeholder phone number, "Sample address" text and a **DEMO** badge, and their shared text includes a disclaimer. **Remove demo providers** deletes only documents with `isDemo == true`. Add real providers through **Manage service providers → Add provider**, and only with permission from the business.

---

## F. Notifications

### F1. Local reminder notifications (works on the free Spark plan)

- On Android 13+ the app asks for the notification permission after login. You can also turn notifications on or off in **Settings**.
- `ReminderWorker` (WorkManager) runs about every 12 hours while notifications are on. It recalculates each reminder's status (overdue if the due date has passed, *due soon* if it is within 7 days; a due mileage is shown for information but does not change the status) and posts a notification for due and overdue reminders. Tapping the notification opens that reminder.
- **Settings → Check reminders now** runs it immediately. **Send test notification** checks the channel.
- Android may delay periodic work to save battery; this is expected.

### F2. Firebase Cloud Messaging (receive side)

- Nothing needs enabling in the Console; FCM is on for new projects.
- When you log in, the app saves the device token to `users/{uid}.fcmToken`, and refreshes it in `onNewToken`. On logout it clears the token. **Settings → FCM token** shows and copies it.
- **Manual test:** Console → **Engage → Messaging → Create your first campaign → Firebase Notification messages**. Enter a title and text, **Send test message**, paste the token, then **Test**. You can also send a data message with keys `title`, `body` and optionally `reminderId`; `FcmService` shows it on the reminders channel and opens that reminder when tapped.

**FCM token API note:** recent `firebase-messaging` releases mark `getToken()`, `deleteToken()` and `onNewToken()` as deprecated, in favour of Firebase Installation IDs (FIDs) with a matching server-side send API. The app keeps the token API on purpose, with `@Suppress` and a comment, because it still works and switching needs the client **and** the sending server (the Cloud Function) to change together. Migrating both is listed as future work.

### F3. Server-scheduled reminder push (optional Cloud Function, Blaze plan)

> **Status: implemented in `functions/`, NOT deployed.** Until you deploy it, the server does not send any scheduled reminder pushes. Only the local worker (F1) notifies users.

`functions/index.js` defines `sendDueReminders`, which runs every day at 09:00 Asia/Karachi in region `asia-south1`. It:

1. Finds reminders due within 7 days.
2. Updates their status.
3. Sends each affected user one data message (`title`, `body`, `reminderId`) to `users/{uid}.fcmToken`.
4. Clears tokens that FCM reports as no longer valid.

To deploy (requires Blaze, because scheduled functions use Cloud Scheduler):

```bash
cd AutoCareHub/functions
npm install
cd ..
firebase deploy --only functions
```

Check it under Console → **Functions** (logs), or trigger it once from Google Cloud Console → **Cloud Scheduler → Force run**. The function runs with Google-managed server credentials. No key file is involved.

---

## G. Build and run the app

1. Android Studio → **Open** → select the `AutoCareHub` folder (the one containing `settings.gradle.kts`).
2. Wait for **Gradle sync**. If asked, use JDK 21 (Settings → Build Tools → Gradle → Gradle JDK).
3. Make sure `app/google-services.json` exists (section B).
4. Choose a device: a physical phone with USB debugging, or an emulator image **with Google Play**.
5. Click **Run ▶** on the `app` configuration. From the command line instead:
   ```bash
   ./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
   ./gradlew installDebug
   ```
6. **First-run check:**
   1. Register.
   2. Add a vehicle.
   3. Add a service record with *Add to expenses* on, and check that Expenses shows it.
   4. Add a reminder for next week, then Settings → *Check reminders now*; a notification should appear.
   5. Make yourself admin (E2), add demo providers (E3), and open Service Providers.

---

## H. Testing without a real project, and troubleshooting

### H1. Running the app against the local Firebase emulators

The debug build has a switch that points Auth, Firestore and Storage at the **Firebase Local Emulator Suite**. Use it to demo or test without touching a real project.

1. The Firebase CLI emulators need **Java 25 or newer** (set `JAVA_HOME`; Android Studio's bundled JBR may already be new enough).
2. From `AutoCareHub`:
   ```bash
   firebase emulators:start --only auth,firestore,storage --project demo-autocare
   ```
   A `demo-` project id never contacts real Google servers.
3. Build with the flag:
   ```bash
   ./gradlew installDebug -PuseFirebaseEmulator=true
   ```
   The app then connects to `10.0.2.2` (the host computer as seen from the Android emulator) on ports 9099, 8080 and 9199. The debug-only network config allows plain HTTP to `10.0.2.2` and `localhost` only. Release builds never contain the switch.
4. **Android 17+ emulators:** local-network access is a runtime permission. Grant it once after each install:
   ```bash
   adb shell pm grant com.autosync.autocarehub android.permission.ACCESS_LOCAL_NETWORK
   ```
5. A `google-services.json` is still required for the build. Use the real one from section B; the emulator flag overrides where the app connects.
6. To make a user admin in the emulator, edit the user document in the Emulator UI, or call the Firestore emulator REST API with the header `Authorization: Bearer owner`.

### H2. Automated security-rules tests

`firebase-tests/` contains 58 tests (Firestore and Storage). They check, among other things:

- users cannot make themselves admin
- users cannot read or edit other users' data
- queries without a `userId` filter are denied
- invalid values are rejected
- only admins can write providers
- Storage size and type limits are enforced
- phones must be E.164, names 2–100 characters, and inline photos must be JPEG data URIs under the size cap

```bash
cd AutoCareHub/firebase-tests
npm install
npm test        # starts the emulators, runs node rules.test.mjs, stops them
```

Expected output ends with `RESULT: 58 passed, 0 failed`. Java 25+ is required (see H1).

### H3. Troubleshooting

| Symptom | Cause and fix |
|---|---|
| Build error *File google-services.json is missing* | Download it (section B) to `app/`. |
| *No matching client found for package name* | The Firebase Android app was registered with a different package. Add an app with `com.autosync.autocarehub`. |
| Login or register shows "Network error" | No internet; or, with the emulator flag, the emulators are not running or `ACCESS_LOCAL_NETWORK` was not granted (H1). |
| Lists show "You don't have permission" | Rules not published (D4/E1), or the rules were changed. Re-publish the project's files. |
| Admin Panel not visible after changing the role | Restart the app; the role is read at launch. Check the field is exactly `role: "admin"` (lowercase string). |
| "The photo could not be saved" | The picture could not be read or shrunk (try another image), or the latest `firestore.rules` were not published, so the inline photo was rejected. Without Storage the app falls back to an inline photo automatically. |
| Phone number rejected | Pick the right country first, then type the number as it is written in that country. The example under the field shows the expected format. |
| No reminder notifications | Notification permission denied (Android Settings → Apps → AutoCare Hub), notifications switched off in Settings, or battery optimisation delaying WorkManager. Use *Check reminders now*. |
| No scheduled push from the server | Expected unless the Cloud Function (F3) has been deployed on Blaze. |
| Password reset e-mail not received | Check spam; check the address is registered; check Authentication → Templates. |
| Gradle: Kotlin metadata version error | Keep the versions in `gradle/libs.versions.toml`: the Kotlin 2.4.21 Gradle plugin is required by Firebase BoM 35.3.0. |

### H4. Testing status of this submission

- Verified: Debug build, Android Lint (0 errors), 58/58 rules tests, and an end-to-end smoke test on a Pixel 7 emulator against the local Firebase emulators.
- **Pending:** testing against a real Firebase project (real Auth e-mails, Storage on Blaze, FCM delivery, the deployed Cloud Function). No real project configuration was available while the app was being built.
