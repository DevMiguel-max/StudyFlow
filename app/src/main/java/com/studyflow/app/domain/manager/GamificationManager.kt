package com.studyflow.app.domain.manager

import com.studyflow.app.data.local.Achievement
import com.studyflow.app.data.local.Challenge
import com.studyflow.app.data.local.UserProfile
import com.studyflow.app.domain.repository.StudyFlowRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import java.util.Calendar

class GamificationManager(private val repository: StudyFlowRepository) {

    suspend fun seed(now: Long) = repository.transaction {
        if (repository.getUserProfile().first() == null) repository.insertUserProfile(UserProfile(updatedAt = 0))
        val existing = repository.getAllAchievements().first().associateBy { it.id }
        val initialAchievements = listOf(
                    Achievement("first_pomodoro", "Foco Inicial", "Complete o primeiro Pomodoro.", "🍅", "Bronze", "Pomodoro", 0, 1),
                    Achievement("streak_3", "Iniciante Focado", "Complete 3 sessões consecutivas.", "🥉", "Bronze", "Geral", 0, 3),
                    Achievement("streak_7", "Chama Acesa", "Complete 7 sessões consecutivas.", "🔥", "Prata", "Geral", 0, 7),
                    Achievement("streak_30", "Mestre do Hábito", "Complete 30 sessões consecutivas.", "🏆", "Ouro", "Geral", 0, 30),
                    Achievement("first_essay", "Escritor Iniciante", "Escreva a primeira redação.", "✍️", "Bronze", "Redação", 0, 1),
                    Achievement("first_sim", "Preparado", "Faça o primeiro simulado.", "📝", "Prata", "Simulado", 0, 1),
                    Achievement("tasks_100", "Produtivo", "Conclua 100 tarefas.", "✅", "Ouro", "Tarefas", 0, 100),
                    Achievement("hours_100", "Veterano", "Complete 100 horas de estudo.", "⏱️", "Diamante", "Geral", 0, 6000),
                    Achievement("flashcards_100", "Revisor", "Revise 100 flashcards.", "🧠", "Prata", "Revisão", 0, 100)
                )
        val missing = initialAchievements.filter { it.id !in existing }
        if (missing.isNotEmpty()) repository.insertAchievements(missing)
        val current = repository.getAllChallenges().first().associateBy { it.id }
        val expiry = civilDay(now,1)
        val weekday = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.DAY_OF_WEEK)
        val monday = civilDay(now, (Calendar.MONDAY - weekday + 7) % 7).let {
            if (it <= now) civilDay(it,7) else it
        }
        val fresh = listOf(
            Challenge("task_daily","Produtividade","Conclua 3 tarefas.","DAILY",3,0,50,false,expiry),
            Challenge("pomodoro_daily","Foco total","Complete 2 Pomodoros.","DAILY",2,0,60,false,expiry),
            Challenge("revision_daily","Revisão","Faça uma revisão.","DAILY",1,0,40,false,expiry),
            Challenge("task_weekly","Consistência","Conclua 12 tarefas.","WEEKLY",12,0,100,false,monday)
        ).filter { (current[it.id]?.expiresAt ?: 0L) <= now }
        if (fresh.isNotEmpty()) repository.insertChallenges(fresh)
    }

    private val xpToLevelUp = listOf(
        0, 100, 250, 500, 850, 1300, 1850, 2500, 3250, 4100, 5050
    )

    fun getRequiredXpForLevel(level: Int): Int {
        if (level <= 0) return 0
        if (level <= xpToLevelUp.size) {
            return xpToLevelUp[level - 1]
        }
        val last = xpToLevelUp.last()
        val diff = level - xpToLevelUp.size
        return last + (diff * 1500)
    }

    suspend fun addXp(amount: Int) {
        val profile = repository.getUserProfile().firstOrNull() ?: return
        if (!profile.gamificationEnabled) return
        
        var newXp = profile.xp + amount
        var newLevel = profile.level
        
        while (newXp >= getRequiredXpForLevel(newLevel + 1)) {
            newLevel++
        }

        repository.updateUserProfile(profile.copy(xp = newXp, level = newLevel))
    }

    suspend fun updateStreak() {
        val profile = repository.getUserProfile().firstOrNull() ?: return
        if (!profile.gamificationEnabled) return

        val now = Calendar.getInstance()
        val lastDate = Calendar.getInstance().apply { timeInMillis = profile.lastStudyDate }
        
        var streak = profile.streakDays
        var maxStreak = profile.maxStreakDays
        
        if (profile.lastStudyDate == 0L) {
            streak = 1
            maxStreak = 1
        } else {
            val sameDay = now.get(Calendar.YEAR) == lastDate.get(Calendar.YEAR) &&
                          now.get(Calendar.DAY_OF_YEAR) == lastDate.get(Calendar.DAY_OF_YEAR)
            
            if (!sameDay) {
                lastDate.add(Calendar.DAY_OF_YEAR, 1)
                val isConsecutive = now.get(Calendar.YEAR) == lastDate.get(Calendar.YEAR) &&
                                    now.get(Calendar.DAY_OF_YEAR) == lastDate.get(Calendar.DAY_OF_YEAR)
                
                if (isConsecutive) {
                    streak += 1
                    if (streak > maxStreak) maxStreak = streak
                } else {
                    streak = 1 // Reset streak
                }
            }
        }
        
        repository.updateUserProfile(profile.copy(
            streakDays = streak,
            maxStreakDays = maxStreak,
            lastStudyDate = System.currentTimeMillis()
        ))
        
        updateProgress("streak_3", streak, absoluteProgress = true)
        updateProgress("streak_7", streak, absoluteProgress = true)
        updateProgress("streak_30", streak, absoluteProgress = true)
    }

    suspend fun updateProgress(achievementId: String, amount: Int = 1, absoluteProgress: Boolean = false) {
        val profile = repository.getUserProfile().firstOrNull() ?: return
        if (!profile.gamificationEnabled) return

        val achievements = repository.getAllAchievements().firstOrNull() ?: emptyList()
        val achievement = achievements.find { it.id == achievementId } ?: return
        
        if (achievement.isUnlocked) return
        
        val newProgress = if (absoluteProgress) {
            amount
        } else {
            achievement.progress + amount
        }
        
        if (newProgress >= achievement.maxProgress) {
            repository.updateAchievement(achievement.copy(
                progress = achievement.maxProgress,
                isUnlocked = true,
                unlockedAt = System.currentTimeMillis()
            ))
            addXp(50)
        } else {
            repository.updateAchievement(achievement.copy(progress = newProgress))
        }
    }

    suspend fun completeAction(actionType: String) {
        val profile = repository.getUserProfile().firstOrNull() ?: return
        if (!profile.gamificationEnabled) return

        updateStreak()

        when (actionType) {
            "TASK_COMPLETED" -> {
                addXp(10)
                updateProgress("tasks_100", 1)
                updateChallengeProgress("TASK", 1)
            }
            "POMODORO_COMPLETED" -> {
                addXp(20)
                updateProgress("first_pomodoro", 1)
                updateChallengeProgress("POMODORO", 1)
            }
            "SESSION_COMPLETED" -> {
                addXp(15)
            }
            "REVISION_COMPLETED" -> {
                addXp(15)
                updateProgress("flashcards_100", 1)
                updateChallengeProgress("REVISION", 1)
            }
            "SIMULATION_COMPLETED" -> {
                addXp(50)
                updateProgress("first_sim", 1)
            }
            "ESSAY_COMPLETED" -> {
                addXp(30)
                updateProgress("first_essay", 1)
                updateChallengeProgress("ESSAY", 1)
            }
        }
    }

    suspend fun completeRevisionSession(cardsReviewed: Int): Int {
        val profile = repository.getUserProfile().firstOrNull() ?: return 0
        if (!profile.gamificationEnabled) return 0
        if (cardsReviewed <= 0) return 0

        updateStreak()
        val xpProportional = cardsReviewed * 5
        addXp(xpProportional)
        updateProgress("flashcards_100", cardsReviewed)
        updateChallengeProgress("REVISION", 1)
        return xpProportional
    }

    private suspend fun updateChallengeProgress(type: String, amount: Int) {
        val challenges = repository.getAllChallenges().firstOrNull() ?: emptyList()
        val now = System.currentTimeMillis()
        
        challenges.forEach { challenge ->
            if (!challenge.isCompleted && challenge.expiresAt > now) {
                var match = false
                if (type == "TASK" && challenge.id.contains("task")) match = true
                if (type == "POMODORO" && challenge.id.contains("pomodoro")) match = true
                if (type == "REVISION" && challenge.id.contains("revision")) match = true
                if (type == "ESSAY" && challenge.id.contains("essay")) match = true
                if (type == "SESSION" && challenge.id.contains("hours")) match = true

                if (match) {
                    val newProgress = challenge.currentAmount + amount
                    if (newProgress >= challenge.requiredAmount) {
                        repository.updateChallenge(challenge.copy(
                            currentAmount = challenge.requiredAmount,
                            isCompleted = true
                        ))
                        addXp(challenge.xpReward)
                    } else {
                        repository.updateChallenge(challenge.copy(currentAmount = newProgress))
                    }
                }
            }
        }
    }
}
