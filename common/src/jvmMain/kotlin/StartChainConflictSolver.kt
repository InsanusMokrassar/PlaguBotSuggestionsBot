package dev.inmo.plagubot.suggestionsbot.common

import dev.inmo.micro_utils.fsm.common.State

/**
 * Decides whether a new FSM chain may replace an active chain in the same context.
 * The shared state manager uses the first decision from its solvers and allows replacement
 * when no solver makes a decision.
 */
fun interface StartChainConflictSolver {
    /**
     * Evaluates the start while the default state manager holds its write lock.
     *
     * @param exists Active state in the context where the new chain would start.
     * @param new Initial state for the new chain.
     * @return `true` to replace the active chain, `false` to refuse the start, or `null` to defer the decision.
     */
    suspend operator fun invoke(exists: State, new: State): Boolean?
}
