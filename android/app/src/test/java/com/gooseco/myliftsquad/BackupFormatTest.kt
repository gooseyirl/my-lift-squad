package com.gooseco.myliftsquad

import com.gooseco.myliftsquad.data.db.Athlete
import com.gooseco.myliftsquad.ui.viewmodel.BackupData
import com.gooseco.myliftsquad.ui.viewmodel.BackupSquad
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Backups are read and written by Gson through reflection. These tests pin the
 * JSON format so a rename (or an R8 rule change) can't break restoring a backup
 * made by an earlier version of the app.
 */
class BackupFormatTest {

    private val gson = Gson()

    private val athlete = Athlete(
        id = 7, squadId = 1, name = "Jane Lifter", slug = "janelifter",
        country = "Ireland", federation = "IPF", bestSquat = 180.0, bestBench = 110.0,
        bestDeadlift = 220.5, bestTotal = 510.5, bestGlPoints = 98.1, bestDots = 520.3,
        weightClass = "76", equipment = "Raw", lastCompDate = "2026-11-01",
        gender = "F", isFavourite = true, dataSource = "ipf"
    )

    @Test
    fun backup_roundTripsThroughGson() {
        val backup = BackupData(
            squads = listOf(BackupSquad(id = 1, name = "Club", athletes = listOf(athlete))),
            orphanedFavourites = listOf(athlete.copy(id = 8, squadId = 2))
        )

        assertEquals(backup, gson.fromJson(gson.toJson(backup), BackupData::class.java))
    }

    @Test
    fun backup_usesTheDocumentedFieldNames() {
        val json = gson.toJson(BackupData(squads = listOf(BackupSquad(1, "Club", listOf(athlete)))))

        for (field in listOf("\"version\"", "\"squads\"", "\"athletes\"", "\"orphanedFavourites\"",
            "\"squadId\"", "\"slug\"", "\"bestTotal\"", "\"isFavourite\"", "\"dataSource\"")) {
            assertTrue("Backup JSON is missing $field", json.contains(field))
        }
    }

    @Test
    fun oldBackup_withoutOrphanedFavourites_stillRestores() {
        // Written before orphanedFavourites existed.
        val json = """
            {"version":1,"squads":[{"id":1,"name":"Club","athletes":[
              {"id":7,"squadId":1,"name":"Jane Lifter","slug":"janelifter","country":null,
               "federation":null,"bestSquat":null,"bestBench":null,"bestDeadlift":null,
               "bestTotal":null,"bestGlPoints":null,"bestDots":null,"weightClass":null,
               "equipment":null,"lastCompDate":null,"gender":null}]}]}
        """.trimIndent()

        val backup = gson.fromJson(json, BackupData::class.java)

        assertEquals("Club", backup.squads.single().name)
        assertEquals("janelifter", backup.squads.single().athletes.single().slug)
        assertTrue(backup.orphanedFavourites.orEmpty().isEmpty())
    }
}
