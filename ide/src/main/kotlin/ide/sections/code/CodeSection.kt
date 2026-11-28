package ide.sections.code

import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.kotcrab.vis.ui.widget.VisScrollPane
import com.kotcrab.vis.ui.widget.VisTable
import com.kotcrab.vis.ui.widget.VisTextArea

class CodeSection(
    editor: VisTextArea,
    panelDrawable: (String, String) -> Drawable,
    focusScrollOnHover: (VisScrollPane) -> Unit
) : VisTable() {
    init {
        background(panelDrawable("151B23", "354354"))
        pad(8f)

        val editorScroll = VisScrollPane(editor).apply {
            setFadeScrollBars(false)
            setScrollbarsVisible(true)
            setForceScroll(false, false)
            setScrollingDisabled(true, false)
        }
        focusScrollOnHover(editorScroll)
        add(editorScroll).grow()
    }
}
