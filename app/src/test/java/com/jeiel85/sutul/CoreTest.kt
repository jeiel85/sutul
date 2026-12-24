package com.jeiel85.sutul

import com.jeiel85.sutul.core.Motif
import com.jeiel85.sutul.core.Stitching
import com.jeiel85.sutul.core.Stitching.Companion.MARK
import com.jeiel85.sutul.core.Stitching.Companion.NONE
import com.jeiel85.sutul.core.Stitching.Companion.STITCH
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CoreTest {
    private val motifs = (1..60).map { Motif(it) }

    @Test fun `the clues are the run lengths of the motif and every line has a stitch`() = motifs.forEach { m ->
        assertEquals(listOf(2, 1), Motif.clue(listOf(true, true, false, true, false))); assertEquals(emptyList<Int>(), Motif.clue(listOf(false, false))); assertEquals(listOf(3), Motif.clue(listOf(true, true, true)))
        for (k in 0 until m.size) {
            assertEquals(Motif.clue(List(m.size) { m.cells[k * m.size + it] }), m.rows[k]); assertEquals(Motif.clue(List(m.size) { m.cells[it * m.size + k] }), m.cols[k])
            assertTrue("motif ${m.number}", m.rows[k].isNotEmpty() && m.cols[k].isNotEmpty())
        }
        assertTrue(m.thread in 0 until Motif.THREADS); assertTrue("motif ${m.number}", Motif.solvable(m.size, m.rows, m.cols))
    }

    @Test fun `a motif is the same every time and later ones are bigger`() {
        for (n in listOf(1, 8, 30)) assertArrayEquals(Motif(n).cells, Motif(n).cells)
        assertEquals(5, motifs[0].size); assertEquals(10, motifs.last().size)
        assertTrue(motifs.zipWithNext().all { (a, b) -> a.size <= b.size })
    }

    @Test fun `only one motif fits the clues`() = motifs.take(6).forEach { m ->
        // Counted the slow way, with nothing of the line-by-line reasoning: every way to fill the rows that their clues allow, checked against the columns.
        val size = m.size
        val ways = m.rows.map { clue -> (0 until (1 shl size)).filter { bits -> Motif.clue(List(size) { bits shr it and 1 == 1 }) == clue } }
        var found = 0
        fun fill(y: Int, picked: IntArray) {
            if (y == size) { if ((0 until size).all { x -> Motif.clue(List(size) { picked[it] shr x and 1 == 1 }) == m.cols[x] }) found++; return }
            for (bits in ways[y]) { picked[y] = bits; fill(y + 1, picked) }
        }
        fill(0, IntArray(size))
        assertEquals("motif ${m.number}", 1, found)
        // A puzzle that needs a guess is told apart: two stitches on a diagonal fit as well the other way round.
        assertFalse(Motif.solvable(2, listOf(listOf(1), listOf(1)), listOf(listOf(1), listOf(1)))); assertTrue(Motif.solvable(2, listOf(listOf(2), listOf(1)), listOf(listOf(2), listOf(1))))
    }

    @Test fun `a cell is stitched, marked or cleared, and nothing else changes`() {
        val m = motifs[4]; val s = Stitching(m); val n = m.size * m.size
        assertTrue(s.put(3, STITCH)); assertFalse(s.put(3, STITCH)); assertEquals(STITCH, s.at(3)); assertEquals(1, s.stitches)
        assertTrue(s.put(3, MARK)); assertEquals(0, s.stitches); assertTrue(s.put(3, NONE)); assertFalse(s.put(3, NONE))
        assertFalse(s.put(-1, STITCH)); assertFalse(s.put(n, STITCH)); assertFalse(s.put(0, 3)); assertEquals("0".repeat(n), s.log)
        s.put(1, STITCH); s.put(2, MARK); s.clear(); assertEquals("0".repeat(n), s.log)
    }

    @Test fun `a line is done when its stitches make its runs, whatever the marks`() = motifs.take(30).forEach { m ->
        val s = Stitching(m)
        for (i in m.cells.indices) if (m.cells[i] && i / m.size == 0) s.put(i, STITCH) else if (i / m.size == 0) s.put(i, MARK)
        assertTrue(s.rowDone(0)); assertFalse(s.rowDone(1))
        val x = (0 until m.size).first { m.cells[it] }; assertEquals(m.cols[x] == listOf(1), s.colDone(x))
    }

    @Test fun `help finishes any motif from any stitches and then nothing changes`() = motifs.forEach { m ->
        val s = Stitching(m); val random = Random(m.number); val n = m.size * m.size
        repeat(random.nextInt(40)) { s.put(random.nextInt(n), random.nextInt(3)) }
        var asked = 0
        while (!s.done) { assertTrue(s.hint()); asked++; assertTrue("motif ${m.number}", asked <= n) }
        assertFalse(s.hint()); assertFalse(s.put(0, if (s.at(0) == STITCH) NONE else STITCH)); val log = s.log; s.clear(); assertEquals(log, s.log)
        assertTrue((0 until m.size).all { s.rowDone(it) && s.colDone(it) }); assertTrue(Stitching(m, log).done)
    }

    @Test fun `play goes on from the log and a useless log is ignored`() {
        val m = motifs[10]; val s = Stitching(m); val n = m.size * m.size
        s.put(0, STITCH); s.put(5, MARK)
        val again = Stitching(m, s.log); assertEquals(s.log, again.log); assertEquals(STITCH, again.at(0)); assertEquals(MARK, again.at(5))
        for (bad in listOf("", "x", "0".repeat(n - 1), "0".repeat(n + 1), "3" + "0".repeat(n - 1))) assertEquals(bad, "0".repeat(n), Stitching(m, bad).log)
    }
}
