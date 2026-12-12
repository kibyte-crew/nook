package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.kibyte_crew.nook.data.faces.FaceBox
import kotlin.test.assertEquals
import org.junit.Test

class FaceCropTest {
    @Test fun `the face fills the square with room around it`() = assertEquals(
        Rect(-25f, -25f, 175f, 175f),
        faceCrop(FaceBox(0.25f, 0.25f, 0.75f, 0.75f), Size(100f, 100f), 150f)
    )
}
