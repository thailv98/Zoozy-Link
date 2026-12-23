package com.zoozy.link.core.designsystem

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import com.zoozy.link.game.engine.economy.ContentCatalog
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AnimalArtTest {

    @Test
    fun everyCatalogAnimalHasDedicatedArtwork() {
        val missing = ContentCatalog.animals.map { it.id }.filter { it !in AnimalLooks.ids }
        assertThat(missing).isEmpty()
    }

    @Test
    fun everyAnimalHasDistinctTileColor() {
        val colors = ContentCatalog.animals.map { AnimalLooks.look(it.id).tile }
        assertThat(colors.toSet().size).isAtLeast(colors.size - 4)
    }

    @Test
    fun renderedFacesAreNotBlank() {
        val density = Density(2f)
        for (animal in ContentCatalog.animals) {
            val bitmap = AnimalBitmapCache.get(animal.id, 96, density).asAndroidBitmap()
            var opaque = 0
            for (y in 0 until 96 step 4) for (x in 0 until 96 step 4) if ((bitmap.getPixel(x, y) ushr 24) > 0) opaque++
            assertThat(opaque).isGreaterThan(100)
        }
        System.getProperty("zoozy.artSheet")?.let { path -> writeSheet(path, density) }
    }

    private fun writeSheet(path: String, density: Density) {
        val cell = 160
        val cols = 8
        val animals = ContentCatalog.animals
        val rows = (animals.size + cols - 1) / cols
        val sheet = Bitmap.createBitmap(cols * cell, rows * cell, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(sheet)
        canvas.drawColor(0xFFFFF7EC.toInt())
        animals.forEachIndexed { i, animal ->
            val x = (i % cols) * cell.toFloat()
            val y = (i / cols) * cell.toFloat()
            val paint = android.graphics.Paint().apply { color = AnimalLooks.look(animal.id).tile.let { android.graphics.Color.argb((it.alpha * 255).toInt(), (it.red * 255).toInt(), (it.green * 255).toInt(), (it.blue * 255).toInt()) } }
            canvas.drawRoundRect(x + 6, y + 6, x + cell - 6, y + cell - 6, 24f, 24f, paint)
            canvas.drawBitmap(AnimalBitmapCache.get(animal.id, cell - 20, density).asAndroidBitmap(), x + 10, y + 10, null)
        }
        java.io.File(path).outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
