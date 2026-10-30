package com.footballiq.kids.domain.engine

/**
 * P0-6 fix (finding F-3): where a resumed session continues from.
 *
 * The session autosaves every step (results JSON + gameApplied in the
 * sessions row), so an abrupt kill never loses progress. This pure function
 * derives the step the child must land on when the session is reopened:
 * the FIRST step without a saved result. Tapping through again never
 * duplicates anything (each step result is keyed by exercise id).
 *
 * Step order mirrors SessionScreen: warm-up -> exercises -> game -> cool-down
 * -> fatigue check. Starting over from step 0 is a separate, explicit user
 * action (restart), never the automatic behaviour.
 */
object SessionResume {

    /**
     * @param warmupId id of the warm-up exercise, or null when the plan has none
     * @param exerciseIds planned main exercises, in display order
     * @param gameId planned game id, or null when the plan has no game
     * @param cooldownId id of the cool-down exercise, or null
     * @param savedExerciseIds exercise ids that already have a saved result
     * @param gameApplied whether the game result was already saved
     * @return index of the first incomplete step (caller coerces to the last
     *         step when everything is already saved)
     */
    fun firstIncompleteStepIndex(
        warmupId: String?,
        exerciseIds: List<String>,
        gameId: String?,
        cooldownId: String?,
        savedExerciseIds: Set<String>,
        gameApplied: Boolean,
    ): Int {
        var index = 0
        if (warmupId != null) {
            if (warmupId !in savedExerciseIds) return index
            index++
        }
        for (id in exerciseIds) {
            if (id !in savedExerciseIds) return index
            index++
        }
        if (gameId != null) {
            if (!gameApplied) return index
            index++
        }
        if (cooldownId != null) {
            if (cooldownId !in savedExerciseIds) return index
            index++
        }
        return index
    }
}
