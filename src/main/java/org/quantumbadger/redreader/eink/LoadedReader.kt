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

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import org.quantumbadger.redreader.R
import org.quantumbadger.redreader.adapters.GroupedRecyclerViewAdapter
import org.quantumbadger.redreader.reddit.RedditCommentListItem
import org.quantumbadger.redreader.reddit.RedditPostListItem
import org.quantumbadger.redreader.reddit.kthings.RedditComment
import org.quantumbadger.redreader.reddit.kthings.RedditPost
import org.quantumbadger.redreader.reddit.prepared.RedditChangeDataManager
import org.quantumbadger.redreader.reddit.prepared.RedditPreparedPost
import org.quantumbadger.redreader.views.RedditPostView

/** The existing listing owns authentication, filtering, ordering, caching and pagination requests. */
object LoadedReader {
	@JvmStatic
	fun showFeed(
		activity: AppCompatActivity,
		adapter: GroupedRecyclerViewAdapter,
		listener: RedditPostView.PostSelectionListener
	) {
		val posts = adapter.snapshotVisibleItems().filterIsInstance<RedditPostListItem>()
			.map { it.post }.associateBy { it.src.src.name.value }
		if (posts.isEmpty()) {
			Toast.makeText(activity, R.string.eink_empty, Toast.LENGTH_SHORT).show()
			return
		}
		val feed = posts.values.map { discussion(it.src.src, false, null) }
		LoadedReaderDialog(activity, feed, null) { id ->
			posts[id]?.let { listener.onPostCommentsSelected(it) }
		}.show()
	}

	@JvmStatic
	fun showThread(
		activity: AppCompatActivity,
		post: RedditPreparedPost,
		selfTextVisible: Boolean,
		adapter: GroupedRecyclerViewAdapter,
		changes: RedditChangeDataManager
	) {
		val replies = adapter.snapshotVisibleItems().asSequence()
			.filterIsInstance<RedditCommentListItem>()
			.filter { it.isComment && !it.isHidden && !it.isCollapsed(changes) }
			.map { reply(it.asComment().parsedComment.rawComment, it.indent) }
			.toList()
		val thread = discussion(post.src.src, selfTextVisible, replies)
		LoadedReaderDialog(activity, emptyList(), thread) {}.show()
	}

	internal fun discussion(post: RedditPost, visible: Boolean, replies: List<Reply>?): Discussion {
		val body = when {
			!visible -> ""
			post.spoiler -> "[Spoiler]"
			!post.selftext?.decoded.isNullOrBlank() -> readable(post.selftext?.decoded)
			!post.is_self -> post.domain?.decoded.orEmpty()
			else -> ""
		}
		val id = post.name.value
		return Discussion(id, post.subreddit.decoded, post.title?.decoded.orEmpty(),
			Reply(post.author?.decoded ?: "[deleted]", post.score, body, id = id), replies.orEmpty(),
			replies?.size ?: post.num_comments)
	}

	internal fun reply(comment: RedditComment, depth: Int) = Reply(
		comment.author?.decoded ?: "[deleted]",
		if (comment.score_hidden) null else comment.ups - comment.downs,
		readable(comment.body?.decoded), depth, comment.name.value
	)

	private fun readable(text: String?): String {
		// The static text renderer cannot reveal spoilers interactively.
		if (text == null) return "[deleted]"
		return if (">!" in text || "](/spoiler" in text) "[Spoiler]" else text
	}
}

/** Never serialize a thread into Intent extras, saved state or a second on-disk cache. */
internal class LoadedReaderDialog(
	private val host: AppCompatActivity,
	private val feed: List<Discussion>,
	private val thread: Discussion?,
	private val select: (String) -> Unit
) : Dialog(host, android.R.style.Theme_Material_Light_NoActionBar), DefaultLifecycleObserver {
	private val prefs = host.getSharedPreferences("reading", Context.MODE_PRIVATE)
	private val keys = PageKeys()
	private lateinit var pane: ReaderPane

	override fun onCreate(savedInstanceState: Bundle?) {
		super<Dialog>.onCreate(savedInstanceState)
		window?.let {
			it.addFlags(host.window.attributes.flags and (FLAG_SECURE or FLAG_KEEP_SCREEN_ON))
			WindowCompat.enableEdgeToEdge(it)
			WindowCompat.getInsetsController(it, it.decorView).apply {
				isAppearanceLightStatusBars = true
				isAppearanceLightNavigationBars = true
			}
		}
		render(null)
		setOnKeyListener { _, _, event ->
			keys.handle(event, prefs.getBoolean("volume", true),
				prefs.getBoolean("reverse", false), pane::turn)
		}
		host.lifecycle.addObserver(this)
	}

	// Drop the snapshot rather than retaining private content across account changes.
	override fun onStop(owner: LifecycleOwner) = dismiss()

	override fun onStop() {
		host.lifecycle.removeObserver(this)
		super<Dialog>.onStop()
	}

	override fun onWindowFocusChanged(hasFocus: Boolean) {
		super.onWindowFocusChanged(hasFocus)
		if (!hasFocus) keys.reset()
	}

	private fun render(anchor: Anchor?) {
		val root = LinearLayout(context).apply {
			orientation = LinearLayout.VERTICAL
			setBackgroundColor(Color.WHITE)
			isFocusableInTouchMode = true
			if (android.os.Build.VERSION.SDK_INT >= 26) defaultFocusHighlightEnabled = false
		}
		ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
			val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
				WindowInsetsCompat.Type.displayCutout())
			view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
			insets
		}
		val bar = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
		bar.addView(context.label(context.getString(R.string.eink_close), 16f) { dismiss() },
			context.dp(76), MATCH_PARENT)
		val title = thread?.let { "r/${it.community}" } ?: context.getString(R.string.eink_loaded_feed)
		bar.addView(context.label(title, 19f).apply { isSingleLine = true },
			LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
		bar.addView(context.label("Aa", 20f) {
			context.readingSettings { render(pane.position) }
		}.apply { contentDescription = context.getString(R.string.eink_settings) },
			context.dp(64), MATCH_PARENT)
		root.addView(bar, MATCH_PARENT, context.dp(54))
		root.addView(View(context).apply { setBackgroundColor(Color.BLACK) },
			MATCH_PARENT, context.dp(1))
		pane = ReaderPane(context, thread, prefs.getInt("size", 19), null, feed) { id ->
			dismiss()
			select(id)
		}
		pane.position = anchor
		root.addView(pane, MATCH_PARENT, MATCH_PARENT)
		setContentView(root)
		root.requestFocus()
	}
}
