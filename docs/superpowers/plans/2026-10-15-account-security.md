# Account Security Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace local plain-text-password accounts with Firebase Auth accounts that have email verification, temp passwords, forgot/reset password and a 6-digit emailed code for sensitive steps, all on the free Firebase Spark plan.

**Architecture:** A new `data/auth/` package holds pure, unit-tested logic (`OtpManager`, `PasswordRules`, `AuthService`) behind three small interfaces (`AuthBackend`, `ProfileStore`, `EmailSender`). Firebase and EmailJS implementations live beside them; tests use fakes. The existing local `StudyHubRepository` keeps a password-less mirror of each signed-in user so the rest of the app (places, bookings) is untouched.

**Tech Stack:** Kotlin 2.2, Jetpack Compose, Firebase Auth + Firestore (BoM 33.7.0, already in `app/build.gradle.kts`), `kotlinx-coroutines-play-services`, EmailJS REST API via `HttpURLConnection`, JUnit4.

**Spec:** `docs/superpowers/specs/2026-10-15-account-security-design.md`

## Global Constraints

- Free Firebase Spark plan only: no Cloud Functions, no Blaze-only features.
- OTP: 6 digits, expires after 10 minutes, only a SHA-256 hash stored, locked after 5 wrong attempts, resend at most once per 60 seconds.
- New password in the change flows: minimum 8 characters and different from the temp/current password.
- Wrong email or password shows one generic message: "Invalid email or password."
- Unverified students can log in but booking and payment actions show a "Verify your email" prompt.
- `UserAccount` no longer carries a password; old saved JSON with a `password` field must still load (`ignoreUnknownKeys` is already on in `StateStore`).
- EmailJS Service ID, Template ID and Public Key come from the git-ignored `local.properties` (`emailjs.serviceId`, `emailjs.templateId`, `emailjs.publicKey`) via `BuildConfig`, never hard-coded.
- Package root: `com.katuonta.app`; source root `app/src/main/java/com/katuonta/app/`; tests `app/src/test/java/com/katuonta/app/`.
- Unit-test command: `./gradlew testDebugUnitTest` (run from the inner `StudyHub` folder).

## Review Focus

- Email typed with capitals/spaces (`"  Steph@Gmail.com "`) must sign in the same account (normalize via `EmailRules.normalize`).
- Entering an OTP after it expired, or after the 5th wrong try, must fail with a message that says to request a new code, not "wrong code".
- Tapping "resend" twice within 60 seconds must not send a second email.
- A disabled user who signs in with correct credentials must be signed out again and told the account is disabled.
- Forgot-password for an email with no account must show the same success message (no account enumeration).
- Email send failure while creating a shop admin must not leave a profile that claims a temp password was issued.
- Super Admin must stay signed in after creating a shop admin.
- App restart with a saved session whose Firebase user is gone or whose profile is missing must land on Welcome, not crash.

---

### Task 1: OtpManager and PasswordRules (pure logic)

**Files:**
- Create: `data/auth/OtpManager.kt`, `data/auth/PasswordRules.kt`
- Test: `OtpManagerTest.kt`, `PasswordRulesTest.kt`

**Interfaces:**
- Produces:
  - `@Serializable data class OtpRecord(val hash: String, val issuedAt: Long, val expiresAt: Long, val attempts: Int = 0)`
  - `sealed interface OtpResult { data object Ok; data class Wrong(val record: OtpRecord, val attemptsLeft: Int); data object Expired; data object Locked }`
  - `class OtpManager(private val now: () -> Long = System::currentTimeMillis, private val nextCode: () -> Int = { SecureRandom().nextInt(1_000_000) })` with `fun issue(userId: String): Pair<String, OtpRecord>` (code zero-padded to 6 digits), `fun canResend(record: OtpRecord?): Boolean`, `fun verify(userId: String, record: OtpRecord, code: String): OtpResult`
  - `object PasswordRules { const val MIN_LENGTH = 8; fun problem(newPassword: String, oldPassword: String): String? }`

- [ ] **Step 1: Write failing tests** in `OtpManagerTest` using a mutable fake clock and fixed `nextCode`: `issue_pads_code_to_six_digits` (nextCode=42 → "000042"); `record_stores_hash_not_code` (`record.hash != code`, `!record.hash.contains(code)`); `verify_correct_code_is_Ok`; `verify_after_10_minutes_is_Expired` (advance clock 10 min + 1 ms); `fifth_wrong_attempt_locks` (4× Wrong with `attemptsLeft` 4,3,2,1, 5th → Locked, and the correct code afterwards is still Locked); `canResend_false_within_60s_true_after`; `canResend_true_when_record_null`. `PasswordRulesTest`: 7 chars → message mentioning "8"; same as old → message "must be different"; valid → null.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*OtpManagerTest" --tests "*PasswordRulesTest"`. Expected: FAIL (classes missing).
- [ ] **Step 3: Implement** both files. Hash is SHA-256 hex of `"$userId:$code"`; `verify` must check Locked (`attempts >= 5`) before Expired before comparing, and return `Wrong` with the record's `attempts + 1`.
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Commit** `feat(auth): OTP manager and password rules`.

---

### Task 2: AuthService with interfaces and fakes

**Files:**
- Create: `data/auth/AuthModels.kt`, `data/auth/AuthService.kt`
- Test: `AuthServiceTest.kt` (with `FakeAuthBackend`, `FakeProfileStore`, `FakeEmailSender` as private classes in `app/src/test/.../auth/Fakes.kt`)

**Interfaces:**
- Consumes: `OtpManager`, `OtpRecord`, `OtpResult`, `PasswordRules` (Task 1); `EmailRules.normalize` and `UserRole` (existing).
- Produces:
  - `data class AuthUser(val uid: String, val email: String, val emailVerified: Boolean)`
  - `@Serializable data class UserProfile(val uid: String, val name: String, val email: String, val role: UserRole, val studyPlaceId: String? = null, val mustChangePassword: Boolean = false, val disabled: Boolean = false)`
  - `interface AuthBackend { suspend fun signIn(email: String, password: String): Result<AuthUser>; suspend fun signUp(email: String, password: String): Result<AuthUser>; suspend fun createUserOnSecondaryApp(email: String, password: String): Result<String>; suspend fun sendVerificationEmail(): Result<Unit>; suspend fun reload(): Result<AuthUser?>; suspend fun sendPasswordReset(email: String): Result<Unit>; suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>; fun currentUser(): AuthUser?; fun signOut() }`
  - `interface ProfileStore { suspend fun get(uid: String): Result<UserProfile?>; suspend fun save(profile: UserProfile): Result<Unit>; suspend fun getOtp(uid: String): Result<OtpRecord?>; suspend fun saveOtp(uid: String, record: OtpRecord): Result<Unit> }`
  - `interface EmailSender { suspend fun send(to: String, subject: String, body: String): Result<Unit> }`
  - `data class SignedIn(val profile: UserProfile, val emailVerified: Boolean)`
  - `class AuthService(backend: AuthBackend, profiles: ProfileStore, email: EmailSender, otp: OtpManager = OtpManager(), tempPassword: () -> String = ::randomTempPassword)` with:
    `suspend fun signIn(email: String, password: String): Result<SignedIn>`,
    `suspend fun registerStudent(name: String, email: String, password: String): Result<SignedIn>`,
    `suspend fun createShopAdmin(actor: UserProfile, name: String, email: String, studyPlaceId: String): Result<UserProfile>`,
    `suspend fun forgotPassword(email: String): Result<Unit>`,
    `suspend fun requestOtp(): Result<Unit>`,
    `suspend fun changePassword(currentPassword: String, newPassword: String, code: String): Result<UserProfile>` (also clears `mustChangePassword`),
    `suspend fun resendVerification(): Result<Unit>`,
    `suspend fun refreshVerified(): Boolean`,
    `suspend fun setDisabled(actor: UserProfile, uid: String, disabled: Boolean): Result<Unit>`,
    `suspend fun restoreSession(): SignedIn?`,
    `fun signOut()`.
  - `fun randomTempPassword(): String` (12 chars, letters and digits, `SecureRandom`).

- [ ] **Step 1: Write failing tests**, one per Review Focus line plus the happy paths: `signIn_normalizes_email`; `signIn_wrong_password_returns_generic_message` ("Invalid email or password."); `signIn_disabled_user_signs_out_and_fails`; `registerStudent_creates_profile_and_sends_verification`; `createShopAdmin_requires_super_admin` (non-super actor fails); `createShopAdmin_emails_temp_password_and_sets_mustChange`; `createShopAdmin_email_failure_saves_no_profile`; `forgotPassword_unknown_email_still_succeeds`; `requestOtp_twice_within_60s_sends_one_email` and returns a failure the second time; `changePassword_with_good_code_clears_mustChange`; `changePassword_with_expired_code_says_request_new_code`; `changePassword_rejects_short_or_same_password_before_checking_code`; `restoreSession_returns_null_when_profile_missing`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*AuthServiceTest"`. Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** the models, interfaces and `AuthService`. All failures from the backend are mapped to the generic sign-in message in `signIn`; `forgotPassword` swallows "user not found" errors. `createShopAdmin` order: create on secondary app → send email → save profile (so an email failure leaves no profile; the orphan Firebase user is acceptable and a retry with the same email must handle "already exists" by returning a clear message).
- [ ] **Step 4: Run** the same command. Expected: PASS.
- [ ] **Step 5: Commit** `feat(auth): AuthService with fakes and tests`.

---

### Task 3: Firebase, Firestore and EmailJS implementations

**Files:**
- Create: `data/auth/FirebaseAuthBackend.kt`, `data/auth/FirestoreProfileStore.kt`, `data/auth/EmailJsSender.kt`, `firestore.rules` (project root of the inner `StudyHub` folder)
- Modify: `gradle/libs.versions.toml` (add `kotlinx-coroutines-play-services`), `app/build.gradle.kts` (dependency; `buildFeatures { buildConfig = true }`; `buildConfigField` for the three EmailJS values read from `local.properties`, default `""`), `StudyHubApplication.kt` (expose `val authService: AuthService`)
- Test: `EmailJsSenderTest.kt` (request-body building only)

**Interfaces:**
- Consumes: interfaces from Task 2.
- Produces: `class FirebaseAuthBackend(context: Context) : AuthBackend`, `class FirestoreProfileStore : ProfileStore` (collections `users/{uid}` and `otps/{uid}`), `class EmailJsSender(serviceId: String, templateId: String, publicKey: String) : EmailSender`, `internal fun emailJsBody(serviceId: String, templateId: String, publicKey: String, to: String, subject: String, message: String): String` (JSON with `service_id`, `template_id`, `user_id`, `template_params` {`to_email`, `subject`, `message`}), `StudyHubApplication.authService`.

- [ ] **Step 1: Write failing test** `emailJsBody_contains_all_params` parsing the JSON and asserting the five keys and that `template_params.to_email` equals the recipient.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*EmailJsSenderTest"`. Expected: FAIL.
- [ ] **Step 3: Implement** `emailJsBody` and `EmailJsSender` (POST to `https://api.emailjs.com/api/v1.0/email/send`, run on `Dispatchers.IO`, non-200 → `Result.failure` with the response text). Implement `FirebaseAuthBackend` with `.await()`; `createUserOnSecondaryApp` initialises a named `FirebaseApp` `"secondary"` from `FirebaseApp.getInstance().options`, creates the user, signs that instance out, and returns the uid. `changePassword` re-authenticates with `EmailAuthProvider.getCredential` first. Write `firestore.rules`: signed-in users read/write only `users/{their uid}` and `otps/{their uid}`; a Super Admin (profile `role == "SUPER_ADMIN"`) may read/write any `users/*`; everything else denied.
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest` then `./gradlew assembleDebug`. Expected: all tests PASS, build succeeds with `google-services.json` present.
- [ ] **Step 5: Manual, user action:** paste `firestore.rules` into Firebase console → Firestore → Rules → Publish; add the three `emailjs.*` lines to `local.properties`.
- [ ] **Step 6: Commit** `feat(auth): Firebase, Firestore and EmailJS implementations`.

---

### Task 4: Remove passwords from the local repository

**Files:**
- Modify: `data/Models.kt:33-41` (drop `password` from `UserAccount`), `data/StudyHubRepository.kt` (remove `login`, `changePassword`, password args and fields in `registerStudyPlace`/`createShopAdmin`; add `fun adoptAccount(profile: UserProfile): UserAccount` that adds or replaces the mirror user by `id = uid`, and `fun setMirrorEnabled`), `data/DemoSeed.kt` and `test/.../TestSeed.kt` (remove password values; keep the same account ids/emails), `README.md` (demo-accounts table)
- Test: update `DemoSeedTest.kt`, `EmailRulesTest.kt`, `OwnerFlowTest.kt` (only where they call removed functions); add `RepositoryAdoptTest.kt`

**Interfaces:**
- Consumes: `UserProfile` (Task 2).
- Produces: `StudyHubRepository.adoptAccount(profile: UserProfile): UserAccount`; `registerStudent(name: String, email: String, id: String): Result<UserAccount>` keeps name and email uniqueness checks and uses the Firebase uid as `id`; `createShopAdmin(actor: UserAccount, name: String, email: String, id: String, studyPlaceId: String): Result<UserAccount>`.

- [ ] **Step 1: Write failing tests**: `adoptAccount_adds_new_user_with_uid_as_id`; `adoptAccount_updates_existing_user_without_duplicating`; `adoptAccount_maps_disabled_to_enabled_false`; update existing tests to the new signatures (the name-uniqueness assertions in `EmailRulesTest` stay as they are).
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest`. Expected: FAIL (compile errors on removed/changed members).
- [ ] **Step 3: Implement** the changes above. Old saved JSON containing `"password"` must still load.
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest`. Expected: all PASS.
- [ ] **Step 5: Commit** `refactor(auth): drop local passwords, mirror Firebase users`.

---

### Task 5: ViewModel and screens

**Files:**
- Modify: `ui/StudyHubViewModel.kt` (login, registerStudent, registerShop, changePassword, createShopAdmin, setUserEnabled, logout, init session restore), `ui/Screen.kt` (add `ForgotPassword`, `ForceChangePassword`, `VerifyEmail`), `ui/StudyHubRoot.kt` (routes), `ui/auth/AuthScreens.kt` ("Forgot password?" link on `LoginScreen`), `ui/auth/OwnerRegistration.kt` (register via `AuthService`), `ui/shop/ShopAdminScreens.kt:593` (`ShopChangePasswordScreen` gets a code field and "Send code" button), `ui/superadmin/SuperAdminScreens.kt:331` (create-admin form drops the password field, says "A temporary password will be emailed"), `ui/student/*` (block booking/payment when unverified)
- Create: `ui/auth/ForgotPasswordScreen.kt`, `ui/auth/ForceChangePasswordScreen.kt`, `ui/auth/VerifyEmailBanner.kt`
- Test: `SessionGateTest.kt` for the pure gating function

**Interfaces:**
- Consumes: `AuthService` (Task 2), `StudyHubRepository.adoptAccount` (Task 4), `StudyHubApplication.authService` (Task 3).
- Produces: `fun nextScreenAfterSignIn(signedIn: SignedIn): Screen` (pure, top-level in `ui/StudyHubViewModel.kt`): `mustChangePassword` → `Screen.ForceChangePassword`; otherwise the role's home screen. `fun canBookOrPay(user: UserAccount, emailVerified: Boolean): Boolean` (students need `emailVerified`; admins always true). ViewModel exposes `val emailVerified: StateFlow<Boolean>`.

- [ ] **Step 1: Write failing tests**: `temp_password_user_goes_to_force_change`; `verified_student_goes_to_student_home`; `unverified_student_cannot_book_or_pay`; `shop_admin_can_act_without_student_verification`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*SessionGateTest"`. Expected: FAIL.
- [ ] **Step 3: Implement** the gating functions, then the ViewModel changes (run `AuthService` calls in `viewModelScope.launch`; on sign-in call `repository.adoptAccount`, persist `session.userId`; on init call `restoreSession()` and fall back to Welcome on null) and the screens. Show "Verify your email" with a Resend button on the student home and when a booking/payment is attempted; poll `refreshVerified()` when the app resumes.
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`. Expected: PASS and build succeeds.
- [ ] **Step 5: Commit** `feat(auth): sign-in, verification, forgot/reset and OTP screens`.

---

### Task 6: End-to-end check on the emulator

**Files:**
- Modify: `README.md` (setup section: Firebase project, `google-services.json`, EmailJS keys in `local.properties`, how to create the first Super Admin)

- [ ] **Step 1: Manual, user action:** in Firebase console create the Super Admin (Authentication → Add user), then add Firestore `users/{that uid}` with fields `uid`, `name`, `email`, `role: "SUPER_ADMIN"`, `mustChangePassword: false`, `disabled: false`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest` then `./gradlew installDebug` on `emulator-5554` and relaunch the app.
- [ ] **Step 3: Verify by hand and report each result:** student sign-up receives the verification link and booking unlocks after clicking it; Super Admin creates a shop admin and the Super Admin stays signed in; the shop admin signs in with the emailed temp password, is forced to change it, and needs the emailed code; forgot-password email arrives; a disabled user cannot sign in; 5 wrong codes lock the code.
- [ ] **Step 4: Commit** `docs: Firebase and EmailJS setup`.
