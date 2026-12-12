package io.github.kibyte_crew.nook.ui.faces

import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceQuestion
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Empty while recognition is off. */
internal fun shownQuestions(faces: FaceRepository, settings: SettingsRepository): Flow<List<FaceQuestion>> =
    combine(settings.settings.map { it.faceRecognition }, faces.observeReview()) { on, questions ->
        if (on) questions else emptyList()
    }

internal fun shownPeople(faces: FaceRepository, settings: SettingsRepository): Flow<List<PersonSummary>> =
    combine(settings.settings.map { it.faceRecognition }, faces.observePeople()) { on, people ->
        if (on) people else emptyList()
    }
