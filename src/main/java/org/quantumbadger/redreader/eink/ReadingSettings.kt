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
import android.content.Context
import android.widget.CheckBox
import android.widget.LinearLayout
import androidx.core.content.edit
import org.quantumbadger.redreader.R

internal fun Context.readingSettings(applied: () -> Unit) {
	val prefs = getSharedPreferences("reading", Context.MODE_PRIVATE)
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
			applied()
		}.show()
}
