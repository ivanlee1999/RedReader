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

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.edit
import androidx.core.text.bold
import androidx.core.text.buildSpannedString
import androidx.core.text.inSpans
import androidx.core.text.scale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.quantumbadger.redreader.R
import org.quantumbadger.redreader.reddit.prepared.markdown.MarkdownParser

internal fun Context.dp(value: Int) = (resources.displayMetrics.density * value + .5f).toInt()

internal fun Context.label(caption: String, size: Float, action: (() -> Unit)? = null) =
	TextView(this).apply {
		text = caption
		textSize = size
		setTextColor(Color.BLACK)
		gravity = Gravity.CENTER
		if (action != null) {
			setTypeface(Typeface.DEFAULT, Typeface.BOLD)
			setOnClickListener { action() }
		}
	}

internal class ReaderPane(
	context: Context,
	private val thread: Discussion?,
	private val fontSize: Int,
	private val selected: String?,
	private val feed: List<Discussion>,
	private val persist: Boolean = false,
	private val open: (String) -> Unit
) : LinearLayout(context) {
	private val store = context.getSharedPreferences("reading", Context.MODE_PRIVATE)
	private val key = thread?.id ?: "feed"
	private val margin = context.dp(18)
	private val gap = context.dp(32)
	private val body = FrameLayout(context)
	private val previous = context.label("‹  Prev", 16f) { turn(-1) }
	private val next = context.label("Next  ›", 16f) { turn(1) }
	private val counter = context.label("", 15f)
	private var pages = emptyList<Page>()
	private var index = 0
	private var measuring: Job? = null
	var position: Anchor? = null
	private val drawing = Paint(Paint.ANTI_ALIAS_FLAG)

	init {
		orientation = VERTICAL
		addView(body, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
		body.addOnLayoutChangeListener { _, l, t, r, b, oldL, oldT, oldR, oldB ->
			// FrameLayout has already laid out its children in this pass.
			if (r - l != oldR - oldL || b - t != oldB - oldT) body.post { reflow() }
		}
		addView(View(context).apply { setBackgroundColor(Color.BLACK) }, -1, context.dp(1))
		val footer = LinearLayout(context)
		for (item in listOf(previous, counter, next)) {
			footer.addView(item, LayoutParams(0, -1, 1f))
		}
		addView(footer, -1, context.dp(54))
	}

	private fun reflow() {
		val width = body.width - 2 * margin
		val height = body.height - 2 * margin
		if (!isAttachedToWindow || width <= 0 || height <= 0) return
		val anchor = if (!persist) position else store.getString("$key.id", null)?.let {
			Anchor(it, store.getInt("$key.offset", 0))
		}
		measuring?.cancel()
		pages = emptyList()
		body.removeAllViews()
		counter.setText(R.string.eink_loading)
		measuring = CoroutineScope(Dispatchers.Main.immediate).launch {
			pages = withContext(Dispatchers.Default) {
				paginate(blocks(width), height, gap, thread == null)
			}
			index = pages.pageFor(anchor)
			if (pages.isNotEmpty()) showPage()
		}
	}

	override fun onDetachedFromWindow() {
		measuring?.cancel()
		super.onDetachedFromWindow()
	}

	@Suppress("DEPRECATION") // StaticLayout.Builder requires API 23.
	private fun CoroutineScope.blocks(width: Int): List<Block> {
		val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
			typeface = Typeface.SERIF
			color = Color.BLACK
			textSize = TypedValue.applyDimension(
				TypedValue.COMPLEX_UNIT_SP, fontSize.toFloat(), resources.displayMetrics)
		}
		val rows = if (thread == null) feed.map { it.post } else listOf(thread.post) + thread.replies
		return rows.mapIndexed { i, row ->
			ensureActive()
			val topic = thread ?: feed[i]
			val indent = minOf(context.dp(16 * row.depth), width / 4)
			var bodyStart = 0
			val text = buildSpannedString {
				if (thread == null) {
					inSpans(TypefaceSpan("sans-serif")) {
						scale(.78f) { bold { append("r/${topic.community}") } }
					}
					append("\n")
				}
				if (thread == null || i == 0) {
					scale(if (thread == null) 1.14f else 1.32f) { bold { append(topic.title) } }
					append("\n")
				}
				inSpans(TypefaceSpan("sans-serif")) {
					scale(.78f) {
						bold { append("u/${row.author}") }
						row.score?.let { append("   ↑ $it") }
						if (thread == null || i == 0) {
							val count = topic.replyCount
							val quantity = if (thread != null && !persist) R.plurals.eink_loaded_replies
							else R.plurals.eink_replies
							append("   ·   ")
							append(resources.getQuantityString(quantity, count, count))
						}
					}
				}
				if (thread != null && row.text.isNotBlank()) {
					append("\n")
					bodyStart = length
					val formatted = try {
						MarkdownParser.parse(row.text.toCharArray()).inlineText()
					} catch (_: RuntimeException) {
						// Unsupported Markdown should not make the rest of a thread unreadable.
						row.text
					}
					append(formatted)
				}
			}
			val layout = StaticLayout(text, paint, width - indent, Layout.Alignment.ALIGN_NORMAL,
				1.18f, 0f, true)
			Block(if (thread == null) topic.id else row.id ?: "${topic.id}.$i", layout, indent, bodyStart)
		}
	}

	fun turn(step: Int) {
		if (index + step !in pages.indices) return
		index += step
		showPage()
		remember(pages[index].first())
	}

	private fun remember(slice: Slice) {
		position = Anchor(slice.block.id, slice.startOffset)
		if (!persist) return
		store.edit {
			putString("$key.id", slice.block.id)
			putInt("$key.offset", slice.startOffset)
		}
	}

	private fun showPage() {
		body.removeAllViews()
		for (slice in pages[index]) {
			val block = slice.block
			val view = object : View(context) {
				override fun onDraw(canvas: Canvas) {
					drawing.color = Color.BLACK
					if (slice.top > 0) canvas.drawRect(0f, 0f, width.toFloat(), 1f, drawing)
					if (block.indent > 0 || selected == block.id) {
						val left = maxOf(context.dp(4), block.indent - context.dp(10)).toFloat()
						canvas.drawRect(left, margin.toFloat(), left + context.dp(2),
							(margin + slice.height).toFloat(), drawing)
					}
					val x = margin + block.indent
					canvas.clipRect(x, margin, width - margin, margin + slice.height)
					canvas.translate(x.toFloat(), (margin - block.layout.getLineTop(slice.first)).toFloat())
					block.layout.draw(canvas)
				}
			}
			view.contentDescription = block.layout.text.subSequence(slice.startOffset, slice.endOffset).toString()
			view.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
			if (thread == null) {
				view.setOnClickListener {
					remember(slice)
					open(block.id)
				}
			}
			val params = FrameLayout.LayoutParams(-1, slice.height + gap)
			params.topMargin = slice.top
			body.addView(view, params)
		}
		// Leave the center clear. The named footer controls expose the same actions to TalkBack.
		if (thread != null) {
			for ((edge, step) in listOf(Gravity.START to -1, Gravity.END to 1)) {
				val zone = View(context).apply {
					importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
					setOnClickListener { turn(step) }
				}
				body.addView(zone, FrameLayout.LayoutParams(body.width / 4, -1, edge))
			}
		}
		counter.text = context.getString(R.string.eink_page, index + 1, pages.size)
		previous.isEnabled = index > 0
		next.isEnabled = index < pages.lastIndex
		for (button in listOf(previous, next)) {
			button.setTextColor(if (button.isEnabled) Color.BLACK else Color.GRAY)
		}
	}
}
