package com.studyflow.app

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.studyflow.app.data.local.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomUpgradeTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(),
        StudyFlowDatabase::class.java, listOf(), FrameworkSQLiteOpenHelperFactory())

    @Test fun preservesQuestionAndDeduplicatesEvents() {
        val name = "synthetic14"
        helper.createDatabase(name,14).use {
            it.execSQL("INSERT INTO generated_questions (id,type,statement,options,correctAnswer,explanation,difficulty,subject,topic,isAnswered,wasCorrect,createdAt) VALUES (1,'MULTIPLE_CHOICE','Q','[]','A','why','easy','science','topic',0,0,1)")
        }
        helper.runMigrationsAndValidate(name,15,true,MIGRATION_14_15).use { db ->
            db.query("SELECT statement, selectedAnswer FROM generated_questions WHERE id=1").use {
                assertTrue(it.moveToFirst())
                assertEquals("Q",it.getString(0))
                assertTrue(it.isNull(1))
            }
            repeat(2) { db.execSQL("INSERT OR IGNORE INTO reward_events VALUES ('task:1',1)") }
            db.query("SELECT COUNT(*) FROM reward_events").use {
                assertTrue(it.moveToFirst())
                assertEquals(1,it.getInt(0))
            }
            db.query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok",it.getString(0)) }
        }
    }
    @Test fun upgrades12And13() {
        for (version in listOf(12,13)) {
            val name = "synthetic$version"
            helper.createDatabase(name,version).close()
            helper.runMigrationsAndValidate(name,15,true,*ALL_MIGRATIONS).close()
        }
    }
}
