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

internal data class Reply(val author: String, val score: Int, val text: String, val depth: Int = 0)
internal data class Discussion(
	val id: String, val community: String, val title: String, val post: Reply, val replies: List<Reply>
)

// Entirely fictional. The renderer only needs an ordered snapshot of the visible replies.
internal val samples = listOf(
	Discussion("night", "ereaders", "What finally got you reading again?",
		Reply("papertrail", 824, """
			I put a small reader in the pocket where I used to keep my phone. Two weeks later I finished a book on the train, standing up, with one hand wrapped around a pole.

			The surprising part was **how little time I needed**. Six minutes waiting for a bus. Four minutes before the kettle boiled. A page between stops.

			What small change made the biggest difference for you?
		""".trimIndent()),
		listOf(
			Reply("owlpost", 316, """
				I stopped taking a whole library on the train. I used to spend the first few stops browsing covers, opening samples, then trying to remember which chapter I had reached in a different book.

				Now my home screen has one shortcut. It opens the book at the last sentence I read. On Friday evenings I go through the library and pick a book for the following week. Sometimes I pick the same one again.

				There is a funny stretch on my commute where the train comes out of a tunnel and crosses the river. For a while I treated that bridge as a test. If I looked up before we got there, I had picked the wrong book. Then one morning I looked up just as the sun hit the windows on the other side of the carriage. Everyone was looking out at the same little boat, a bright red tug pulling a barge full of yellow cranes.

				I kept thinking about the tug all day. That night I found a book about the people who work on the river. It was a collection of interviews with pilots and deckhands, the sort of thing I would never have noticed on a shelf.

				So I have retired the test. I still take one book with me and I still look out of the window. Some mornings the book gets the whole ride. Other mornings the view wins.
			""".trimIndent()),
			Reply("shoreline", 96, "I love that the river picked your next book. Was there an interview that stayed with you?", 1),
			Reply("owlpost", 57, "A pilot described steering in fog by counting the seconds between an engine sound and its echo off the warehouses. I listen for the echo now.", 2),
			Reply("margin_notes", 201, "I made the type bigger. I had spent years adjusting it until the page looked like a paperback, even though I was holding it much further away."),
			Reply("folio", 61, "Same. A generous line height helped me find my place after looking up at a station sign.", 1),
			Reply("quietcar", 152, "My trick is to stop halfway through a scene. I can always remember what is happening when I come back. Ending at a chapter break was making every morning feel like starting over."),
			Reply("maproom", 87, "I started reading short stories aloud with my daughter. We alternate pages and give each other the difficult voices. The dog in our current book has a very convincing Scottish accent."),
			Reply("leftbank", 44, "I keep a list of places to look up after I finish a chapter. Looking them up straight away used to take me down a very long rabbit hole."),
			Reply("nightshift", 32, "My library started a silent reading hour. Twenty people, two kettles and an old clock. We talk about our books for the last ten minutes.")
		)
	),
	Discussion("walk", "photography", "One lens, one street, thirty mornings",
		Reply("side_light", 531, "For a month I walked down the same street with a fixed lens. I went out at seven each morning, even in the rain. By the third week I could tell the time by the shadow of the bakery sign.\n\nI printed the pictures in order. The last one is an empty shop window with the reflection of the first bus."),
		listOf(
			Reply("contactsheet", 165, "Did you take the same frame every day or did you let yourself move around?"),
			Reply("side_light", 90, "Same corner to start, then anywhere on the block. Having one repeatable frame made the changes in the trees much easier to see.", 1),
			Reply("silvergrain", 63, "Try it again in winter. The shop interiors start to show up when the street is still dark."),
			Reply("iris", 21, "Our photography class did something similar with a single park bench. By the end we knew the names of three regulars and six dogs.")
		)
	),
	Discussion("maps", "AskHistorians", "How did people find an address before street numbers?",
		Reply("greenatlas", 412, "A letter in a family notebook gives the address as the second house past a blue door. How much local knowledge did a messenger need?"),
		listOf(
			Reply("archivist", 139, "What town and decade was it? I would start with a directory from the period and look for the names of shops on the same street."),
			Reply("greenatlas", 54, "It was a small port town. There is a little drawing of an anchor just below the address. I wonder if it was a shop sign.", 1),
			Reply("chartroom", 31, "The local library might have a collection of trade cards. The engravings sometimes include the whole front of a building.")
		)
	),
	Discussion("ink", "eink", "Do you prefer buttons or tap zones for turning pages?",
		Reply("linen", 386, "I read with either hand depending on which side of the train I sit on. A reversible rocker has become my favorite feature. How do you have yours set up?"),
		listOf(Reply("octavo", 103, "I use the lower button to go forward and the upper one to go back. On a desk I use the edge of the display instead."),
			Reply("papertrail", 45, "I reverse them when I change hands. The most important thing is one page per press, even if I hold the key down for a moment."))),
	Discussion("bread", "Breadit", "The first loaf I baked in a cold kitchen",
		Reply("crumb", 264, "I drew a pencil line on a paper band around the jar. It took all afternoon for the starter to move a finger above it. By breakfast we had a loaf with a thin, crackling crust."),
		listOf(Reply("ryefield", 70, "I use a rubber band around the jar for the same reason. The smell of the first slice is worth waiting for."))),
	Discussion("language", "French", "A notebook of sentences I heard on the bus",
		Reply("petiteplume", 197, "I write down one sentence a day and try changing the subject or the tense on the ride home. Today it was *On descend au prochain arrêt.*"),
		listOf(Reply("bilingue", 44, "Try writing a possible reply too. A tiny dialogue is easy to recall when you need it."))),
	Discussion("stars", "Astronomy", "What can you see from a city balcony?",
		Reply("moonrise", 174, "I have a clear view to the east and about twenty minutes before the moon disappears behind the roof. What would you draw first?"),
		listOf(Reply("luna", 41, "Start with the edge between light and shadow. Draw it again tomorrow and look for the shapes that have changed."))),
	Discussion("library", "books", "Which library would you go back to just for the building?",
		Reply("bookend", 126, "Mine had a glass floor above the stacks. You could see the colored spines below your shoes as you walked."),
		listOf(Reply("inkstone", 29, "A tiny branch in an old railway station. The reading room still has the clock and the wooden benches.")))
)
