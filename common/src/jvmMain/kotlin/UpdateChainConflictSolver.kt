package dev.inmo.plagubot.suggestionsbot.common

import dev.inmo.micro_utils.fsm.common.State

/**
 * Decides whether an FSM chain can move to a context occupied by another chain.
 * The shared state manager uses the first decision from its solvers and allows replacement
 * when no solver makes a decision.
 */
fun interface UpdateChainConflictSolver {
    /**
     * Evaluates the update while the default state manager holds its write lock.
     *
     * @param from Current state of the chain being updated.
     * @param to Proposed state in the destination context.
     * @param stateOnContext State occupying the destination context.
     * @return `true` to replace the chain at the destination, `false` to reject the update,
     * or `null` to defer the decision.
     */
    suspend operator fun invoke(from: State, to: State, stateOnContext: State): Boolean?
}
