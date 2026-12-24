package com.jeiel85.sutul.core

/** One motif being stitched. [log] is an earlier [Stitching.log]. */
class Stitching(val motif: Motif, log: String = "") {
    private val state = IntArray(motif.size * motif.size)

    init { if (log.length == state.size && log.all { it in '0'..'2' }) log.forEachIndexed { i, c -> state[i] = c - '0' } }

    fun at(i: Int) = state[i]
    val log get() = state.joinToString("")
    val stitches get() = state.count { it == STITCH }
    /** Marks for empty cells are only the player's notes: the motif is done when the stitches are right. */
    val done get() = state.indices.all { (state[it] == STITCH) == motif.cells[it] }

    /** Makes cell [i] [what] ([NONE], [STITCH] or [MARK]); false when it is that already, off the cloth, or the motif is done. */
    fun put(i: Int, what: Int): Boolean {
        if (done || i !in state.indices || what !in NONE..MARK || state[i] == what) return false
        state[i] = what
        return true
    }

    fun clear() { if (!done) state.fill(NONE) }

    /** Puts right the first cell that is wrong: a missing stitch is made, a wrong one is taken out and marked. False when done. */
    fun hint(): Boolean {
        if (done) return false
        val i = state.indices.first { (state[it] == STITCH) != motif.cells[it] }
        state[i] = if (motif.cells[i]) STITCH else MARK
        return true
    }

    fun rowDone(y: Int) = Motif.clue(List(motif.size) { state[y * motif.size + it] == STITCH }) == motif.rows[y]
    fun colDone(x: Int) = Motif.clue(List(motif.size) { state[it * motif.size + x] == STITCH }) == motif.cols[x]

    companion object { const val NONE = 0; const val STITCH = 1; const val MARK = 2 }
}
