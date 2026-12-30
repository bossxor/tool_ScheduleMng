package com.bossxor.harugyeol

import com.bossxor.harugyeol.backup.Backup
import com.bossxor.harugyeol.backup.BackupException
import com.bossxor.harugyeol.habit.GoalMode
import com.bossxor.harugyeol.habit.MeasureType
import com.bossxor.harugyeol.habit.addHabit
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class BackupEdgeTest {
    private val today = LocalDate.of(2026, 12, 30)

    private inline fun rejects(block: () -> Unit) {
        try {
            block()
            fail("거부되어야 한다")
        } catch (_: BackupException) {
        }
    }

    @Test fun `빈·깨진 JSON과 미래 schema는 거부한다`() {
        rejects { Backup.decode("") }
        rejects { Backup.decode("   ") }
        rejects { Backup.decode("{") }
        rejects { Backup.decode("[]") }
        rejects { Backup.decode("""{"schemaVersion":999,"habits":[],"tasks":[]}""") }
        rejects { Backup.decode("""{"schemaVersion":0,"habits":[],"tasks":[]}""") }
    }

    @Test fun `잘못된 요약 시각과 테마는 거부한다`() {
        val base = AppData().addHabit("물", 0, MeasureType.CHECK, null, GoalMode.DAILY, null, null, 1, today, today, 0)
        val badTime = base.copy(settings = base.settings.copy(dailySummary = base.settings.dailySummary.copy(time = "9:00")))
        rejects { Backup.validate(badTime) }
        val badTheme = base.copy(settings = base.settings.copy(theme = "PINK"))
        rejects { Backup.validate(badTheme) }
    }

    @Test fun `정상 데이터는 왕복해도 같다`() {
        val data = AppData().addHabit("물", 0, MeasureType.CHECK, null, GoalMode.DAILY, null, null, 1, today, today, 0)
        assertEquals(data.copy(schemaVersion = SCHEMA_VERSION), Backup.decode(Backup.encode(data)))
    }
}
