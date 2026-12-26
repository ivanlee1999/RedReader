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

import android.view.KeyEvent

/** Only consume matched key pairs in the reader, never autorepeat or a lone key-up. */
internal class PageKeys {
	private val pressed = mutableSetOf<Int>()

	fun reset() = pressed.clear()

	fun handle(event: KeyEvent, volume: Boolean, reverse: Boolean, turn: (Int) -> Unit): Boolean {
		val code = event.keyCode
		if (event.action == KeyEvent.ACTION_UP) return pressed.remove(code)
		if (event.action != KeyEvent.ACTION_DOWN) return false
		val step = when (code) {
			KeyEvent.KEYCODE_PAGE_DOWN -> 1
			KeyEvent.KEYCODE_PAGE_UP -> -1
			KeyEvent.KEYCODE_VOLUME_DOWN -> if (volume) 1 else return false
			KeyEvent.KEYCODE_VOLUME_UP -> if (volume) -1 else return false
			else -> return false
		}
		if (event.repeatCount == 0 && pressed.add(code)) turn(if (reverse) -step else step)
		return true
	}
}
