package dev.jarvis.screencast

import android.content.Context
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

object JarvisMissionManager {
    enum class State {
        IDLE,
        PLANNING,
        EXECUTING,
        VERIFYING,
        COMPLETED,
        FAILED,
        INTERRUPTED,
        UNCERTAIN
    }

    data class Snapshot(
        val taskId: String,
        val state: State,
        val detail: String,
        val updatedAt: Long
    )

    private const val PREFS = "friday_task_session"
    private const val KEY_ID = "task_id"
    private const val KEY_STATE = "state"
    private const val KEY_DETAIL = "detail"
    private const val KEY_UPDATED = "updated_at"

    private val cancelled = AtomicBoolean(false)
    private val lock = Any()

    @Volatile
    private var currentTaskId: String = ""

    fun start(context: Context, detail: String = "Task started"): Snapshot =
        synchronized(lock) {
            cancelled.set(false)
            currentTaskId = UUID.randomUUID().toString()
            update(context, State.PLANNING, detail)
        }

    fun update(
        context: Context,
        state: State,
        detail: String
    ): Snapshot = synchronized(lock) {
        val snapshot = Snapshot(
            taskId = currentTaskId,
            state = state,
            detail = detail.take(500),
            updatedAt = System.currentTimeMillis()
        )

        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ID, snapshot.taskId)
            .putString(KEY_STATE, snapshot.state.name)
            .putString(KEY_DETAIL, snapshot.detail)
            .putLong(KEY_UPDATED, snapshot.updatedAt)
            .apply()

        snapshot
    }

    fun cancel(context: Context): Snapshot = synchronized(lock) {
        cancelled.set(true)
        update(context, State.INTERRUPTED, "Task interrupted by user")
    }

    fun isCancelled(): Boolean = cancelled.get()

    fun snapshot(context: Context): Snapshot {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        val state = runCatching {
            State.valueOf(prefs.getString(KEY_STATE, State.IDLE.name) ?: State.IDLE.name)
        }.getOrDefault(State.IDLE)

        return Snapshot(
            taskId = prefs.getString(KEY_ID, "") ?: "",
            state = state,
            detail = prefs.getString(KEY_DETAIL, "No active task") ?: "No active task",
            updatedAt = prefs.getLong(KEY_UPDATED, 0L)
        )
    }
}
