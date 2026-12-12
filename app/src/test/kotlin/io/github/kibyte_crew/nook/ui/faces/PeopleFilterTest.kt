package io.github.kibyte_crew.nook.ui.faces

import io.github.kibyte_crew.nook.data.faces.PersonSummary
import kotlin.test.assertEquals
import org.junit.Test

class PeopleFilterTest {
    private fun person(id: String, name: String, hidden: Boolean = false) =
        PersonSummary(id, name, 1, null, null, hidden)

    private val people = listOf(person("a", "Anna"), person("u", ""), person("h", "Hal", true), person("x", "", true))

    private fun shown(filter: PeopleFilter) = people.matching(filter).map { it.id }

    @Test fun `hidden people are only under Hidden`() {
        assertEquals(listOf("a", "u"), shown(PeopleFilter.ALL))
        assertEquals(listOf("a"), shown(PeopleFilter.NAMED))
        assertEquals(listOf("u"), shown(PeopleFilter.UNNAMED))
        assertEquals(listOf("h", "x"), shown(PeopleFilter.HIDDEN))
    }
}
