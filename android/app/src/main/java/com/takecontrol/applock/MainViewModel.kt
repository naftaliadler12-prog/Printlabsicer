package com.takecontrol.applock

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

val DURATION_PRESETS = listOf(5, 15, 30, 60, 120, 240)

data class UiState(
    val apps: List<AppItem> = emptyList(),
    val loadingApps: Boolean = true,
    val selected: Set<String> = emptySet(),
    val search: String = "",
    val durationMin: Int = 30,
    val customDuration: Boolean = false,
    val goal: String? = null,
    val accessibilityOn: Boolean = false,
    val active: Session? = null,
    val remainingMs: Long = 0,
    val history: List<HistoryEntry> = emptyList(),
    val aiText: String = "",
    val aiLoading: Boolean = false,
    val pendingPlan: Plan? = null,
    val planChecked: Set<String> = emptySet(),
    val apiKey: String = "",
    val message: String? = null,
) {
    val totalFocusMs: Long get() = history.sumOf { it.focusedMs }
    val todayFocusMs: Long
        get() {
            val c = Calendar.getInstance()
            c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
            val start = c.timeInMillis
            return history.filter { it.startAt >= start }.sumOf { it.focusedMs }
        }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val repo = LockRepository.get(ctx)

    private val _ui = MutableStateFlow(UiState(apiKey = repo.apiKey.value, accessibilityOn = LockAccessibilityService.isEnabled(ctx)))
    val ui: StateFlow<UiState> = _ui.asStateFlow()
    val themeMode = repo.themeMode

    init {
        Notifier.ensureChannels(ctx)
        viewModelScope.launch {
            repo.active.collect { s ->
                _ui.update { it.copy(active = s, remainingMs = s?.let { x -> repo.remainingMs(x) } ?: 0L) }
            }
        }
        viewModelScope.launch { repo.history.collect { h -> _ui.update { it.copy(history = h) } } }
        viewModelScope.launch { repo.apiKey.collect { k -> _ui.update { it.copy(apiKey = k) } } }
        viewModelScope.launch {
            while (true) { tick(); delay(500) }
        }
        loadApps()
    }

    private fun tick() {
        val s = repo.active.value ?: return
        val r = repo.remainingMs(s)
        if (r <= 0) {
            repo.finalizeIfExpired()?.let { Notifier.completed(ctx, it) }
        } else {
            _ui.update { it.copy(remainingMs = r) }
        }
    }

    fun onResume() {
        _ui.update { it.copy(accessibilityOn = LockAccessibilityService.isEnabled(ctx)) }
        loadApps()
        // If a session is running (e.g. after the app was swiped away), make sure the service is up.
        repo.active.value?.let { if (repo.remainingMs(it) > 0) LockService.start(ctx) }
    }

    private fun loadApps() {
        viewModelScope.launch {
            val apps = AppsRepository.load(ctx)
            val installed = apps.map { it.packageName }.toSet()
            _ui.update { it.copy(apps = apps, loadingApps = false, selected = it.selected.filter { p -> p in installed }.toSet()) }
        }
    }

    fun message(text: String) = _ui.update { it.copy(message = text) }
    fun consumeMessage() = _ui.update { it.copy(message = null) }

    // ---- selection & duration ----
    fun toggle(pkg: String) = _ui.update { it.copy(selected = if (pkg in it.selected) it.selected - pkg else it.selected + pkg) }
    fun setSearch(q: String) = _ui.update { it.copy(search = q) }
    fun clearSelection() = _ui.update { it.copy(selected = emptySet()) }
    fun selectVisible() = _ui.update { st ->
        st.copy(selected = st.selected + st.apps.filter { it.label.contains(st.search, true) }.map { it.packageName })
    }
    fun setPreset(min: Int) = _ui.update { it.copy(durationMin = min, customDuration = false) }
    fun setCustom(min: Int) = _ui.update { it.copy(durationMin = min.coerceIn(1, 1440), customDuration = true) }

    // ---- start / stop ----
    fun startLock(): Boolean {
        val st = _ui.value
        if (repo.active.value != null) return false
        if (!LockAccessibilityService.isEnabled(ctx)) {
            _ui.update { it.copy(accessibilityOn = false) }
            message("Turn on AppLock's accessibility access first. Without it, Android can't lock apps.")
            return false
        }
        val chosen = st.apps.filter { it.packageName in st.selected }
        if (chosen.isEmpty()) { message("Pick at least one app to lock."); return false }
        repo.start(chosen.map { it.packageName }.toSet(), chosen.map { it.label }, st.durationMin * 60_000L, st.goal)
        LockService.start(ctx)
        _ui.update { it.copy(goal = null) }
        return true
    }

    fun stopLock() {
        repo.stopEarly()
        LockService.stop(ctx)
    }

    // ---- AI ----
    fun setAiText(t: String) = _ui.update { it.copy(aiText = t) }

    fun askAi(text: String = _ui.value.aiText) {
        if (text.isBlank() || _ui.value.aiLoading) return
        viewModelScope.launch {
            _ui.update { it.copy(aiLoading = true) }
            val plan = Planner.recommend(text, _ui.value.apps, repo.apiKey.value)
            _ui.update { it.copy(aiLoading = false, pendingPlan = plan, planChecked = plan.packages) }
        }
    }

    fun togglePlanApp(pkg: String) = _ui.update {
        it.copy(planChecked = if (pkg in it.planChecked) it.planChecked - pkg else it.planChecked + pkg)
    }

    fun dismissPlan() = _ui.update { it.copy(pendingPlan = null) }

    /** The user's approval. Applies the (possibly edited) plan, then optionally starts the lock. */
    fun approvePlan(startNow: Boolean): Boolean {
        val plan = _ui.value.pendingPlan ?: return false
        _ui.update {
            it.copy(
                selected = it.planChecked, durationMin = plan.minutes,
                customDuration = plan.minutes !in DURATION_PRESETS, goal = plan.goal, pendingPlan = null,
            )
        }
        return if (startNow) startLock() else false
    }

    // ---- settings ----
    fun setTheme(m: ThemeMode) = repo.setTheme(m)
    fun setApiKey(k: String) = repo.setApiKey(k)
}
