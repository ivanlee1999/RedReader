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

package org.quantumbadger.redreader.einkweb

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.content.edit
import androidx.core.graphics.drawable.toDrawable
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.quantumbadger.redreader.R
import org.quantumbadger.redreader.eink.PageKeys

class EinkWebActivity : ComponentActivity() {
	private val keys = PageKeys()
	private val prefs by lazy { getSharedPreferences("web", MODE_PRIVATE) }
	private val script by lazy { assets.open("pages.js").bufferedReader().use { it.readText() } }
	private val browser by lazy { WebView(this) }
	private val address by lazy { label(R.string.web_address_hint) { openDialog() } }
	private val status by lazy { label(R.string.web_wait) }
	private val footer by lazy { LinearLayout(this) }
	private val progress by lazy {
		ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
			isIndeterminate = false
			progressDrawable = ClipDrawable(Color.BLACK.toDrawable(), Gravity.START, ClipDrawable.HORIZONTAL)
			setBackgroundColor(Color.LTGRAY)
			importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
		}
	}
	private val mode by lazy { label(R.string.web_scroll) { switchMode() } }
	private var pages = true
	private var generation = 0
	private var ready = false
	private val positions = mutableMapOf<String, Int>()
	private val settled = Runnable { turn(0) }
	private val refresh = Runnable { turn(0) }
	private val back = object : OnBackPressedCallback(false) {
		override fun handleOnBackPressed() = browser.goBack()
	}

	private fun dp(value: Int) = (resources.displayMetrics.density * value).toInt()

	private fun label(title: Int, action: (() -> Unit)? = null) = TextView(this).apply {
		setText(title)
		setTextColor(Color.BLACK)
		gravity = Gravity.CENTER
		textSize = 16f
		isSingleLine = true
		ellipsize = TextUtils.TruncateAt.END
		if (action != null) {
			setTypeface(Typeface.DEFAULT, Typeface.BOLD)
			setOnClickListener { action() }
		}
	}

	private fun stretch() = LinearLayout.LayoutParams(0, -1, 1f)

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		WindowCompat.enableEdgeToEdge(window)
		WindowCompat.getInsetsController(window, window.decorView).apply {
			isAppearanceLightStatusBars = true
			isAppearanceLightNavigationBars = true
		}
		onBackPressedDispatcher.addCallback(this, back)
		val root = object : LinearLayout(this) {
			override fun dispatchKeyEvent(event: KeyEvent): Boolean {
				if (pageKey(event)) return true
				return super.dispatchKeyEvent(event)
			}
		}
		root.orientation = LinearLayout.VERTICAL
		root.setBackgroundColor(Color.WHITE)
		ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
			val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
				WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
			view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
			insets
		}
		val bar = LinearLayout(this)
		address.contentDescription = getString(R.string.web_address)
		address.setTypeface(Typeface.SERIF, Typeface.BOLD)
		address.textSize = 20f
		status.setTypeface(Typeface.SERIF, Typeface.NORMAL)
		status.textSize = 17f
		address.gravity = Gravity.START or Gravity.CENTER_VERTICAL
		address.setPadding(dp(16), 0, 0, 0)
		bar.addView(address, stretch())
		bar.addView(label(R.string.web_reload_icon) { browser.reload() }.apply {
			contentDescription = getString(R.string.web_reload)
			textSize = 24f
		}, dp(48), -1)
		bar.addView(mode, dp(70), -1)
		bar.addView(label(R.string.web_type) { settingsDialog() }.apply {
			contentDescription = getString(R.string.web_settings)
			setTypeface(Typeface.SERIF, Typeface.BOLD)
			textSize = 21f
		}, dp(56), -1)
		footer.addView(label(R.string.web_previous) { turn(-1) }, stretch())
		footer.addView(status, stretch())
		footer.addView(label(R.string.web_next) { turn(1) }, stretch())
		root.addView(bar, -1, dp(48))
		root.addView(View(this).apply { setBackgroundColor(Color.BLACK) }, -1, dp(2))
		root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))
		root.addView(progress, -1, dp(2))
		root.addView(footer, -1, dp(48))
		root.isFocusableInTouchMode = true
		if (android.os.Build.VERSION.SDK_INT >= 26) root.defaultFocusHighlightEnabled = false
		setContentView(root)
		root.requestFocus()
		configureBrowser()
		if (savedInstanceState != null) {
			if (!savedInstanceState.getBoolean("pages", true)) switchMode()
			savedInstanceState.getString("url")?.let {
				positions[it] = savedInstanceState.getInt("position")
			}
			if (browser.restoreState(savedInstanceState) != null) return
		}
		val url = intent.dataString?.takeIf { trusted(it.toUri()) }
		browser.loadUrl(url ?: "https://www.reddit.com/r/Onyx_Boox/")
	}

	private fun pageKey(event: KeyEvent) = pages && keys.handle(event,
		prefs.getBoolean("volume", true), prefs.getBoolean("reverse", false), ::turn)

	override fun onKeyDown(keyCode: Int, event: KeyEvent) =
		pageKey(event) || super.onKeyDown(keyCode, event)

	override fun onKeyUp(keyCode: Int, event: KeyEvent) =
		pageKey(event) || super.onKeyUp(keyCode, event)

	private fun trusted(uri: Uri): Boolean {
		val host = uri.host ?: return false
		return uri.scheme == "https" && uri.encodedAuthority == host && '\\' !in uri.toString() &&
			(host == "reddit.com" || host == "www.reddit.com" || host == "old.reddit.com")
	}

	@SuppressLint("SetJavaScriptEnabled") // Reddit's UI and local columns. No native JS bridge.
	private fun configureBrowser() {
		browser.settings.apply {
			allowFileAccess = false
			allowContentAccess = false
			mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
			mediaPlaybackRequiresUserGesture = true
			domStorageEnabled = true
			javaScriptEnabled = true
			textZoom = prefs.getInt("zoom", 100)
		}
		browser.webViewClient = object : WebViewClient() {
			override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
				if (!request.isForMainFrame) return false
				return navigate(request.url, request.hasGesture())
			}

			@Deprecated("Legacy WebView callback")
			override fun shouldOverrideUrlLoading(view: WebView, url: String) =
				navigate(url.toUri(), true)

			override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
				generation++
				ready = false
				browser.removeCallbacks(refresh)
				browser.removeCallbacks(settled)
				if (!trusted(url.toUri())) {
					view.stopLoading()
					status.setText(R.string.web_failed)
					return
				}
				progress.progress = 0
				status.setText(R.string.web_wait)
			}

			override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
				back.isEnabled = view.canGoBack()
				val uri = url.toUri()
				if (!trusted(uri)) return
				val name = if (uri.pathSegments.firstOrNull() == "r")
					uri.pathSegments.take(2).joinToString("/") else uri.host
				address.text = getString(R.string.web_location, name)
				address.contentDescription = getString(R.string.web_location_description, name)
				scheduleRefresh()
			}

			override fun onPageCommitVisible(view: WebView, url: String) {
				if (view.url == url && trusted(url.toUri())) {
					ready = true
					scheduleRefresh()
				}
			}

			override fun onPageFinished(view: WebView, url: String) {
				if (view.url != url || !trusted(url.toUri())) return
				back.isEnabled = view.canGoBack()
				ready = true
				turn(0)
				browser.removeCallbacks(settled)
				browser.postDelayed(settled, 1800)
			}
		}
		browser.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> scheduleRefresh() }
	}

	private fun navigate(uri: Uri, gesture: Boolean): Boolean {
		if (trusted(uri)) return false
		if (gesture && uri.scheme == "https" && uri.host != null) {
			AlertDialog.Builder(this).setTitle(R.string.web_external).setMessage(uri.host)
				.setNegativeButton(android.R.string.cancel, null)
				.setPositiveButton(R.string.web_go) { _, _ ->
					try {
						startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
					} catch (_: ActivityNotFoundException) {
						Toast.makeText(this, R.string.web_failed, Toast.LENGTH_SHORT).show()
					}
				}.show()
		}
		return true
	}

	private fun scheduleRefresh() {
		browser.removeCallbacks(refresh)
		browser.postDelayed(refresh, 400)
	}

	private fun turn(step: Int) {
		val url = browser.url ?: return
		if (!ready || !trusted(url.toUri())) return
		val resume = if (step == 0) positions[url] else null
		val current = generation
		browser.evaluateJavascript("$script\nwindow.rrPage && window.rrPage($step,$pages,$resume)") { result ->
			if (current != generation || !pages || isDestroyed || browser.url != url) return@evaluateJavascript
			val numbers = Regex("""\[(\d+),(\d+)]""").matchEntire(result.orEmpty())
			val page = numbers?.groupValues?.get(1)?.toIntOrNull() ?: 0
			val count = numbers?.groupValues?.get(2)?.toIntOrNull() ?: 0
			if (page in 1..count) {
				positions[url] = page - 1
				status.text = getString(R.string.web_page, page, count)
				progress.max = count
				progress.progress = page
			} else {
				switchMode()
				Toast.makeText(this, R.string.web_fallback, Toast.LENGTH_SHORT).show()
			}
		}
	}

	private fun switchMode() {
		pages = !pages
		keys.reset()
		footer.visibility = if (pages) View.VISIBLE else View.GONE
		progress.visibility = footer.visibility
		mode.setText(if (pages) R.string.web_scroll else R.string.web_pages)
		turn(0)
	}

	private fun openDialog() {
		val field = EditText(this).apply {
			inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
			setText(browser.url)
			selectAll()
		}
		AlertDialog.Builder(this).setTitle(R.string.web_address).setView(field)
			.setNegativeButton(android.R.string.cancel, null)
			.setPositiveButton(R.string.web_go) { _, _ ->
				val value = field.text.toString().trim()
				val name = value.trim('/').removePrefix("r/")
				val url = if (name.matches(Regex("[A-Za-z0-9_]{2,32}")))
					"https://www.reddit.com/r/$name/" else value
				if (trusted(url.toUri())) browser.loadUrl(url)
				else Toast.makeText(this, R.string.web_invalid, Toast.LENGTH_SHORT).show()
			}.show()
	}

	private fun settingsDialog() {
		val box = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			setPadding(dp(20), dp(8), dp(20), dp(8))
		}
		var zoom = browser.settings.textZoom
		val size = label(R.string.web_size)
		fun resize(delta: Int) {
			zoom = (zoom + delta).coerceIn(80, 180)
			size.text = getString(R.string.web_size, zoom)
		}
		resize(0)
		box.addView(LinearLayout(this).apply {
			addView(label(R.string.web_smaller) { resize(-10) }, dp(48), -1)
			addView(size, stretch())
			addView(label(R.string.web_larger) { resize(10) }, dp(48), -1)
		}, -1, dp(52))
		fun option(id: Int, key: String, default: Boolean) = CheckBox(this).apply {
			setText(id)
			isChecked = prefs.getBoolean(key, default)
			box.addView(this)
		}
		val volume = option(R.string.web_volume, "volume", true)
		val reverse = option(R.string.web_reverse, "reverse", false)
		AlertDialog.Builder(this).setTitle(R.string.web_settings).setView(box)
			.setNegativeButton(android.R.string.cancel, null)
			.setPositiveButton(android.R.string.ok) { _, _ ->
				prefs.edit {
					putInt("zoom", zoom)
					putBoolean("volume", volume.isChecked)
					putBoolean("reverse", reverse.isChecked)
				}
				browser.settings.textZoom = zoom
				scheduleRefresh()
			}.show()
	}

	override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
		val handled = super.dispatchTouchEvent(event)
		// Expanding a reply changes the number of columns without resizing the WebView.
		if (pages && event.actionMasked == android.view.MotionEvent.ACTION_UP) scheduleRefresh()
		return handled
	}

	override fun onSaveInstanceState(outState: Bundle) {
		browser.saveState(outState)
		outState.putString("url", browser.url)
		outState.putBoolean("pages", pages)
		outState.putInt("position", positions[browser.url] ?: 0)
		super.onSaveInstanceState(outState)
	}

	override fun onWindowFocusChanged(hasFocus: Boolean) {
		super.onWindowFocusChanged(hasFocus)
		if (!hasFocus) keys.reset()
	}

	override fun onPause() {
		browser.onPause()
		super.onPause()
	}

	override fun onResume() {
		super.onResume()
		browser.onResume()
	}

	override fun onDestroy() {
		browser.removeCallbacks(refresh)
		browser.removeCallbacks(settled)
		(browser.parent as? LinearLayout)?.removeView(browser)
		browser.destroy()
		super.onDestroy()
	}
}
