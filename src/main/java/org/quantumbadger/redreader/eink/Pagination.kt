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

import android.text.Layout

/** A stable offset survives changes to the font, pane width and page height. */
internal data class Anchor(val id: String, val offset: Int)

internal data class Block(
	val id: String,
	val layout: Layout,
	val indent: Int = 0,
	// First body character. Keep the byline with at least one line of text.
	val bodyStart: Int = 0
)

internal data class Slice(
	val block: Block,
	val first: Int,
	val end: Int,
	val top: Int
) {
	val startOffset get() = block.layout.getLineStart(first)
	val endOffset get() = block.layout.getLineStart(end)
	val height get() = block.layout.getLineTop(end) - block.layout.getLineTop(first)
}

internal typealias Page = List<Slice>

internal fun List<Page>.pageFor(anchor: Anchor?): Int {
	if (anchor == null) return 0
	return indexOfFirst { page ->
		page.any { it.block.id == anchor.id && anchor.offset in it.startOffset until it.endOffset }
	}.coerceAtLeast(0)
}

/**
 * Measure once, then draw slices of the very same Layout. A page break never
 * causes the text to wrap differently. End line is exclusive throughout.
 */
internal fun paginate(blocks: List<Block>, height: Int, gap: Int, keepWhole: Boolean): List<Page> {
	require(height > 0 && gap >= 0)
	val pages = mutableListOf<Page>()
	var page = mutableListOf<Slice>()
	var used = 0

	fun flush() {
		if (page.isNotEmpty()) pages.add(page)
		page = mutableListOf()
		used = 0
	}

	for (block in blocks) {
		val layout = block.layout
		val lead = layout.getLineForOffset(block.bodyStart) + 1
		val minimum = if (keepWhole && layout.height <= height) layout.height else layout.getLineTop(lead)
		if (used > 0 && used + gap + minimum > height) flush()

		var first = 0
		while (first < layout.lineCount) {
			val top = if (used == 0) 0 else used + gap
			val limit = layout.getLineTop(first) + height - top
			var end = first
			while (end < layout.lineCount && layout.getLineTop(end + 1) <= limit) end++
			// Even a tiny multi-window viewport must make forward progress.
			if (end == first) end++
			val slice = Slice(block, first, end, top)
			page.add(slice)
			used = top + slice.height
			first = end
			if (first < layout.lineCount) flush()
		}
	}
	flush()
	return pages
}
