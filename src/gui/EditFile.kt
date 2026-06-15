package potatoblog.gui

import potatoblog.*
import com.google.common.eventbus.*
import org.eclipse.swt.*
import org.eclipse.swt.browser.*
import org.eclipse.swt.custom.*
import org.eclipse.swt.events.*
import org.eclipse.swt.graphics.*
import org.eclipse.swt.layout.*
import org.eclipse.swt.widgets.*
import jakarta.inject.*

// TODO dedupe this with Edit[Post]View
class EditTextFileView @Inject constructor(
  val bus: EventBus,
  val display: Display,
): View<Composite>() {
  var file: StaticFile? = null
  val listeners = mutableListOf<ModifyListener>()
  lateinit var text: TextEdit
  lateinit var path: Text
  lateinit var usage: Combo
  private val USAGE_OPTIONS = listOf(FileUsage.PUBLISH, FileUsage.TEMPLATE)
  
  override fun build() {
    self = Composite(parent, SWT.FILL)
    self.layout = GridLayout(2, false)

    // title
    formLabel(self, "Path")
    path = Text(self, SWT.BORDER)
    path.editable = true
    path.layoutData = GridData(SWT.FILL, SWT.CENTER, true, false)
    path.addListener(SWT.Modify, { modified(it) })
    // usage
    formLabel(self, "Use as...")
    usage = Combo(self, SWT.DROP_DOWN)
    usage.setItems("Public file", "Template")
    usage.data = USAGE_OPTIONS
    usage.layoutData = GridData(SWT.FILL, SWT.CENTER, true, false)
    usage.addListener(SWT.Selection, { modified(it) })
    // text
    text = TextEdit(self, display)
    val textData = GridData(SWT.FILL)
    textData.horizontalSpan = 2
    text.layoutData = textData
    text.addModifyListener({
      val f = file
      if (f != null)
        f.unsavedBody = text.text
    })
  }

  fun modified(e: Event) {
    val f = file
    if (f == null) return
    f.usage = USAGE_OPTIONS[usage.selectionIndex]
    if (f.path != path.text) {
      f.path = path.text
      bus.post(FileRenamed(f))
    }
  }

  @Subscribe
  fun fileOpened(f: FileOpened) {
    this.file = null
    val file = f.file
    if (file !is StaticFile) return
    this.file = file
    path.text = file.path
    usage.select(if (file.usage == FileUsage.PUBLISH) { 0 } else { 1 })
    if (file.canEditAsText) {
      text.text = file.body
      text.editable = true
    } else {
      text.editable = false
      text.text = ""
    }
  }

  @Subscribe
  fun beforeSave(evt: BeforeSave) {
    val e = file
    if (e == null) return
    e.body = text.text
  }
}
