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

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import org.quantumbadger.redreader.R
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat

class EinkActivity : ComponentActivity() {
	private val keys = PageKeys()
	private val prefs by lazy { getSharedPreferences("reading", MODE_PRIVATE) }
	private val wide get() = resources.configuration.screenWidthDp >= 720
	private var active: Discussion? = null
	private lateinit var reader: ReaderPane
	private val back = object : OnBackPressedCallback(false) {
		override fun handleOnBackPressed() = show(null)
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		WindowCompat.enableEdgeToEdge(window)
		WindowCompat.getInsetsController(window, window.decorView).apply {
			isAppearanceLightStatusBars = true
			isAppearanceLightNavigationBars = true
		}
		onBackPressedDispatcher.addCallback(this, back)
		val id = savedInstanceState?.getString("discussion")
		show(samples.find { it.id == id } ?: if (wide) samples.first() else null)
	}

	override fun onSaveInstanceState(outState: Bundle) {
		outState.putString("discussion", active?.id)
		super.onSaveInstanceState(outState)
	}

	private fun show(topic: Discussion?) {
		active = topic
		back.isEnabled = topic != null && !wide
		val root = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			setBackgroundColor(Color.WHITE)
		}
		ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
			val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
				WindowInsetsCompat.Type.displayCutout())
			view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
			insets
		}
		val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
		if (back.isEnabled) {
			bar.addView(label("‹  Feed", 16f) { show(null) }, dp(80), -1)
		}
		val title = if (back.isEnabled) "r/${topic?.community}" else "RedReader"
		bar.addView(label(title, 21f).apply {
			setTypeface(Typeface.SERIF, Typeface.BOLD)
			gravity = Gravity.START or Gravity.CENTER_VERTICAL
			if (!back.isEnabled) setPadding(dp(18), 0, 0, 0)
			isSingleLine = true
		}, LinearLayout.LayoutParams(0, -1, 1f))
		bar.addView(label("OFFLINE DEMO", 11f).apply { letterSpacing = .08f }, -2, -1)
		bar.addView(label("Aa", 21f) { settings() }.apply {
			contentDescription = "Reading settings"
			setTypeface(Typeface.SERIF, Typeface.BOLD)
		}, dp(64), -1)
		root.addView(bar, -1, dp(56))
		root.addView(View(this).apply { setBackgroundColor(Color.BLACK) }, -1, dp(2))
		val panes = LinearLayout(this)
		val size = prefs.getInt("size", 19)
		fun pane(item: Discussion?) = ReaderPane(this, item, size, topic?.id) { id ->
			show(samples.first { it.id == id })
		}
		if (wide) {
			panes.addView(pane(null), LinearLayout.LayoutParams(0, -1, .39f))
			panes.addView(View(this).apply { setBackgroundColor(Color.BLACK) }, dp(1), -1)
		}
		reader = pane(topic)
		panes.addView(reader, LinearLayout.LayoutParams(0, -1, if (wide) .61f else 1f))
		root.addView(panes, -1, -1)
		// Keep Android from spending the first hardware page key leaving touch mode.
		root.isFocusableInTouchMode = true
		if (android.os.Build.VERSION.SDK_INT >= 26) root.defaultFocusHighlightEnabled = false
		setContentView(root)
		root.requestFocus()
	}

	private fun settings() {
		val panel = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			setPadding(dp(20), dp(10), dp(20), dp(4))
		}
		var size = prefs.getInt("size", 19)
		val value = label(getString(R.string.eink_font_size, size), 17f)
		val row = LinearLayout(this)
		fun adjust(delta: Int) {
			size = (size + delta).coerceIn(15, 29)
			value.text = getString(R.string.eink_font_size, size)
		}
		row.addView(label("A−", 20f) { adjust(-2) }, dp(64), -1)
		row.addView(value, LinearLayout.LayoutParams(0, -1, 1f))
		row.addView(label("A+", 20f) { adjust(2) }, dp(64), -1)
		panel.addView(row, -1, dp(52))
		fun option(title: String, key: String, initial: Boolean) = CheckBox(this).apply {
			text = title
			isChecked = prefs.getBoolean(key, initial)
			panel.addView(this, -1, dp(52))
		}
		val volume = option("Turn pages with volume keys", "volume", true)
		val reverse = option("Reverse button direction", "reverse", false)
		AlertDialog.Builder(this)
			.setTitle("Reading settings")
			.setView(panel)
			.setNegativeButton("Cancel", null)
			.setPositiveButton("Apply") { _, _ ->
				prefs.edit {
					putInt("size", size)
					putBoolean("volume", volume.isChecked)
					putBoolean("reverse", reverse.isChecked)
				}
				show(active)
			}.show()
	}

	private fun pageKey(event: KeyEvent) = keys.handle(event,
		prefs.getBoolean("volume", true), prefs.getBoolean("reverse", false), reader::turn)

	override fun onKeyDown(keyCode: Int, event: KeyEvent) =
		pageKey(event) || super.onKeyDown(keyCode, event)

	override fun onKeyUp(keyCode: Int, event: KeyEvent) =
		pageKey(event) || super.onKeyUp(keyCode, event)

	override fun onWindowFocusChanged(hasFocus: Boolean) {
		super.onWindowFocusChanged(hasFocus)
		if (!hasFocus) keys.reset()
	}
}
