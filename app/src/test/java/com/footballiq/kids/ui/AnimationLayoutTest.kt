package com.footballiq.kids.ui

import com.footballiq.kids.domain.model.AnimElement
import com.footballiq.kids.domain.model.MotionAnimation
import com.footballiq.kids.ui.components.AnimLayout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Audit tests (P1): animation elements - especially ZONE - must render with the
 * dimensions defined in the JSON, at every screen size, never invisible, never
 * outside the canvas.
 */
class AnimationLayoutTest {

    private val smallCanvas = 360f to 210f   // small phone diagram
    private val largeCanvas = 1080f to 630f  // large phone / tablet

    private fun assertVisibleAndInside(rect: AnimLayout.RectF, canvasW: Float, canvasH: Float, msg: String) {
        assertTrue("$msg: invisible (too small) ${rect.width}x${rect.height}", rect.width >= 8f && rect.height >= 8f)
        assertTrue("$msg: out of left edge", rect.left >= 0f)
        assertTrue("$msg: out of top edge", rect.top >= 0f)
        assertTrue("$msg: out of right edge", rect.left + rect.width <= canvasW + 0.01f)
        assertTrue("$msg: out of bottom edge", rect.top + rect.height <= canvasH + 0.01f)
    }

    @Test
    fun `zone uses the w and h from the json`() {
        val el = AnimElement(kind = "ZONE", x = 0.38f, y = 0.36f, w = 0.24f, h = 0.34f)
        val (cw, ch) = smallCanvas
        val rect = AnimLayout.zoneRect(el, cw, ch)
        assertEquals(0.24f * cw, rect.width, 0.5f)
        assertEquals(0.34f * ch, rect.height, 0.5f)
        assertVisibleAndInside(rect, cw, ch, "normal zone")
    }

    @Test
    fun `zone keeps proportions between small and large screens`() {
        val el = AnimElement(kind = "ZONE", x = 0.5f, y = 0.5f, w = 0.2f, h = 0.3f)
        val small = AnimLayout.zoneRect(el, smallCanvas.first, smallCanvas.second)
        val large = AnimLayout.zoneRect(el, largeCanvas.first, largeCanvas.second)
        assertEquals(small.width / smallCanvas.first, large.width / largeCanvas.first, 0.01f)
        assertEquals(small.height / smallCanvas.second, large.height / largeCanvas.second, 0.01f)
    }

    @Test
    fun `zone without w and h falls back to a safe default instead of collapsing`() {
        // This is the pre-fix failure mode: JSON had w/h, model dropped them,
        // rendering collapsed to ~8px. The fallback must stay clearly visible.
        val el = AnimElement(kind = "ZONE", x = 0.4f, y = 0.4f)
        val (cw, ch) = smallCanvas
        val rect = AnimLayout.zoneRect(el, cw, ch)
        assertTrue("fallback too small", rect.width >= 0.08f * minOf(cw, ch))
        assertTrue("fallback too small", rect.height >= 0.08f * minOf(cw, ch))
        assertVisibleAndInside(rect, cw, ch, "fallback zone")
    }

    @Test
    fun `zone without w and h can derive its size from the first path point`() {
        val el = AnimElement(kind = "ZONE", x = 0.3f, y = 0.3f, path = listOf(listOf(0.5f, 0.6f)))
        val (cw, ch) = smallCanvas
        val rect = AnimLayout.zoneRect(el, cw, ch)
        assertEquals(0.2f * cw, rect.width, 0.5f)
        assertEquals(0.3f * ch, rect.height, 0.5f)
        assertVisibleAndInside(rect, cw, ch, "path-derived zone")
    }

    @Test
    fun `extremely small zone is enlarged to stay visible`() {
        val el = AnimElement(kind = "ZONE", x = 0.5f, y = 0.5f, w = 0.001f, h = 0.001f)
        val (cw, ch) = largeCanvas
        val rect = AnimLayout.zoneRect(el, cw, ch)
        assertTrue(rect.width >= 0.08f * minOf(cw, ch))
        assertTrue(rect.height >= 0.08f * minOf(cw, ch))
        assertVisibleAndInside(rect, cw, ch, "tiny zone")
    }

    @Test
    fun `zone near the canvas edge is clamped inside`() {
        val el = AnimElement(kind = "ZONE", x = 0.9f, y = 0.85f, w = 0.3f, h = 0.3f)
        val (cw, ch) = smallCanvas
        val rect = AnimLayout.zoneRect(el, cw, ch)
        assertVisibleAndInside(rect, cw, ch, "overflowing zone")
    }

    // ---------- real content pack ----------

    @Serializable
    private data class AnimationsFile(val animations: List<MotionAnimation>)

    private fun animationsFile(): File {
        val candidates = listOf(
            File("src/main/assets/content/animations.json"),
            File("app/src/main/assets/content/animations.json"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `real animations json parses with the w and h fields intact`() {
        val json = Json { ignoreUnknownKeys = true }
        val animations = json.decodeFromString<AnimationsFile>(animationsFile().readText()).animations
        assertTrue("expected the full animation pack", animations.size >= 30)
        val zones = animations.flatMap { it.elements }.filter { it.kind == "ZONE" }
        assertTrue("pack should contain ZONE elements", zones.isNotEmpty())
        zones.forEach { z ->
            assertTrue("ZONE ${z.label} lost its w in parsing", z.w > 0f)
            assertTrue("ZONE ${z.label} lost its h in parsing", z.h > 0f)
        }
    }

    @Test
    fun `every zone of the real pack renders visible and inside the canvas on both screen sizes`() {
        val json = Json { ignoreUnknownKeys = true }
        val animations = json.decodeFromString<AnimationsFile>(animationsFile().readText()).animations
        val zones = animations.flatMap { a -> a.elements.filter { it.kind == "ZONE" } }
        assertTrue(zones.isNotEmpty())
        for (canvas in listOf(smallCanvas, largeCanvas)) {
            zones.forEach { z ->
                val rect = AnimLayout.zoneRect(z, canvas.first, canvas.second)
                assertVisibleAndInside(rect, canvas.first, canvas.second, "ZONE ${z.label} @${canvas.first}x${canvas.second}")
            }
        }
    }

    @Test
    fun `all element kinds of the real pack are supported and within canvas coordinates`() {
        val json = Json { ignoreUnknownKeys = true }
        val animations = json.decodeFromString<AnimationsFile>(animationsFile().readText()).animations
        val supportedKinds = setOf("PLAYER", "BALL", "CONE", "GOAL", "ARROW", "ZONE", "LABEL")
        val usedKinds = animations.flatMap { it.elements }.map { it.kind }.toSet()
        assertTrue("pack uses no elements at all", usedKinds.isNotEmpty())
        assertTrue("unsupported kinds used: ${usedKinds - supportedKinds}", usedKinds.all { it in supportedKinds })
        animations.flatMap { it.elements }.forEach { el ->
            assertTrue("${el.kind} x out of range", el.x in -0.01f..1.01f)
            assertTrue("${el.kind} y out of range", el.y in -0.01f..1.01f)
        }
    }
}
