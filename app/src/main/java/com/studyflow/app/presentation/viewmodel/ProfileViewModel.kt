package com.studyflow.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyflow.app.data.local.Achievement
import com.studyflow.app.data.local.Challenge
import com.studyflow.app.data.local.UserProfile
import com.studyflow.app.domain.manager.GamificationManager
import com.studyflow.app.domain.repository.StudyFlowRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileState(
    val userProfile: UserProfile? = null,
    val achievements: List<Achievement> = emptyList(),
    val challenges: List<Challenge> = emptyList(),
    val requiredXpNextLevel: Int = 100,
    val isLoading: Boolean = false
)

class ProfileViewModel(
    private val repository: StudyFlowRepository,
    private val gamificationManager: GamificationManager
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = combine(
        _state,
        repository.getUserProfile(),
        repository.getAllAchievements(),
        repository.getAllChallenges()
    ) { state, profile, achievements, challenges ->
        state.copy(
            userProfile = profile,
            achievements = achievements,
            challenges = challenges,
            requiredXpNextLevel = profile?.let { gamificationManager.getRequiredXpForLevel(it.level + 1) } ?: 100
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileState())

    fun updateProfileInfo(name: String, mainGoal: String, avatarIcon: String) {
        viewModelScope.launch {
            val profile = state.value.userProfile ?: return@launch
            repository.updateUserProfile(profile.copy(
                name = name,
                mainGoal = mainGoal,
                avatarIcon = avatarIcon
            ))
        }
    }

    fun updateSettings(gamification: Boolean, sounds: Boolean, notifications: Boolean) {
        viewModelScope.launch {
            val profile = state.value.userProfile ?: return@launch
            repository.updateUserProfile(profile.copy(
                gamificationEnabled = gamification,
                soundsEnabled = sounds,
                notificationsEnabled = notifications
            ))
        }
    }
}
