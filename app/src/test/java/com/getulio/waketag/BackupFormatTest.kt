package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class BackupFormatTest {
    private val sample = BackupData(
        qrText = "WEIKI-1a2b3c4d",
        rampSeconds = 45,
        lastArmedAt = 1_766_360_000_000L,
        alarms = listOf(
            AlarmSpec(2, 7, 30, AlarmSpec.WEEKDAYS, true),
            AlarmSpec(1, 23, 15, 0, false),
        ),
        tones = mapOf(1 to "builtin:kalimba", 2 to "uri:content://media/internal/audio/media/12"),
        sleep = listOf(SleepEntry(0L, 1_766_300_000_000L), SleepEntry(1_766_330_000_000L, 1_766_356_000_000L, 120_000L)),
        dozes = listOf(Doze(1_766_340_000_000L, 15, "en clase, con \"comillas\" y ñ")),
        exportedAt = 1_766_400_000_000L,
        maxMutes = 5,
        muteSeconds = 120,
        vibrate = false,
        lockEnabled = true,
        lockFrom = 20 * 60,
        lockTo = 1 * 60,
    )

    private fun invalid(text: String): BackupFormat.Problem? {
        try {
            BackupFormat.decode(text)
        } catch (e: BackupFormat.Invalid) {
            return e.problem
        }
        fail("se esperaba una copia inválida")
        return null
    }

    @Test
    fun roundTripKeepsEverything() {
        val back = BackupFormat.decode(BackupFormat.encode(sample))
        assertEquals(sample.copy(alarms = sample.alarms.sortedBy { it.id }), back)
    }

    @Test
    fun missingToneFallsBackToDefault() {
        val text = BackupFormat.encode(sample.copy(tones = emptyMap()))
        val back = BackupFormat.decode(text)
        assertEquals(Tones.DEFAULT, back.tones[1])
        assertEquals(Tones.DEFAULT, back.tones[2])
    }

    @Test
    fun emptyAppExportsAndImports() {
        val empty = BackupData("", 30, 0L, emptyList(), emptyMap(), emptyList(), emptyList())
        assertEquals(empty, BackupFormat.decode(BackupFormat.encode(empty)))
    }

    @Test
    fun rejectsOtherFiles() {
        assertEquals(BackupFormat.Problem.NOT_BACKUP, invalid("hola"))
        assertEquals(BackupFormat.Problem.NOT_BACKUP, invalid("{\"app\":\"otra\",\"format\":1}"))
        assertEquals(BackupFormat.Problem.NOT_BACKUP, invalid("[]"))
    }

    @Test
    fun rejectsNewerFormat() {
        val text = BackupFormat.encode(sample).replace("\"format\": 1", "\"format\": 2")
        assertEquals(BackupFormat.Problem.NEWER, invalid(text))
    }

    @Test
    fun rejectsDamagedData() {
        val base = BackupFormat.encode(sample)
        assertEquals(BackupFormat.Problem.IMPOSSIBLE, invalid(base.replace("\"hour\": 7", "\"hour\": 25")))
        assertEquals(BackupFormat.Problem.IMPOSSIBLE, invalid(base.replace("\"id\": 2", "\"id\": 1")))
        assertEquals(BackupFormat.Problem.INCOMPLETE, invalid(base.replace("\"alarms\"", "\"alarmas\"")))
        assertEquals(BackupFormat.Problem.IMPOSSIBLE, invalid(base.replace("\"minutes\": 15", "\"minutes\": 0")))
    }

    @Test
    fun fileNameHasDate() {
        assertEquals("weiki-weiki-2026-12-22.json", BackupFormat.fileName(java.time.LocalDate.of(2026, 12, 22)))
    }

    @Test
    fun copiaAntiguaSinAjustesDeSonarUsaLosDeSerie() {
        val root = org.json.JSONObject(BackupFormat.encode(sample))
        listOf("maxMutes", "muteSeconds", "vibrate", "lock").forEach { root.remove(it) }
        val back = BackupFormat.decode(root.toString())
        assertEquals(RingConfig.DEFAULT_MUTES, back.maxMutes)
        assertEquals(RingConfig.DEFAULT_MUTE_SECONDS, back.muteSeconds)
        assertEquals(true, back.vibrate)
        assertEquals(false, back.lockEnabled)
    }

    @Test
    fun rechazaUnHorarioDeProteccionImposible() {
        val root = org.json.JSONObject(BackupFormat.encode(sample))
        root.getJSONObject("lock").put("toMin", 20 * 60 + 30)
        assertEquals(BackupFormat.Problem.IMPOSSIBLE, invalid(root.toString()))
    }
}
