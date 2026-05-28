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

abstract class View<TComposite> where TComposite : Widget {
  lateinit var self: TComposite

  var parent: Widget? = null
  set(value) {
    field = value
    build()
    val s = self
    if (s is Control) {
      s.pack()
    }
  }

  abstract fun build()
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

