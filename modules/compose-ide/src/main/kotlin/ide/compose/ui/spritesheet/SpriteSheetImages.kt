package ide.compose.ui.spritesheet

import ide.compose.application.model.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import ide.compose.application.model.SpriteSheetEditorModel
import java.awt.image.BufferedImage

internal fun SpriteSheetEditorModel.imageBitmap(): ImageBitmap {
    val pixels = pixelsSnapshot()
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val rgba = pixels[y * width + x]
            val argb = ((rgba ushr 24 and 0xFF) shl 16) or
                ((rgba ushr 16 and 0xFF) shl 8) or
                (rgba ushr 8 and 0xFF) or
                ((rgba and 0xFF) shl 24)
            image.setRGB(x, y, argb)
        }
    }
    return image.toComposeImageBitmap()
}
