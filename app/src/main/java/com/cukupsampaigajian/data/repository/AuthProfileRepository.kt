package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.dto.ProfileDto
import com.cukupsampaigajian.data.local.LocalPreferences
import com.cukupsampaigajian.ui.model.PayCycle
import com.cukupsampaigajian.ui.model.UserProfile
import com.cukupsampaigajian.utils.DateUtils
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface AuthProfileRepository {
    val profile: StateFlow<UserProfile>
    val userEmail: StateFlow<String?>
    val isOnboardingComplete: StateFlow<Boolean>
    suspend fun signInWithEmail(email: String, password: String): Result<Unit>
    suspend fun signUpWithEmail(email: String, password: String): Result<Boolean>
    suspend fun signOut()
    fun openAuthFlow()
    suspend fun saveProfile(
        paydayDay: Int,
        monthlyIncome: Long,
        estimatedDailySpend: Long,
        targetEndBalance: Long = 0L
    )
    suspend fun updateTargetEndBalance(targetEndBalance: Long)
    fun currentPayCycle(): PayCycle
}

class DefaultAuthProfileRepository(
    private val prefs: LocalPreferences,
    private val supabase: SupabaseClient?
) : AuthProfileRepository {

    private val _profile = MutableStateFlow(
        UserProfile(
            userId = supabase?.auth?.currentUserOrNull()?.id ?: "local-user",
            paydayDay = prefs.paydayDay,
            monthlyIncome = prefs.monthlyIncome,
            estimatedDailySpend = prefs.estimatedDailySpend,
            targetEndBalance = prefs.targetEndBalance
        )
    )
    override val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    private val _userEmail = MutableStateFlow(supabase?.auth?.currentUserOrNull()?.email)
    override val userEmail: StateFlow<String?> = _userEmail.asStateFlow()

    private val _isOnboardingComplete = MutableStateFlow(prefs.onboardingComplete)
    override val isOnboardingComplete: StateFlow<Boolean> = _isOnboardingComplete.asStateFlow()

    override suspend fun signInWithEmail(email: String, password: String): Result<Unit> {
        val client = supabase ?: return Result.success(Unit)
        return runCatching {
            client.auth.signInWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            val userId = client.auth.currentUserOrNull()?.id ?: "local-user"
            _profile.value = _profile.value.copy(userId = userId)
            _userEmail.value = client.auth.currentUserOrNull()?.email ?: email.trim()
        }
    }

    override suspend fun signUpWithEmail(email: String, password: String): Result<Boolean> {
        val client = supabase ?: return Result.success(true)
        return runCatching {
            client.auth.signUpWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            val currentUser = client.auth.currentUserOrNull()
            if (currentUser != null) {
                _profile.value = _profile.value.copy(userId = currentUser.id)
                _userEmail.value = currentUser.email ?: email.trim()
                true
            } else {
                false
            }
        }
    }

    override suspend fun signOut() {
        runCatching { supabase?.auth?.signOut() }
        prefs.onboardingComplete = false
        _profile.value = _profile.value.copy(userId = "local-user")
        _userEmail.value = null
        _isOnboardingComplete.value = false
    }

    override fun openAuthFlow() {
        _isOnboardingComplete.value = false
    }

    override suspend fun saveProfile(
        paydayDay: Int,
        monthlyIncome: Long,
        estimatedDailySpend: Long,
        targetEndBalance: Long
    ) {
        prefs.paydayDay = paydayDay
        prefs.monthlyIncome = monthlyIncome
        prefs.estimatedDailySpend = estimatedDailySpend
        prefs.targetEndBalance = targetEndBalance
        prefs.onboardingComplete = true
        val userId = supabase?.auth?.currentUserOrNull()?.id ?: _profile.value.userId
        _profile.value = UserProfile(
            userId = userId,
            paydayDay = paydayDay.coerceIn(1, 28),
            monthlyIncome = monthlyIncome.coerceAtLeast(0L),
            estimatedDailySpend = estimatedDailySpend.coerceAtLeast(0L),
            targetEndBalance = targetEndBalance.coerceAtLeast(0L)
        )
        _isOnboardingComplete.value = true
        upsertRemoteProfile(_profile.value)
    }

    override suspend fun updateTargetEndBalance(targetEndBalance: Long) {
        val clamped = targetEndBalance.coerceAtLeast(0L)
        prefs.targetEndBalance = clamped
        val updated = _profile.value.copy(targetEndBalance = clamped)
        _profile.value = updated
        upsertRemoteProfile(updated)
    }

    private suspend fun upsertRemoteProfile(profile: UserProfile) {
        val client = supabase ?: return
        val remoteUserId = client.auth.currentUserOrNull()?.id ?: return
        runCatching {
            client.from("profiles").upsert(
                ProfileDto(
                    userId = remoteUserId,
                    paydayDay = profile.paydayDay,
                    monthlyIncome = profile.monthlyIncome,
                    estimatedDailySpend = profile.estimatedDailySpend,
                    targetEndBalance = profile.targetEndBalance
                )
            )
        }
    }

    override fun currentPayCycle(): PayCycle {
        val current = _profile.value
        val (start, payday) = DateUtils.currentCycleRange(current.paydayDay)
        return PayCycle(
            startDate = start,
            paydayDate = payday,
            monthlyIncome = current.monthlyIncome,
            estimatedDailySpend = current.estimatedDailySpend
        )
    }
}
