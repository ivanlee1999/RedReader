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

import android.app.Application
import android.content.Context
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.descendants
import androidx.recyclerview.widget.RecyclerView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.quantumbadger.redreader.adapters.GroupedRecyclerViewAdapter
import org.quantumbadger.redreader.reddit.kthings.JsonUtils
import org.quantumbadger.redreader.reddit.kthings.RedditThing
import org.quantumbadger.redreader.reddit.kthings.UrlEncodedString
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w440dp-h879dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LoadedReaderTest {
	// Synthetic payloads go through RedReader's production decoder. No credentials or network.
	private fun post() = (JsonUtils.decodeRedditThingFromStream("""
		{"kind":"t3","data":{"name":"t3_story","id":"story","subreddit":"reading",
		"title":"Ink &amp; paper","author":"folio","permalink":"/r/reading/comments/story/",
		"num_comments":28,"score":31,"created_utc":1700000000,"is_self":true,
		"selftext":"A **story**","unknown":true}}
	""".byteInputStream()) as RedditThing.Post).data

	private fun comment() = (JsonUtils.decodeRedditThingFromStream("""
		{"kind":"t1","data":{"name":"t1_reply","id":"reply","author":"quill",
		"body":"First &amp; last","score_hidden":true,"ups":21,"created_utc":1700000001}}
	""".byteInputStream()) as RedditThing.Comment).data

	@Test fun mapsLoadedRowsWithoutInferringMissingCommentsOrShowingHiddenScores() {
		val post = post()
		val reply = LoadedReader.reply(comment(), 2)
		val thread = LoadedReader.discussion(post, true, listOf(reply))
		assertEquals("t3_story", thread.id)
		assertEquals("Ink & paper", thread.title)
		assertEquals("A **story**", thread.post.text)
		assertEquals(1, thread.replyCount)
		assertEquals("t1_reply", reply.id)
		assertEquals(2, reply.depth)
		assertEquals("First & last", reply.text)
		assertNull(reply.score)
		val feedItem = LoadedReader.discussion(post, false, null)
		assertEquals(28, feedItem.replyCount)
		assertTrue(feedItem.post.text.isEmpty())
	}

	@Test fun hiddenTextAndSpoilersAreNotExposed() {
		assertEquals("", LoadedReader.discussion(post(), false, emptyList()).post.text)
		assertEquals("[Spoiler]", LoadedReader.discussion(post().copy(spoiler = true),
			true, emptyList()).post.text)
		val reply = comment().copy(body = UrlEncodedString(">!secret!<"), author = null)
		assertEquals("[Spoiler]", LoadedReader.reply(reply, 0).text)
		assertEquals("[deleted]", LoadedReader.reply(reply, 0).author)
	}

	@Test fun listingSnapshotOmitsCollapsedDescendantsAndPreservesOrder() {
		val adapter = GroupedRecyclerViewAdapter(2)
		class Row(val hidden: Boolean) : GroupedRecyclerViewAdapter.Item<RecyclerView.ViewHolder>() {
			override fun getViewType() = View::class.java
			override fun isHidden() = hidden
			override fun onCreateViewHolder(group: ViewGroup): RecyclerView.ViewHolder = error("Unexpected bind")
			override fun onBindViewHolder(holder: RecyclerView.ViewHolder) = error("Unexpected bind")
		}
		val a = Row(false)
		val b = Row(false)
		adapter.appendToGroup(0, a)
		adapter.appendToGroup(0, Row(true))
		adapter.appendToGroup(1, b)
		adapter.updateHiddenStatus()
		val snapshot = adapter.snapshotVisibleItems()
		assertEquals(listOf(a, b), snapshot.toList())
		adapter.removeAllFromGroup(0)
		assertEquals(listOf(a, b), snapshot.toList())
	}

	@Test fun loadedThreadTurnsPagesAndDiscardsContentWhenHostStops() {
		val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
		val host = controller.get()
		host.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light)
		controller.setup()
		val longReply = LoadedReader.reply(comment().copy(
			body = UrlEncodedString("A sentence about reading. ".repeat(180))), 1)
		val thread = LoadedReader.discussion(post(), true, listOf(longReply))
		host.window.addFlags(FLAG_SECURE)
		val dialog = LoadedReaderDialog(host, emptyList(), thread) {}
		dialog.show()
		assertEquals(FLAG_SECURE, dialog.window!!.attributes.flags and FLAG_SECURE)
		val root = dialog.window!!.decorView as ViewGroup
		fun visiblePage(page: Int) = root.descendants.filterIsInstance<TextView>()
			.any { it.text.startsWith("Page $page /") }
		val looper = shadowOf(Looper.getMainLooper())
		val deadline = System.nanoTime() + 5_000_000_000L
		while (!visiblePage(1) && System.nanoTime() < deadline) {
			looper.idle()
			Thread.sleep(10)
		}
		assertTrue(visiblePage(1))
		assertTrue(root.descendants.any { it.contentDescription?.contains("Ink & paper") == true })
		dialog.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN))
		dialog.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_DOWN))
		assertTrue(visiblePage(2))
		assertTrue(host.getSharedPreferences("reading", Context.MODE_PRIVATE).all.isEmpty())
		controller.pause().stop()
		assertFalse(dialog.isShowing)
		controller.destroy()
	}
}
