package potatoblog.gui

import potatoblog.*
import com.google.common.eventbus.Subscribe
import org.eclipse.swt.*
import org.eclipse.swt.browser.*
import org.eclipse.swt.custom.*
import org.eclipse.swt.events.*
import org.eclipse.swt.graphics.*
import org.eclipse.swt.layout.*
import org.eclipse.swt.widgets.*
import com.google.common.eventbus.EventBus
import jakarta.inject.*
import java.util.Timer
import java.nio.file.*
import java.util.stream.Stream

fun formLabel(parent: Composite, text: String): Label {
  val label = Label(parent, 0)
  label.text = text
  label.layoutData = GridData(SWT.LEFT, SWT.CENTER, false, false)
  return label
}

abstract class View<TComposite> where TComposite : Composite {
  lateinit var self: TComposite
  private lateinit var _parent: Composite
  var parent: Composite
  set(value) {
    _parent = value
    build()
    val s = self
    s.pack()
  }
  get() {
    return _parent
  }

  abstract fun build()

  var layoutData: Any
    get() { return self.layoutData} 
    set(value) { self.layoutData = value }
}

@Singleton
class ErrorDialog @Inject constructor(val display: Display) {
  val self = Shell(display, SWT.APPLICATION_MODAL.or(SWT.DIALOG_TRIM))
  val label = Label(self, SWT.NONE)
  val okButton = Button(self, SWT.PUSH)
  init {
    self.layout = RowLayout()
    label.image = display.getSystemImage(SWT.ICON_ERROR)
    okButton.text = "&OK"
    okButton.addListener(SWT.Selection, {e -> self.close()})
  }

  fun show(message: String) {
    label.text = message
    self.open()
  }
}

fun ctrl(c: Char): Int {
  return SWT.MOD1 or c.code
}

class TextEdit @Inject constructor(val display: Display): View<StyledText>() {
  val mainStyle = StyleRange()
  override fun build() {
    val fonts = display.getFontList("Monospace", true)
    self = StyledText(parent, SWT.BORDER.or(SWT.V_SCROLL).or(SWT.WRAP))
    self.font = Font(display, fonts[0].name, 18, SWT.NORMAL)
    // TODO
    mainStyle.foreground = display.getSystemColor(SWT.COLOR_WHITE)
    mainStyle.background = display.getSystemColor(SWT.COLOR_BLACK)
    // TODO line numbers etc
  }

  fun addModifyListener(listener: ModifyListener) {
    self.addModifyListener(listener)
  }

  var editable: Boolean
    get() { return self.editable }
    set(v) { self.editable = v }

  var text: String
    get() {
      // For some reason, `text` often comes with trailing null bytes
      return self.text.replace("\u0000", "")
    }
    set(v) {
      self.text = v
      self.editable = true
    }
}
