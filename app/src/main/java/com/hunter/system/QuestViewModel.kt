package com.hunter.system

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hunter.system.data.BREAK_MS
import com.hunter.system.data.Block
import com.hunter.system.data.Engine
import com.hunter.system.data.FOCUS_MS
import com.hunter.system.data.GameState
import com.hunter.system.data.Phase
import com.hunter.system.data.PomodoroState
import com.hunter.system.data.QuestStatus
import com.hunter.system.data.Store
import com.hunter.system.data.status
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

class QuestViewModel(app: Application) : AndroidViewModel(app) {

    private val store = Store(app)

    init {
        com.hunter.system.data.PlanHost.ensure(app)
    }

    private val _now = MutableStateFlow(LocalDateTime.now())
    val now: StateFlow<LocalDateTime> = _now

    private val _state = MutableStateFlow(store.load(System.currentTimeMillis(), LocalDate.now()))
    val state: StateFlow<GameState> = _state

    private val _pomo = MutableStateFlow<PomodoroState?>(store.loadPomo())
    val pomo: StateFlow<PomodoroState?> = _pomo

    init {
        // Steps and workouts from Health Connect, once a minute while the app is open.
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.hunter.system.health.Body.ensure(getApplication())
            while (true) {
                com.hunter.system.health.Body.refresh(getApplication())
                delay(60_000)
            }
        }
    }

    init {
        update { Engine.settle(it, _now.value) }
        tickPomodoro(System.currentTimeMillis())
        viewModelScope.launch {
            var n = 0
            while (true) {
                delay(1000)
                n++
                val t = LocalDateTime.now()
                _now.value = t
                tickPomodoro(System.currentTimeMillis())
                if (n % 15 == 0) update { Engine.settle(it, t) }
            }
        }
    }

    private fun update(f: (GameState) -> GameState) {
        val old = _state.value
        val new = f(old)
        if (new != old) {
            _state.value = new
            store.save(new)
        }
    }

    private fun setPomo(p: PomodoroState?) {
        _pomo.value = p
        store.savePomo(p)
    }

    private fun tickPomodoro(nowMs: Long) {
        val p = _pomo.value ?: return
        if (nowMs < p.endsAtMs) return
        if (p.phase == Phase.FOCUS) {
            update { Engine.addPomodoro(it, p.key) }
            val breakEnd = p.endsAtMs + BREAK_MS
            setPomo(if (nowMs < breakEnd) p.copy(phase = Phase.BREAK, endsAtMs = breakEnd) else null)
        } else {
            setPomo(null)
        }
    }

    fun key(blockId: String, at: LocalDateTime = _now.value) = Engine.keyOf(at.toLocalDate(), blockId)

    fun completeQuest(block: Block) {
        val at = LocalDateTime.now()
        update { Engine.completeQuest(it, block, at) }
    }

    fun startQuest(block: Block) {
        val at = LocalDateTime.now()
        update { Engine.startQuest(it, block, at) }
    }

    fun startFocus(block: Block) {
        if (_pomo.value != null) return
        val at = LocalDateTime.now()
        val nowMin = at.hour * 60 + at.minute
        val key = key(block.id, at)
        val s = _state.value
        if (block.status(nowMin, key in s.done) != QuestStatus.ACTIVE) return
        if ((s.pomodoros[key] ?: 0) >= block.pomodoros) return
        // The first focus session also starts the quest clock.
        update { Engine.startQuest(it, block, at) }
        setPomo(PomodoroState(block.id, key, Phase.FOCUS, System.currentTimeMillis() + FOCUS_MS))
    }

    fun abandonFocus() {
        val p = _pomo.value ?: return
        if (p.phase == Phase.FOCUS) update { Engine.abandonFocus(it) }
        setPomo(null)
    }

    fun clearPenalty(id: String) = update { Engine.clearPenalty(it, id) }

    fun buy(itemId: String) = update { Engine.buy(it, itemId) }

    fun use(itemId: String) = update { Engine.use(it, itemId, LocalDate.now()) }
}
