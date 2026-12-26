/*******************************************************************************
 * This file is part of RedReader.
 *
 * RedReader is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * RedReader is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with RedReader.  If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/

package org.quantumbadger.redreader.eink

import android.text.StaticLayout
import android.text.TextPaint
import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EinkReaderTest {
	private val text = "A short heading\n" + "A longer reply with an emoji 🌱 and 中文. ".repeat(45)
	private fun block(id: String, value: String, width: Int = 300): Block {
		val layout = StaticLayout.Builder.obtain(value, 0, value.length, TextPaint().apply {
			textSize = 26f
		}, width).setLineSpacing(0f, 1.18f).build()
		return Block(id, layout, bodyStart = value.indexOf('\n') + 1)
	}

	@Test fun linesRemainContinuousAndFitWithinEachPage() {
		val rows = listOf(block("a", text), block("b", "One more reply"), block("c", text))
		for (height in listOf(130, 360, 901, 1234)) {
			val pages = paginate(rows, height, 12, false)
			assertTrue(pages.size > 1)
			for (page in pages) {
				assertTrue(page.isNotEmpty())
				assertTrue(page.last().let { it.top + it.height <= height })
				page.zipWithNext().forEach { (a, b) -> assertEquals(a.top + a.height + 12, b.top) }
			}
			for (row in rows) {
				val slices = pages.flatten().filter { it.block == row }
				assertEquals(row.layout.text.toString(), slices.joinToString("") {
					row.layout.text.substring(it.startOffset, it.endOffset)
				})
				assertEquals((0 until row.layout.lineCount).toList(), slices.flatMap { it.first until it.end })
			}
		}
	}

	@Test fun nextPageKeepsBylineWithBodyAndFeedRowsWhole() {
		val first = block("a", "First")
		val reply = block("b", "Author\nSecond\nThird")
		val blocks = listOf(first, reply)
		val height = first.layout.height + reply.layout.getLineTop(1)
		assertEquals(1, paginate(blocks, height, 0, false).first().size)
		val pages = paginate(blocks, reply.layout.height, 0, true)
		assertEquals(2, pages.size)
		assertEquals(reply.layout.lineCount, pages.last().single().end)
	}

	@Test fun anchorFollowsTheSameTextAfterReflow() {
		val pages = paginate(listOf(block("a", text)), 290, 20, false)
		val anchor = Anchor("a", pages[3].first().startOffset)
		assertEquals(3, pages.pageFor(anchor))
		val resized = paginate(listOf(block("a", text, 480)), 410, 20, false)
		val slice = resized[resized.pageFor(anchor)].single()
		assertTrue(anchor.offset in slice.startOffset until slice.endOffset)
		assertEquals(0, resized.pageFor(Anchor("missing", 0)))
	}

	@Test fun physicalKeysTurnOnceAndRespectPreferences() {
		val keys = PageKeys()
		val turns = mutableListOf<Int>()
		fun send(code: Int, action: Int = 0, repeats: Int = 0, enabled: Boolean = true,
				reversed: Boolean = false) =
			keys.handle(KeyEvent(1, 1, action, code, repeats), enabled, reversed) { turns.add(it) }
		for (code in listOf(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_UP,
				KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_PAGE_UP)) {
			assertTrue(send(code))
			assertTrue(send(code, repeats = 1))
			assertTrue(send(code, KeyEvent.ACTION_UP))
		}
		assertFalse(send(KeyEvent.KEYCODE_VOLUME_UP, enabled = false))
		assertFalse(send(KeyEvent.KEYCODE_BACK))
		assertTrue(send(KeyEvent.KEYCODE_PAGE_DOWN, enabled = false, reversed = true))
		keys.reset()
		assertFalse(send(KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.ACTION_UP))
		assertEquals(listOf(1, -1, 1, -1, -1), turns)
	}
}
