# KaTuon Ta

An Android app for finding and booking study spots — cafés, libraries and coworking spaces — in General Santos City, South Cotabato.

Built with Kotlin and Jetpack Compose (Material 3).

## Features

**Students**
- Discover study places with search and category filters (Cafés, Libraries, Coworking, Quiet)
- Place details: photos, amenities, promos, study info, hours, menu, reviews, and **View on map** (Google Maps)
- Hourly booking: pick an area, date (calendar), start time and length; availability is checked hour by hour
- Tables of different sizes with their own hourly price; the price is shown before booking
- Pay accepted bookings with GCash or Maya (simulated) and get an e-receipt
- Cancel bookings with automatic refunds (full refund 24+ hours before start, 50% after)
- Save favourite places, leave reviews, report listings

**Shop Admins** (each limited to their own study place)
- Edit place profile, opening hours, map pin, study areas, table sizes and prices
- Manage menu and promotions
- Accept, reject, complete or cancel reservations; reply to reviews

**Super Admin**
- Approve, reject or disable study places
- Create Shop Admin accounts, enable/disable users
- Resolve reported content

## Running the app

1. Open this folder in Android Studio (Ladybug or newer).
2. Let Gradle sync, then press **Run ▶** on an emulator or a phone (Android 7.0 / API 24 or newer).

Run the unit tests with:

```
./gradlew testDebugUnitTest
```

## Accounts and security setup

Accounts use **Firebase Authentication** (free Spark plan); profiles live in **Firestore**. One-time setup:

1. Create a Firebase project, add an Android app with package `com.katuonta.app`, and put its `google-services.json` in `app/`.
2. Authentication → Sign-in method → enable **Email/Password**. Create a Firestore database.
3. Firestore → Rules → paste `firestore.rules` from the project root → **Publish**.
4. Create a free [EmailJS](https://www.emailjs.com) service and template (recipient `{{to_email}}`, body `{{message}}`) and add to `local.properties`:
   ```
   emailjs.serviceId=...
   emailjs.templateId=...
   emailjs.publicKey=...
   ```
5. Create the first Super Admin by hand: Authentication → Add user, then in Firestore add `users/<that user's UID>` with fields `uid`, `name`, `email` (strings), `role` = `SUPER_ADMIN`, `mustChangePassword` = `false`, `disabled` = `false`.

How it works: students verify their email by link before booking or paying; the Super Admin creates Shop Admins, who get a temporary password by email and must change it (with a 6-digit emailed code) on first sign-in; "Forgot password" sends Firebase's reset link. The 6-digit codes are made and checked in the app, so this is demo-grade security.

The sample shop admins in the demo data (e.g. `akbri@katuonta.app`) are placeholders and cannot sign in; create a real Shop Admin for each place from the Super Admin screen.

## Notes and limitations

- **Accounts are online, other data is local.** Sign-in is handled by Firebase, but places, bookings and payments are still stored on each device (`data/StudyHubRepository.kt`), so they are not shared between phones.
- **Payments are simulated** — no real money is charged.
- Demo places, addresses and map pins are fictional (approximate locations in General Santos City).

## Project structure

```
app/src/main/java/com/katuonta/app/
├── data/        Models, repository (in-memory data + business rules), booking & email rules
├── security/    Access control (shop admins can only touch their own place)
└── ui/          Compose screens: auth, student, shop, superadmin, shared components, theme
```
