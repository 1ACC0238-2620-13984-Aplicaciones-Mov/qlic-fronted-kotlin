package com.qlic.mobile.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import com.qlic.mobile.MainActivity
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class BackendSmokeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun personalAndSharedAccountsShowLiveDataWithTheirOwnPermissions() {
        val args = InstrumentationRegistry.getArguments()
        val required = listOf("ownerEmail", "ownerPassword", "accountId", "tankId")
        val collaborators = listOf("viewer" to false, "operator" to true).filter { (role, _) ->
            !args.getString("${role}Email").isNullOrBlank() && !args.getString("${role}Password").isNullOrBlank()
        }
        assumeTrue(required.all { !args.getString(it).isNullOrBlank() } && collaborators.isNotEmpty())

        signIn(args.getString("ownerEmail").orEmpty(), args.getString("ownerPassword").orEmpty())
        verifyDashboard()
        tap("bottom-nav-reports")
        waitFor("reports-period")
        compose.onNodeWithTag("reports-empty").assertDoesNotExist()
        showTank(args.getString("tankId").orEmpty(), canWrite = true)
        signOut()

        collaborators.forEach { (role, canWrite) ->
            val password = args.getString("${role}Password").orEmpty()
            signIn(args.getString("${role}Email").orEmpty(), password)
            tap("bottom-nav-more")
            tap("more-sharing")
            val switchTag = "sharing-switch-${args.getString("accountId")}"
            waitFor(switchTag)
            compose.onNodeWithTag(switchTag).performScrollTo().performClick()
            waitFor("auth-switch-password")
            fill("auth-switch-password", password)
            tap("auth-switch-confirm")
            verifyDashboard()
            showTank(args.getString("tankId").orEmpty(), canWrite)
            signOut()
        }
    }

    private fun signIn(email: String, password: String) {
        waitFor("welcome-sign-in")
        tap("welcome-sign-in")
        waitFor("auth-email")
        fill("auth-email", email)
        fill("auth-password", password)
        compose.onNodeWithTag("auth-submit").performScrollTo().performClick()
        waitFor("screen-dashboard")
    }

    private fun signOut() {
        tap("bottom-nav-more")
        tap("more-account")
        compose.onNodeWithTag("account-sign-out").performScrollTo().performClick()
        waitFor("welcome-sign-in")
    }

    private fun verifyDashboard() {
        val metric = hasTestTag("dashboard-today-liters") and hasText("42", substring = true)
        compose.waitUntil(timeoutMillis = 60_000) {
            compose.onAllNodes(metric, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun showTank(tankId: String, canWrite: Boolean) {
        tap("bottom-nav-business")
        tap("business-tanks")
        waitFor("tank-$tankId")
        if (canWrite) {
            compose.onNodeWithTag("tanks-add").assertIsDisplayed()
        } else {
            compose.onNodeWithTag("tanks-add").assertDoesNotExist()
        }
    }

    private fun fill(tag: String, text: String) {
        val field = hasSetTextAction() and (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag)))
        compose.onNode(field, useUnmergedTree = true).performTextReplacement(text)
    }

    private fun tap(tag: String) = compose.onNodeWithTag(tag).performClick()

    private fun waitFor(tag: String) {
        compose.waitUntil(timeoutMillis = 60_000) {
            compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
