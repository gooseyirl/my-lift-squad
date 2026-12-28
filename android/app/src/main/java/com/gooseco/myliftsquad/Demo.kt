package com.gooseco.myliftsquad

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.Intent
import com.gooseco.myliftsquad.data.db.AppDatabase
import com.gooseco.myliftsquad.data.db.Athlete
import com.gooseco.myliftsquad.data.db.Squad
import com.gooseco.myliftsquad.ui.viewmodel.ThemePreference
import kotlinx.coroutines.runBlocking

/**
 * Debug builds only: `am start ... --es demo <scene>` replaces the squads with
 * made-up example lifters and opens on a screen, for the store screenshot
 * workflows (scenes in .github/app.env): squads, squad, settings, dark.
 * Release builds ignore it. The names are invented, not real athletes.
 */
object Demo {
    fun scene(context: Context, intent: Intent?): String? {
        val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return if (debuggable) intent?.getStringExtra("demo") else null
    }

    /** The first screen for a scene, after "squads". */
    fun route(scene: String?): String? = when (scene) {
        "squad" -> "squad/1"
        "settings" -> "settings"
        else -> null
    }

    fun setUp(context: Context, scene: String) {
        ThemePreference.save(context, if (scene == "dark") ThemePreference.DARK else ThemePreference.LIGHT)
        val db = AppDatabase.getInstance(context)
        runBlocking {
            db.competitionEntryDao().deleteAll()
            db.athleteDao().deleteAll()
            for (s in listOf(1, 2, 3)) db.squadDao().getSquadById(s)?.let { db.squadDao().delete(it) }
            db.squadDao().insert(Squad(id = 1, name = "Club Squad"))
            db.squadDao().insert(Squad(id = 2, name = "Nationals 2027"))
            db.squadDao().insert(Squad(id = 3, name = "Training Partners"))
            val lifters = listOf(
                Lifter(1, "Aoife Brennan", "F", "63", 155.0, 92.5, 182.5, 470.0),
                Lifter(1, "Ciarán Doyle", "M", "93", 260.0, 170.0, 300.0, 460.0),
                Lifter(1, "Niamh Kelly", "F", "69", 170.0, 97.5, 200.0, 490.0),
                Lifter(1, "Seán Murphy", "M", "83", 235.0, 160.0, 285.0, 458.0),
                Lifter(1, "Orla Walsh", "F", "57", 140.0, 82.5, 172.5, 455.0),
                Lifter(1, "Darragh Byrne", "M", "105", 280.0, 185.0, 310.0, 465.0),
                Lifter(2, "Róisín Quinn", "F", "76", 182.5, 105.0, 215.0, 505.0),
                Lifter(2, "Cian O'Neill", "M", "74", 220.0, 147.5, 262.5, 455.0),
                Lifter(3, "Eimear Ryan", "F", "52", 125.0, 72.5, 160.0, 445.0),
            )
            lifters.forEachIndexed { i, l ->
                val total = l.squat + l.bench + l.deadlift
                db.athleteDao().insert(
                    Athlete(
                        squadId = l.squad, name = l.name, slug = "demo${i + 1}",
                        country = "Ireland", federation = "IDFPA",
                        bestSquat = l.squat, bestBench = l.bench, bestDeadlift = l.deadlift, bestTotal = total,
                        bestGlPoints = l.dots / 5, bestDots = l.dots,
                        weightClass = l.weightClass, equipment = "Raw", lastCompDate = "2026-11-${10 + i}",
                        gender = l.gender, isFavourite = i == 1 || i == 2, dataSource = "opl",
                    )
                )
            }
        }
    }

    private data class Lifter(
        val squad: Int, val name: String, val gender: String, val weightClass: String,
        val squat: Double, val bench: Double, val deadlift: Double, val dots: Double,
    )
}
