# AutoCare Hub

An Android app for tracking personal vehicle care: vehicles, service history, expenses, reminders, a directory of service providers and a rule-based care assistant, with an admin panel. It uses Firebase as its only backend.

MAD semester project by team **AutoSync**, IST Islamabad.

| Member | Reg. no. | Modules |
|---|---|---|
| Mudasir Ahmed (Team Lead) | 240201031 | Authentication, Profile, Vehicle Management, Admin Panel |
| M. Hamza Tariq | 240201055 | Maintenance Records, Expenses, Reminders, Dashboard |
| Hassan Ali | 240201075 | Service Provider Directory, Care Assistant |

> **Before you build:** this repository does **not** contain `app/google-services.json`. Each team creates its own Firebase project and downloads that file, as described in [Firebase_Setup_and_Run_Guide.md](Firebase_Setup_and_Run_Guide.md). The app will not build without it.

---

## Features

| Module | What it does |
|---|---|
| Authentication | Email/password sign-up and login, password reset email, logout, session restore at launch (Splash). Sign-up checks: name 2–100 letters, a valid e-mail (stored lower-case), a phone number valid for the chosen country, and a password of 8–128 characters with at least one letter and one number. |
| Profile | View profile, edit name and phone (country picker + number), profile photo (system photo picker, compressed). |
| Phone numbers | The user first picks a country (Pakistan by default, searchable list), then types the number the local way (e.g. 0300 1234567). Google's libphonenumber checks it is a real number for that country. It is stored in international E.164 form (+923001234567) and shown as "+92 300 1234567". Used in sign-up, profile, admin user edit and provider forms. |
| Photos | Saved to Cloud Storage when the project has it (Blaze plan). On the free Spark plan, or if the upload fails, a small JPEG (profile ≤ 320 px, vehicle ≤ 800 px, receipt ≤ 1100 px) is stored inside the Firestore document as a `data:image/jpeg;base64,…` string. If neither works, the screen shows an error and stays open; it never says "saved" without the photo. |
| Vehicles | Add, edit, delete and search vehicles; vehicle details with service and expense totals; share a vehicle summary. |
| Maintenance | Service records with category, mileage, cost, provider and notes. Can also create the matching expense in the same batch write, and updates the vehicle's mileage. Search plus vehicle and category filters. |
| Expenses | Dashboard (total, this month, transactions, category breakdown); history with filters; add, edit, delete; optional receipt image. |
| Reminders | Date-based reminders (with an optional due mileage for reference) and statuses *upcoming / due soon / overdue / completed*; local notifications. |
| Service providers | Searchable directory with service chips, ratings, opening hours; Call (dialer), Map and Share. Sample listings are clearly labelled **DEMO**. |
| Care assistant | Offline, rule-based chat for common car-care questions. It is labelled in the UI as *"Rule-based demo - not a real AI"* and always advises a qualified mechanic for serious problems. |
| Settings | Notification on/off, "check reminders now", test notification, FCM token display, light/dark/system theme, about, help, logout. |
| Admin panel | System statistics; manage users (edit name/phone/role, delete Firestore data and images); view and delete any vehicle; add, edit and delete providers; add or remove demo providers. |

Navigation is a single `MainActivity` with a bottom navigation bar (Home, Vehicles, Service, Expenses, Reminders) and a navigation drawer for everything else. In total there are 30 screens: 3 activities (Splash, Login, Register) and 27 fragments.

## Technology

- Kotlin, XML layouts with ViewBinding (no Jetpack Compose)
- Single-activity, fragment-based navigation with a correct back stack
- MVVM: **Fragment → ViewModel → Repository → Firebase**, with `LiveData` and coroutines
- Firebase (BoM 35.3.0): Authentication, Cloud Firestore, Cloud Storage (optional), Cloud Messaging
- libphonenumber 9.0.44 (country-aware phone validation), AndroidX ExifInterface (photo orientation)
- WorkManager for the local reminder check every 12 hours
- Material Components 3, navy/teal design system, vector icons only, light and dark themes
- No Room or SQLite. `SharedPreferences` holds only small preferences: theme, notifications on/off, whether the permission was asked, "remember me".
- AGP 9.4.1, Kotlin 2.4.21, compileSdk/targetSdk 37, minSdk 24

## Project structure

```
AutoCareHub/
├── app/src/main/java/com/autosync/autocarehub/
│   ├── AutoCareApp.kt, MainActivity.kt   Application class; single host activity
│   ├── auth/            Splash, Login, Register activities
│   ├── data/model/      Firestore data classes and enums
│   ├── data/repository/ One repository per collection, plus Auth, Storage, Admin, Notification
│   ├── data/remote/     FirebaseProvider (instances and emulator switch), FcmService
│   ├── data/assistant/  Rule-based AssistantEngine
│   ├── data/demo/       Clearly-labelled sample providers
│   ├── viewmodel/       ViewModels, UiState, form data
│   ├── ui/              Fragments grouped by module, plus ui/common base classes
│   ├── adapter/         RecyclerView ListAdapters (DiffUtil)
│   └── utils/           Validation, formatting, notifications, worker, session, intents
├── app/src/debug/       Debug-only manifest and network config for the local emulators
├── firestore.rules      Firestore security rules
├── storage.rules        Cloud Storage security rules
├── firestore.indexes.json
├── firebase.json        Firebase CLI config (rules, functions, emulators)
├── functions/           OPTIONAL Cloud Function for server-side reminder push (Blaze plan)
└── firebase-tests/      Automated security-rules tests (58 cases) for the local emulators
```

## Firestore data model

| Collection | Key fields | Who can access |
|---|---|---|
| `users/{uid}` | fullName, email, phone, role (`user`/`admin`), profileImageUrl, fcmToken, createdAt | The owner reads and edits their own non-privileged fields; admins read all and may change roles |
| `vehicles` | userId, brand, model, year, registrationNumber, vehicleType, fuelType, transmission, mileage, status, imageUrl | The owner (queries must filter `userId`); admins |
| `serviceRecords` | userId, vehicleId, serviceType, serviceDate, mileage, cost, providerName, description, notes | The owner; admins |
| `expenses` | userId, vehicleId, title, category, amount (> 0), expenseDate, description, receiptUrl, serviceRecordId (set when created from a service record) | The owner; admins |
| `reminders` | userId, vehicleId, title, category, dueDate, dueMileage, notes, status, isCompleted | The owner; admins |
| `serviceProviders` | name, address, phone, services[], rating 0–5, openingHours, website, isActive, isDemo | Any signed-in user reads; only admins write |

No passwords are ever stored in Firestore, SharedPreferences or logs. Passwords go only to Firebase Authentication.

## Security model

- **Rules are the enforcement layer.** Hiding admin screens in Kotlin is only convenience. [firestore.rules](firestore.rules) stops a user from creating their profile as admin, promoting themselves, changing their e-mail, or reading or writing another user's documents. It also validates field types and ranges, phone numbers (E.164), name length, and photo fields (an http(s) URL, or an inline JPEG data URI under a per-field size cap).
- Admin is recognised by a custom claim `admin: true` **or** `role == "admin"` in the caller's own `users` document. Only an existing admin, or the Firebase Console, can set that role.
- [storage.rules](storage.rules) limits uploads to `users/{uid}/…`, to the owner only, to images under 5 MB.
- No service-account key, admin credential or private API key is in the Android project.
- An admin cannot change their own role or delete their own data from the app, so the system cannot be left without an admin by accident.

## Notifications

1. **Local (always available, free plan):** `ReminderWorker` (WorkManager) runs about every 12 hours while notifications are enabled. It recalculates reminder statuses and posts a notification for due and overdue reminders. Tapping the notification opens that reminder. Settings → *Check now* runs it immediately.
2. **FCM (receive side implemented):** `FcmService` handles incoming messages, saves and refreshes the device token in `users/{uid}.fcmToken`, and uses the same channel and tap navigation.
3. **Server-scheduled push (optional, NOT active by default):** [functions/index.js](functions/index.js) contains a scheduled Cloud Function (`sendDueReminders`, daily 09:00 Asia/Karachi). It works **only after** you deploy it on the Blaze plan. Until then the app does **not** receive scheduled reminder pushes from the server; the local worker is what notifies the user.

## Build and run (short version)

1. Follow [Firebase_Setup_and_Run_Guide.md](Firebase_Setup_and_Run_Guide.md) to create the Firebase project, place `app/google-services.json`, and publish the rules.
2. Open the `AutoCareHub` folder in Android Studio, let Gradle sync (JDK 21 is fine for the Android build), and run the `app` configuration on a device or emulator (Android 7.0+).
3. Register an account, then make it an admin in the Firebase Console (guide, section E) if you need the admin panel.

## Performance

Optimised without changing features, screens, validation or data (2026-12-21):

- **Parallel reads:** screens that load the vehicle list *and* their own data (service records, expenses, reminders, their detail and edit screens, vehicle details, admin user details and all-vehicles) now start both reads at the same time instead of one after the other. Deleting a vehicle or a user's data runs its look-ups in parallel; sign-up writes the profile and the display name in parallel.
- **Faster start:** the splash screen checks the session and reads the profile at the same time (a missing profile is still only re-created after the session check). The drawer shows the profile from login immediately while it refreshes.
- **Photos off the UI thread:** photos stored inside documents are decoded by Coil on a background thread, with a memory-cache key, instead of on the UI thread for every list row.
- **Country list:** built from libphonenumber's calling-code table (the same 245 countries) instead of loading every country's metadata file.

Measured on a Pixel 7 emulator (Android 17) against the local Firebase emulators with the emulator's EDGE latency profile, with timing logs in a test build only:

| Measurement | Before | After |
|---|---|---|
| Splash routing on restart (median) | 1,338 ms (9 runs) | 808 ms (6 runs) |
| Country list build (desktop JVM) | ~82 ms | ~19 ms |
| Home dashboard after restart | 1.5–3.0 s | 1.9–2.4 s (no measurable change) |

Individual list screens loaded faster in these runs (e.g. reminders 292–328 ms → 183–186 ms), but the unchanged Vehicles list varied just as much, so that part cannot be separated from emulator noise. A background "warm-up" of the country list was tried and **removed**, because it made the dashboard slower after a restart.

## Testing that has been done

| Check | Result |
|---|---|
| `assembleDebug` (with a compile-only test config outside this repository) | Builds, 0 Kotlin warnings |
| Android Lint (`lintDebug`) | 0 errors |
| Security-rules tests (`firebase-tests`, local emulators) | 58/58 pass |
| Sign-up form on the emulator (after the phone/constraints update) | Country picker and search, "not valid for India" for a Pakistani number, name/e-mail/password errors, centred header text at 130 % font size |
| End-to-end smoke test on a Pixel 7 emulator (Android 17) against local Firebase **emulators** with the real rules | Register, vehicles, service record + linked expense, reminders + local notification tap, assistant, providers + Call/Map/Share intents, admin panel, profile edit, light/dark theme, cascading delete, logout and login (including a wrong password), recovery from a session whose account no longer exists |

**Testing against a real Firebase project is still pending**, because no real project configuration was available while the app was built. Password-reset e-mail delivery and real FCM push delivery have not been tested end to end.

## Known limitations

- Deleting a user in the admin panel deletes their Firestore data and images. The Firebase **Authentication** account must still be deleted in the Console, because the client SDK cannot delete other users.
- The care assistant uses keyword rules, not AI.
- Demo providers are fictional sample data with placeholder phone numbers.
- On the free Spark plan photos are stored as small inline images in Firestore, so they are lower resolution than Storage uploads and count towards Firestore storage and read size.
- Accounts created before the 8-character password rule can still sign in; the new rule applies to new sign-ups.
- Firestore offline cache is the SDK default. There is no separate offline database, by design.
- The FCM registration-token API is deprecated in recent `firebase-messaging` versions. The app still uses it on purpose (see the guide's "FCM token API note").
