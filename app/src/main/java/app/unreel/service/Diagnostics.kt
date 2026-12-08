package app.unreel.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Snapshot(
    val pkg: String,
    val time: Long,
    val detected: String?,
    val lines: List<String>,
)

/** In-memory screen snapshots per app, captured only while diagnostics are on. */
object Diagnostics {
    private val _snapshots = MutableStateFlow<Map<String, Snapshot>>(emptyMap())
    val snapshots: StateFlow<Map<String, Snapshot>> = _snapshots.asStateFlow()

    /** Last few detection events, newest first. */
    private val _log = MutableStateFlow<List<String>>(emptyList())
    val log: StateFlow<List<String>> = _log.asStateFlow()

    fun put(s: Snapshot) {
        _snapshots.value = _snapshots.value + (s.pkg to s)
    }

    fun log(line: String) {
        _log.value = (listOf(line) + _log.value).take(50)
    }

    fun clear() {
        _snapshots.value = emptyMap()
        _log.value = emptyList()
    }
}
