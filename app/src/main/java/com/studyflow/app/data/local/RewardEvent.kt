package com.studyflow.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reward_events")
data class RewardEvent(@PrimaryKey val eventKey: String, val awardedAt: Long)
