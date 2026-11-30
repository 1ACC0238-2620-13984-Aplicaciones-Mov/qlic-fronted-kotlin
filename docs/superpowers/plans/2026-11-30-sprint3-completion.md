# Sprint 3 completion Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Complete password recovery, consumption tariff, monthly goal and safe push-registration preparation in the Kotlin app.

**Architecture:** Extend the existing Retrofit APIs and feature ViewModels instead of introducing another data layer. Password recovery remains unauthenticated in the auth feature; tariff and goals live beside the existing reports data and presentation flow. Push registration uses an injectable provider that does nothing until Firebase configuration exists.

**Tech Stack:** Kotlin, Jetpack Compose, Retrofit, Gson, Kotlin coroutines, JUnit.

**Spec:** `docs/specs/2026-11-30-sprint3-completion-design.md`

## Global Constraints

- Use the deployed API base URL and its `Accept-Language: es-419` behavior.
- Never persist reset tokens or passwords.
- Do not add Firebase dependencies or a `google-services.json` placeholder.
- Register a push token only when a provider supplies a nonblank real token.
- Preserve current authenticated report data if tariff or goal loading fails.
- Use tests first; each new behavior must fail before its implementation is added.

## Review Focus

- Invalid or mismatched reset passwords must not send a confirmation request; covered in Task 1.
- Unknown email responses must show a neutral recovery confirmation; covered in Task 1.
- A 404 goal must render an empty configuration state rather than a report failure; covered in Task 2.
- A 403 tariff or goal update must leave the existing report visible; covered in Task 2.
- A missing Firebase token must result in no registration request; covered in Task 3.

---

### Task 1: Password recovery flow

**Files:**
- Modify: `app/src/main/java/com/qlic/mobile/feature/auth/data/AuthApi.kt`
- Modify: `app/src/main/java/com/qlic/mobile/feature/auth/data/AuthRepositoryImpl.kt`
- Modify: `app/src/main/java/com/qlic/mobile/feature/auth/domain/AuthRepository.kt`
- Modify: `app/src/main/java/com/qlic/mobile/feature/auth/presentation/AuthUiState.kt`
- Modify: `app/src/main/java/com/qlic/mobile/feature/auth/presentation/AuthViewModel.kt`
- Modify: `app/src/main/java/com/qlic/mobile/feature/auth/presentation/AuthScreen.kt`
- Test: `app/src/test/java/com/qlic/mobile/feature/auth/presentation/AuthViewModelTest.kt`

**Interfaces:**
- Consumes: unauthenticated `POST /api/v1/authentication/password-reset/request` and `/confirm`.
- Produces: `requestPasswordReset(email: String)` and `confirmPasswordReset(token: String, newPassword: String)` state transitions for the auth screen.

- [ ] **Step 1: Write failing ViewModel tests**

Test that a valid email reaches the request use case and reaches a neutral success state; test that mismatched or too-short password data does not call confirmation; test a successful confirmation returns to sign-in.

- [ ] **Step 2: Run the auth ViewModel test class to verify it fails**

Run: `./gradlew.bat testDebugUnitTest --tests "com.qlic.mobile.feature.auth.presentation.AuthViewModelTest" --no-daemon`

Expected: FAIL because reset events and repository methods do not exist.

- [ ] **Step 3: Add reset DTOs and repository methods**

Add the two Retrofit calls and map API failures through existing `ApiResult`; keep the reset token and new password only in the UI state.

- [ ] **Step 4: Add the request and confirmation UI**

Expose “Forgot password?” on sign-in, then provide request and token-confirmation forms with validation and the neutral confirmation text.

- [ ] **Step 5: Run the auth ViewModel test class to verify it passes**

Run: `./gradlew.bat testDebugUnitTest --tests "com.qlic.mobile.feature.auth.presentation.AuthViewModelTest" --no-daemon`

Expected: PASS.

- [ ] **Step 6: Commit**

`git commit -am "feat(auth): add password recovery flow"`

### Task 2: Tariff and monthly goal in reports

**Files:**
- Modify: `app/src/main/java/com/qlic/mobile/feature/reports/data/ReportsApi.kt`
- Modify: `app/src/main/java/com/qlic/mobile/feature/reports/presentation/ReportsViewModel.kt`
- Modify: `app/src/main/java/com/qlic/mobile/feature/reports/presentation/ReportsScreen.kt`
- Modify: `app/src/main/res/values/sprint_strings.xml`
- Modify: `app/src/main/res/values-b+es+419/sprint_strings.xml`
- Test: `app/src/test/java/com/qlic/mobile/feature/reports/presentation/ReportsViewModelTest.kt`

**Interfaces:**
- Consumes: `GET/PUT /api/v1/consumption/tariff` and `GET/PUT /api/v1/consumption/goals/{month}`.
- Produces: `ReportsUiState.tariff`, `ReportsUiState.goal`, `saveTariff(...)`, and `saveGoal(reductionPercentage: String)`.

- [ ] **Step 1: Write failing report ViewModel tests**

Test loading a tariff and month goal alongside the period report; test a 404 goal yields an empty goal state; test 403 updates preserve the loaded report and expose a permission error.

- [ ] **Step 2: Run the reports ViewModel test class to verify it fails**

Run: `./gradlew.bat testDebugUnitTest --tests "com.qlic.mobile.feature.reports.presentation.ReportsViewModelTest" --no-daemon`

Expected: FAIL because tariff and goal methods and state are absent.

- [ ] **Step 3: Add contract DTOs and ViewModel behavior**

Add Retrofit DTOs for `TariffResource` and `SustainabilityGoalResource`; use the current report month as the goal path and update only the tariff/goal portions of `ReportsUiState` after mutations.

- [ ] **Step 4: Add report configuration cards**

Render tariff category, optional price, current reduction target, baseline, consumption, and progress/status. Disable save controls while requests are pending and use existing error presentation for denied updates.

- [ ] **Step 5: Run the reports ViewModel test class to verify it passes**

Run: `./gradlew.bat testDebugUnitTest --tests "com.qlic.mobile.feature.reports.presentation.ReportsViewModelTest" --no-daemon`

Expected: PASS.

- [ ] **Step 6: Commit**

`git commit -am "feat(reports): add tariff and monthly goal"`

### Task 3: Safe push registration seam

**Files:**
- Create: `app/src/main/java/com/qlic/mobile/feature/notifications/data/NotificationsApi.kt`
- Create: `app/src/main/java/com/qlic/mobile/feature/notifications/domain/PushTokenProvider.kt`
- Modify: `app/src/main/java/com/qlic/mobile/QlicApplication.kt`
- Modify: `app/src/main/java/com/qlic/mobile/feature/auth/presentation/AuthViewModel.kt`
- Test: `app/src/test/java/com/qlic/mobile/feature/notifications/domain/PushTokenProviderTest.kt`

**Interfaces:**
- Consumes: authenticated `POST/DELETE /api/v1/notifications/device-tokens`.
- Produces: `PushTokenProvider.currentToken(): String?` and `registerIfAvailable(): ApiResult<Unit>`.

- [ ] **Step 1: Write failing push-provider tests**

Test that the disabled provider returns null and that registration is skipped when the token is null, blank, or absent.

- [ ] **Step 2: Run the push-provider test class to verify it fails**

Run: `./gradlew.bat testDebugUnitTest --tests "com.qlic.mobile.feature.notifications.domain.PushTokenProviderTest" --no-daemon`

Expected: FAIL because the notification feature does not exist.

- [ ] **Step 3: Add the disabled provider and notification API**

Create the Retrofit contract and no-op provider. Trigger registration only after a successful sign-in or account switch and only when `currentToken()` is nonblank; omit Firebase dependencies and configuration.

- [ ] **Step 4: Run the push-provider test class to verify it passes**

Run: `./gradlew.bat testDebugUnitTest --tests "com.qlic.mobile.feature.notifications.domain.PushTokenProviderTest" --no-daemon`

Expected: PASS.

- [ ] **Step 5: Commit**

`git commit -am "feat(notifications): prepare safe push registration"`

### Task 4: Whole-app verification

**Files:**
- Modify: `README.md`

**Interfaces:**
- Consumes: the three completed feature contracts.
- Produces: an updated setup note that Firebase activation requires the official `google-services.json`.

- [ ] **Step 1: Update README setup notes**

Document password recovery, consumption settings and the Firebase configuration prerequisite without placing any credential in source control.

- [ ] **Step 2: Run the full verification suite**

Run: `./gradlew.bat testDebugUnitTest assembleDebug --no-daemon`

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Commit**

`git commit -am "docs: document Sprint 3 completion setup"`
