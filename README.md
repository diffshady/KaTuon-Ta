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

## Demo accounts

| Role | Email | Password |
|---|---|---|
| Super Admin | superadmin@katuonta.app | admin123 |
| Shop Admin – Bean & Quiet Coffee | coffeea@katuonta.app | shop123 |
| Shop Admin – Campus Brew | coffeeb@katuonta.app | shop123 |
| Shop Admin – Riverside Public Library | library@katuonta.app | shop123 |
| Shop Admin – Focus Loft Coworking | cowork@katuonta.app | shop123 |
| Student – Alex Rivera | student@katuonta.app | student123 |
| Student – Mia Santos | mia@katuonta.app | student123 |

## Notes and limitations

- **No database yet.** All data lives in memory (`data/StudyHubRepository.kt`, seeded by `seed()`), so bookings, payments and new accounts reset when the app restarts. Only the signed-in user is remembered.
- **Payments are simulated** — no real money is charged.
- Demo places, addresses and map pins are fictional (approximate locations in General Santos City).

## Project structure

```
app/src/main/java/com/katuonta/app/
├── data/        Models, repository (in-memory data + business rules), booking & email rules
├── security/    Access control (shop admins can only touch their own place)
└── ui/          Compose screens: auth, student, shop, superadmin, shared components, theme
```
