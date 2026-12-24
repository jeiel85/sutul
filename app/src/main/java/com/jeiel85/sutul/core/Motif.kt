package com.jeiel85.sutul.core

import kotlin.random.Random

/** Motif [number]: a mirrored pattern to be stitched from the run lengths of its rows and columns. The number seeds it, so it is the same for everyone. */
class Motif(val number: Int) {
    val size = SIZES[((number - 1) / 3).coerceAtMost(SIZES.lastIndex)]
    val thread: Int
    /** Which cells are stitched in the finished motif. */
    val cells: BooleanArray
    /** For each row, top to bottom, the lengths of its runs of stitches from the left; for each column the same from the top. */
    val rows: List<List<Int>>
    val cols: List<List<Int>>

    init {
        val random = Random(number * 7919L + 19)
        thread = random.nextInt(THREADS)
        // Many patterns leave a cell that can only be guessed; those are thrown away.
        var made: BooleanArray
        do made = draw(random) while (!fair(made))
        cells = made; rows = rowsOf(made); cols = colsOf(made)
    }

    private fun rowsOf(a: BooleanArray) = List(size) { y -> clue(List(size) { a[y * size + it] }) }
    private fun colsOf(a: BooleanArray) = List(size) { x -> clue(List(size) { a[it * size + x] }) }

    private fun draw(random: Random): BooleanArray {
        val kind = random.nextInt(3); val full = .45f + random.nextFloat() * .2f
        val seed = BooleanArray(size * size) { random.nextFloat() < full }
        // Mirrored left to right, in all four quarters, or across the diagonal: that is what makes it a motif and not noise.
        return BooleanArray(size * size) { i ->
            val x = i % size; val y = i / size
            when (kind) { 0 -> seed[minOf(x, size - 1 - x) + y * size]; 1 -> seed[minOf(x, size - 1 - x) + minOf(y, size - 1 - y) * size]; else -> seed[maxOf(x, y) + minOf(x, y) * size] }
        }
    }

    private fun fair(a: BooleanArray): Boolean {
        val rows = rowsOf(a); val cols = colsOf(a)
        return rows.all { it.isNotEmpty() } && cols.all { it.isNotEmpty() } && a.count { it } * 10 in size * size * 4..size * size * 7 && solvable(size, rows, cols)
    }

    companion object {
        const val THREADS = 6
        private val SIZES = listOf(5, 6, 7, 8, 9, 10)

        fun clue(line: List<Boolean>) = buildList { var run = 0; for (on in line + false) if (on) run++ else if (run > 0) { add(run); run = 0 } }

        /** Whether the clues can be worked out one line at a time, never guessing; then there is only one motif that fits them. */
        fun solvable(size: Int, rows: List<List<Int>>, cols: List<List<Int>>): Boolean {
            val grid = IntArray(size * size) // 0 not known, 1 stitched, 2 empty
            var moved = true
            while (moved) {
                moved = false
                for (k in 0 until 2 * size) {
                    val at = if (k < size) List(size) { k * size + it } else List(size) { it * size + k - size }
                    val clue = if (k < size) rows[k] else cols[k - size]
                    val known = at.map { grid[it] }
                    val stitched = BooleanArray(size); val empty = BooleanArray(size); val line = IntArray(size)
                    // Every way to lay the runs that agrees with what is known; a cell the same in all of them is known from now on.
                    fun lay(run: Int, from: Int) {
                        if (run == clue.size) {
                            if ((from until size).any { known[it] == 1 }) return
                            for (i in from until size) line[i] = 2
                            for (i in 0 until size) if (line[i] == 1) stitched[i] = true else empty[i] = true
                            return
                        }
                        val len = clue[run]; val later = clue.drop(run + 1).sum() + clue.size - run - 1
                        for (s in from..size - len - later) {
                            if ((from until s).any { known[it] == 1 }) break
                            if ((s until s + len).any { known[it] == 2 } || (s + len < size && known[s + len] == 1)) continue
                            for (i in from until s) line[i] = 2
                            for (i in s until s + len) line[i] = 1
                            if (s + len < size) line[s + len] = 2
                            lay(run + 1, minOf(s + len + 1, size))
                        }
                    }
                    lay(0, 0)
                    for (i in 0 until size) if (known[i] == 0 && stitched[i] != empty[i]) { grid[at[i]] = if (stitched[i]) 1 else 2; moved = true }
                }
            }
            return grid.none { it == 0 }
        }
    }
}
