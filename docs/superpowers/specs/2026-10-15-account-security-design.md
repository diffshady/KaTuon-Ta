# Account Security: Design

Date: 2026-10-15
Scope: sub-project 1 of 3 (Account security). Payments and Help/branding get their own specs.

## Goal
Replace the local, plain-text-password accounts in KaTuon Ta with Firebase-backed accounts that support:
email verification, temp passwords for shop admins, forgot/reset password, and a 6-digit emailed code for sensitive steps.
Everything must work on the free Firebase Spark plan (no Cloud Functions, no card).

## Requirements (from the user's list)
1. A user can tell that their account is valid (email verified).
2. A temp password can be changed only after validating through email (accountability).
3. Forgot password (students and shop admins).
4. Reset password.
5. Store/shop admin forgot password.
6. OTP (6-digit code) for security.

Out of scope here: payments, manual, FAQ chatbot, copyright notice, logo, shop payment history.

## Architecture
- **Firebase Auth** stores emails and passwords. Plain-text `password` is removed from `UserAccount` and `StudyHubRepository`.
- **Firestore `users/{uid}`** profile: `role`, `shopId`, `displayName`, `mustChangePassword`, `disabled`. Other app data stays in the existing local store.
- **Email sender:** free EmailJS or Brevo REST call from the app, used only for 6-digit codes and temp-password emails. The provider is chosen in the plan.
- **`AuthService`** (new, in `data/`): the only class that calls Firebase Auth, Firestore profiles and the email sender. Screens and the ViewModel call it.
- **`OtpManager`** (new, pure Kotlin, unit-tested): generates a 6-digit code, keeps only its hash and expiry, verifies it, and counts attempts.

## OTP rules
- 6 digits, expires after 10 minutes.
- Only a hash is stored (Firestore `otps/{uid}`).
- 5 wrong attempts lock the code; the user must request a new one.
- Resend is limited to once per 60 seconds.

## Flows
1. **Student sign-up:** create the Firebase user, send the verification link, and create the profile. Booking and payment are blocked until the email is verified. The profile screen shows "Verified" or a "Resend email" button.
2. **Shop admin creation (Super Admin):** the Super Admin enters the shop admin's email and shop. `AuthService` creates the Firebase user using a secondary `FirebaseApp` instance so the Super Admin stays signed in. It sets a random temp password, `mustChangePassword = true`, and emails the temp password.
3. **First login with a temp password:** the app forces the change-password screen. A 6-digit code is emailed. The flag clears only after a valid code and a new password (minimum 8 characters, different from the temp one).
4. **Forgot / reset password:** "Forgot password" on the login screen sends Firebase's reset email. The flow is the same for students and shop admins.
5. **Later password change:** requires the current password plus a valid emailed code.
6. **Disabled users:** the `disabled` flag in the profile blocks login after sign-in.

## Error handling
- Network failure: show a retry message and do not change local state.
- Wrong password or email: a single generic "Invalid email or password" message.
- Unverified student: login works, but booking and payment actions show a "Verify your email" prompt.
- Email send failure: show the error; the temp password is not marked as issued, and the Super Admin can resend.

## Known limits
- Codes are generated and checked in the app, so this is demo-grade security. A rooted device could bypass it. Moving this to Cloud Functions later (Blaze plan) should not change the screens.
- Free email-service monthly caps apply.
- Firebase's reset and verification email templates are only partly customizable on the free plan.
- Temp passwords are emailed, so they depend on inbox security. The forced change on first login limits the exposure.

## Testing
- Unit tests: `OtpManager` (expiry, attempts, resend limit, hash only), password rules, `mustChangePassword` gating, disabled-user gating.
- `AuthService` is behind an interface with a fake for tests, so existing tests keep working without Firebase.
- Manual: run on emulator with a real Firebase project (needs `google-services.json`).

## Prerequisites from the user
- Firebase project created, with Email/Password sign-in enabled, and `google-services.json` placed in `app/`.
- A free EmailJS or Brevo account and API key.
- Existing demo accounts need to be re-created or seeded in Firebase.
