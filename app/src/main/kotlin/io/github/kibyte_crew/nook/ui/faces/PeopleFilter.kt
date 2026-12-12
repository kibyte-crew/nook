package io.github.kibyte_crew.nook.ui.faces

import androidx.annotation.StringRes
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.PersonSummary

/** Which people the Faces page shows. Hidden ones appear under [HIDDEN] only. */
enum class PeopleFilter(@param:StringRes val label: Int) {
    ALL(R.string.filter_all),
    NAMED(R.string.faces_filter_named),
    UNNAMED(R.string.faces_unnamed),
    HIDDEN(R.string.faces_filter_hidden)
}

fun List<PersonSummary>.matching(filter: PeopleFilter): List<PersonSummary> = filter {
    when (filter) {
        PeopleFilter.ALL -> !it.hidden
        PeopleFilter.NAMED -> !it.hidden && it.name.isNotBlank()
        PeopleFilter.UNNAMED -> !it.hidden && it.name.isBlank()
        PeopleFilter.HIDDEN -> it.hidden
    }
}
