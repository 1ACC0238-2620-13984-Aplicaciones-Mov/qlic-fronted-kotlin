package com.qlic.mobile.feature.account

import com.qlic.mobile.core.network.ApiResult
import com.qlic.mobile.feature.auth.domain.AccountPermission
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {
    @Test
    fun `viewer can update personal data without sending the shared account name`() = runTest {
        val repository = FakeAccountRepository(AccountPermission.Viewer)
        val viewModel = AccountViewModel(repository, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        viewModel.edit()
        viewModel.onNameChanged("Ana Ruiz")
        viewModel.onPhoneChanged(" 999888777 ")
        viewModel.onAccountNameChanged("Other name")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(ProfileUpdate("Ana Ruiz", "999888777", null), repository.update)
        assertEquals("Tienda", viewModel.state.value.profile?.accountName)
        assertTrue(viewModel.state.value.saved)
    }

    @Test
    fun `owner cannot submit a blank profile name`() = runTest {
        val repository = FakeAccountRepository(AccountPermission.Owner)
        val viewModel = AccountViewModel(repository, StandardTestDispatcher(testScheduler))
        advanceUntilIdle()

        viewModel.edit()
        viewModel.onNameChanged(" ")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(ProfileError.InvalidInput, viewModel.state.value.error)
        assertNull(repository.update)
    }

    private class FakeAccountRepository(permission: AccountPermission) : AccountRepository {
        private val profile = AccountProfile("own", "Tienda", "ana@qlic.com", "Ana", null, permission)
        var update: ProfileUpdate? = null

        override suspend fun getProfile(): ApiResult<AccountProfile> = ApiResult.Success(profile)

        override suspend fun updateProfile(request: ProfileUpdate): ApiResult<AccountProfile> {
            update = request
            return ApiResult.Success(profile.copy(fullName = request.fullName, phone = request.phone))
        }
    }
}
