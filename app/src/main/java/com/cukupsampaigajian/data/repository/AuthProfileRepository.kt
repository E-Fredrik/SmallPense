package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.dto.ProfileDto
import com.cukupsampaigajian.data.local.LocalPreferences
import com.cukupsampaigajian.ui.model.PayCycle
import com.cukupsampaigajian.ui.model.UserProfile
import com.cukupsampaigajian.utils.DateUtils
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

sealed class SignUpOutcome {
    data object Authenticated : SignUpOutcome()
    data class VerificationRequired(val email: String) : SignUpOutcome()
}

interface AuthProfileRepository {
    val profile: StateFlow<UserProfile>
    val isOnboardingComplete: StateFlow<Boolean>
    val userEmail: StateFlow<String?>
    suspend fun ensureSignedIn(): String
    suspend fun signInWithEmail(email: String, password: String): Result<String>
    suspend fun signUpWithEmail(email: String, password: String): Result<SignUpOutcome>
    suspend fun signOut()
    suspend fun saveProfile(paydayDay: Int, monthlyIncome: Long, estimatedDailySpend: Long, targetEndBalance: Long = 0L)
    suspend fun updateTargetEndBalance(targetEndBalance: Long)
    fun reopenOnboarding()
    fun currentPayCycle(today: LocalDate = DateUtils.todayJakarta()): PayCycle
}

class DefaultAuthProfileRepository(
    private val localPrefs: LocalPreferences,
    private val supabase: SupabaseClient?
) : AuthProfileRepository {

    private val _profile = MutableStateFlow(
        UserProfile(
            userId = LOCAL_USER_ID,
            paydayDay = localPrefs.paydayDay,
            monthlyIncome = localPrefs.monthlyIncome,
            estimatedDailySpend = localPrefs.estimatedDailySpend,
            targetEndBalance = localPrefs.targetEndBalance
        )
    )
    override val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _isOnboardingComplete = MutableStateFlow(localPrefs.onboardingComplete)
    override val isOnboardingComplete: StateFlow<Boolean> = _isOnboardingComplete.asStateFlow()

    private val _userEmail = MutableStateFlow<String?>(null)
    override val userEmail: StateFlow<String?> = _userEmail.asStateFlow()

    override suspend fun ensureSignedIn(): String {
        val client = supabase ?: return _profile.value.userId
        val session = runCatching { client.auth.currentSessionOrNull() }.getOrNull()
        val user = session?.user
        if (user != null) {
            _userEmail.value = user.email
            _profile.value = _profile.value.copy(userId = user.id)
            pullRemoteProfile(client, user.id)
            return user.id
        }
        return _profile.value.userId
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<String> {
        val client = supabase ?: return Result.failure(IllegalStateException("Supabase belum dikonfigurasi."))
        return runCatching {
            client.auth.signInWith(Email) {
                this.email = email
                this.password = password
            }
            val user = client.auth.currentSessionOrNull()?.user
                ?: error("Sesi tidak ditemukan setelah masuk.")
            _userEmail.value = user.email ?: email
            _profile.value = _profile.value.copy(userId = user.id)
            pullRemoteProfile(client, user.id)
            user.id
        }
    }

    override suspend fun signUpWithEmail(email: String, password: String): Result<SignUpOutcome> {
        val client = supabase ?: return Result.failure(IllegalStateException("Supabase belum dikonfigurasi."))
        return runCatching {
            client.auth.signUpWith(Email) {
                this.email = email
                this.password = password
            }
            val user = client.auth.currentSessionOrNull()?.user
            if (user != null) {
                _userEmail.value = user.email ?: email
                _profile.value = _profile.value.copy(userId = user.id)
                SignUpOutcome.Authenticated
            } else {
                SignUpOutcome.VerificationRequired(email)
            }
        }
    }

    override suspend fun signOut() {
        supabase?.let { runCatching { it.auth.signOut() } }
        _userEmail.value = null
        _profile.value = _profile.value.copy(userId = LOCAL_USER_ID)
    }

    override suspend fun saveProfile(
        paydayDay: Int,
        monthlyIncome: Long,
        estimatedDailySpend: Long,
        targetEndBalance: Long
    ) {
        val clampedPayday = paydayDay.coerceIn(1, 28)
        val safeIncome = monthlyIncome.coerceAtLeast(0L)
        val safeDaily = estimatedDailySpend.coerceAtLeast(0L)
        val safeTarget = targetEndBalance.coerceAtLeast(0L)

        localPrefs.paydayDay = clampedPayday
        localPrefs.monthlyIncome = safeIncome
        localPrefs.estimatedDailySpend = safeDaily
        localPrefs.targetEndBalance = safeTarget
        localPrefs.onboardingComplete = true

        val updated = _profile.value.copy(
            paydayDay = clampedPayday,
            monthlyIncome = safeIncome,
            estimatedDailySpend = safeDaily,
            targetEndBalance = safeTarget
        )
        _profile.value = updated
        _isOnboardingComplete.value = true

        val client = supabase ?: return
        if (updated.userId == LOCAL_USER_ID) return
        runCatching {
            client.postgrest["profiles"].upsert(
                ProfileDto(
                    userId = updated.userId,
                    paydayDay = updated.paydayDay,
                    monthlyIncome = updated.monthlyIncome,
                    estimatedDailySpend = updated.estimatedDailySpend,
                    targetEndBalance = updated.targetEndBalance
                )
            )
        }
    }

    override suspend fun updateTargetEndBalance(targetEndBalance: Long) {
        val current = _profile.value
        saveProfile(
            paydayDay = current.paydayDay,
            monthlyIncome = current.monthlyIncome,
            estimatedDailySpend = current.estimatedDailySpend,
            targetEndBalance = targetEndBalance
        )
    }

    override fun reopenOnboarding() {
        localPrefs.onboardingComplete = false
        _isOnboardingComplete.value = false
    }

    override fun currentPayCycle(today: LocalDate): PayCycle {
        val p = _profile.value
        val day = p.paydayDay.coerceIn(1, 28)
        val thisMonthPayday = today.withDayOfMonth(day)
        val (start, end) = if (!today.isBefore(thisMonthPayday)) {
            thisMonthPayday to thisMonthPayday.plusMonths(1)
        } else {
            thisMonthPayday.minusMonths(1) to thisMonthPayday
        }
        return PayCycle(
            startDate = start,
            paydayDate = end,
            monthlyIncome = p.monthlyIncome,
            estimatedDailySpend = p.estimatedDailySpend
        )
    }

    private suspend fun pullRemoteProfile(client: SupabaseClient, userId: String) {
        val remote = runCatching {
            client.postgrest["profiles"]
                .select { filter { eq("user_id", userId) } }
                .decodeSingleOrNull<ProfileDto>()
        }.getOrNull() ?: return

        localPrefs.paydayDay = remote.paydayDay
        localPrefs.monthlyIncome = remote.monthlyIncome
        localPrefs.estimatedDailySpend = remote.estimatedDailySpend
        localPrefs.targetEndBalance = remote.targetEndBalance
        localPrefs.onboardingComplete = true
        _profile.value = UserProfile(
            userId = userId,
            paydayDay = remote.paydayDay,
            monthlyIncome = remote.monthlyIncome,
            estimatedDailySpend = remote.estimatedDailySpend,
            targetEndBalance = remote.targetEndBalance
        )
        _isOnboardingComplete.value = true
    }

    companion object {
        const val LOCAL_USER_ID = "local-user"
    }
}
