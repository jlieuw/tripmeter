package io.github.jlieuw.tripmeter.engine

import kotlinx.serialization.Serializable

/**
 * A saved construction as stored on disk (the map image is stored next to it). [createdAtMs] is the
 * moment it was first saved and orders the overview; [updatedAtMs] the last automatic save.
 */
@Serializable
data class SavedConstruction(
    val name: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val paths: List<MeasurePath> = emptyList(),
    val scales: List<ScaleCalibration> = emptyList(),
    val activeScaleId: Long? = null,
) {
    /** The shortest measurable path and its length label, for the overview; null if none. */
    fun shortest(): Pair<String, String>? {
        val ranking = Construction.ranking(paths, scales)
        val p = paths.firstOrNull { ranking[it.id]?.rank == 1 } ?: return null
        return p.name to Construction.lengthLabel(p, scales)
    }

    /** True when the drawn work differs from [state] (tool, selection and undo do not count). */
    fun differsFrom(state: ConstructionState): Boolean =
        paths != state.paths || scales != state.scales || activeScaleId != state.activeScaleId

    /** This construction with the drawn work of [state], saved at [nowMs]. */
    fun withWork(state: ConstructionState, nowMs: Long): SavedConstruction =
        copy(paths = state.paths, scales = state.scales, activeScaleId = state.activeScaleId, updatedAtMs = nowMs)
}
