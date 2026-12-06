package com.gooseco.myliftsquad.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gooseco.myliftsquad.MyLiftSquadApp
import com.gooseco.myliftsquad.data.db.Athlete
import com.gooseco.myliftsquad.data.db.Squad
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class BackupSquad(val id: Int, val name: String, val athletes: List<Athlete>)
data class BackupData(
    val version: Int = 1,
    val squads: List<BackupSquad>,
    // Nullable: Gson skips Kotlin defaults, so backups made before this field
    // existed come back with null here.
    val orphanedFavourites: List<Athlete>? = emptyList()
)

enum class BackupStatus { Idle, Success, Error }

object ThemePreference {
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"
    private const val KEY = "theme_preference"
    private const val PREFS = "myliftsquad_prefs"

    private val _flow = MutableStateFlow(SYSTEM)
    val flow: StateFlow<String> = _flow

    fun load(context: Context) {
        _flow.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, SYSTEM) ?: SYSTEM
    }

    fun save(context: Context, value: String) {
        _flow.value = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, value).apply()
    }
}

object OplSourcePreference {
    const val OPL = "opl"
    const val IPF = "ipf"
    private const val KEY = "opl_source"
    private const val PREFS = "myliftsquad_prefs"

    private val _flow = MutableStateFlow(OPL)
    val flow: StateFlow<String> = _flow

    fun load(context: Context) {
        _flow.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, OPL) ?: OPL
    }

    fun save(context: Context, value: String) {
        _flow.value = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, value).apply()
    }
}

object MetricPreference {
    const val TOTAL = "total"
    const val GL = "gl"
    private const val KEY = "metric_preference"
    private const val PREFS = "myliftsquad_prefs"

    private val _flow = MutableStateFlow(TOTAL)
    val flow: StateFlow<String> = _flow

    fun load(context: Context) {
        _flow.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, TOTAL) ?: TOTAL
    }

    fun save(context: Context, value: String) {
        _flow.value = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, value).apply()
    }
}

object SecondaryMetricPreference {
    const val OFF = "off"
    const val GL = "gl"
    const val DOTS = "dots"
    private const val KEY = "secondary_metric"
    private const val PREFS = "myliftsquad_prefs"

    private val _flow = MutableStateFlow(OFF)
    val flow: StateFlow<String> = _flow

    fun load(context: Context) {
        _flow.value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, OFF) ?: OFF
    }

    fun save(context: Context, value: String) {
        _flow.value = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, value).apply()
    }
}

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    val theme: StateFlow<String> = ThemePreference.flow
    val oplSource: StateFlow<String> = OplSourcePreference.flow
    val metric: StateFlow<String> = MetricPreference.flow
    val secondaryMetric: StateFlow<String> = SecondaryMetricPreference.flow

    fun setTheme(value: String) = ThemePreference.save(getApplication(), value)
    fun setOplSource(value: String) = OplSourcePreference.save(getApplication(), value)
    fun setMetric(value: String) = MetricPreference.save(getApplication(), value)
    fun setSecondaryMetric(value: String) = SecondaryMetricPreference.save(getApplication(), value)

    private val db = (application as MyLiftSquadApp).database
    private val gson = Gson()

    private val _exportStatus = MutableStateFlow(BackupStatus.Idle)
    val exportStatus: StateFlow<BackupStatus> = _exportStatus

    private val _restoreStatus = MutableStateFlow(BackupStatus.Idle)
    val restoreStatus: StateFlow<BackupStatus> = _restoreStatus

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val squads: List<Squad> = db.squadDao().getAllSquadsList()
                val athletes: List<Athlete> = db.athleteDao().getAllAthletes()
                val backupSquads: List<BackupSquad> = squads.map { squad ->
                    BackupSquad(
                        id = squad.id,
                        name = squad.name,
                        athletes = athletes.filter { it.squadId == squad.id }
                    )
                }
                val systemSquad = db.squadDao().getSystemSquad()
                val orphanedFavourites: List<Athlete> = if (systemSquad != null) {
                    athletes.filter { it.squadId == systemSquad.id }
                } else {
                    emptyList()
                }
                val json = gson.toJson(BackupData(squads = backupSquads, orphanedFavourites = orphanedFavourites))
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(json.toByteArray())
                }
                _exportStatus.value = BackupStatus.Success
            } catch (e: Exception) {
                _exportStatus.value = BackupStatus.Error
            }
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader().readText()
                } ?: throw Exception("Could not read file")

                val backup = gson.fromJson(json, BackupData::class.java)

                // Wipe existing data (competition entries first due to no FK constraint, but clean anyway)
                db.competitionEntryDao().deleteAll()
                db.athleteDao().deleteAll()
                db.squadDao().deleteAll()

                // Restore
                val squads = backup.squads.map { Squad(id = it.id, name = it.name) }
                db.squadDao().insertAll(squads)
                val athletes = backup.squads.flatMap { it.athletes }
                db.athleteDao().insertAll(athletes)

                // Restore orphaned favourites into the system squad
                val orphanedFavourites = backup.orphanedFavourites.orEmpty()
                if (orphanedFavourites.isNotEmpty()) {
                    val systemSquad = db.squadDao().getSystemSquad()
                        ?: run {
                            val newId = db.squadDao().insert(Squad(name = "__system_favourites__", isSystem = true))
                            db.squadDao().getSystemSquad()!!
                        }
                    val orphans = orphanedFavourites.map { it.copy(squadId = systemSquad.id) }
                    db.athleteDao().insertAll(orphans)
                }

                _restoreStatus.value = BackupStatus.Success
            } catch (e: Exception) {
                _restoreStatus.value = BackupStatus.Error
            }
        }
    }

    fun clearExportStatus() { _exportStatus.value = BackupStatus.Idle }
    fun clearRestoreStatus() { _restoreStatus.value = BackupStatus.Idle }
}
