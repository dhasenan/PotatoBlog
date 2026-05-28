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

class NewPostPopup @Inject constructor(
  val display: Display,
  val bus: EventBus,
  val ctx: Context
) {
  // - path
  // - markdown vs HTML
  // - post vs page
  val self = Shell(display, SWT.APPLICATION_MODAL.or(SWT.DIALOG_TRIM))
  val pathLabel = Label(self, 0)
  val pathEntry = Text(self, SWT.SINGLE)
  val formatLabel = Label(self, 0)
  val formatSelect = Combo(self, SWT.DROP_DOWN.or(SWT.READ_ONLY))
  val typeLabel = Label(self, 0)
  val typeSelect = Combo(self, SWT.DROP_DOWN.or(SWT.READ_ONLY))
  val buttonContainer = Composite(self, 0)
  val ok = Button(buttonContainer, SWT.RIGHT)
  val cancel = Button(buttonContainer, SWT.RIGHT)
  init {
    self.layout = GridLayout(2, true)
    val buttonContainerLayout = RowLayout()
    buttonContainerLayout.pack = true
    buttonContainer.layout = buttonContainerLayout

    pathLabel.text = "&Path"
    pathLabel.layoutData = GridData(SWT.LEFT, SWT.FILL, false, false)
    pathEntry.layoutData = GridData(SWT.FILL, SWT.FILL, true, false)
    pathEntry.addModifyListener({
      ok.enabled = (pathEntry.text.length > 0)
    })
    formatLabel.text = "Format"
    formatLabel.layoutData = GridData(SWT.LEFT, SWT.FILL, false, false)
    formatSelect.layoutData = GridData(SWT.FILL, SWT.FILL, true, false)
    formatSelect.setItems("Markdown", "HTML")
    formatSelect.data = listOf(BodyType.MARKDOWN, BodyType.HTML)
    typeLabel.text = "Type"
    typeLabel.layoutData = GridData(SWT.LEFT, SWT.FILL, false, false)
    typeSelect.layoutData = GridData(SWT.FILL, SWT.FILL, true, false)
    typeSelect.setItems("Post", "Page")
    typeSelect.data = listOf(PostType.BLOGPOST, PostType.PAGE)
    buttonContainer.layoutData = GridData(SWT.FILL, SWT.FILL, true, false, 2, 1)
    ok.text = "&Ok"
    ok.addListener(SWT.Selection, {evt -> okClicked() })
    cancel.text = "&Cancel"
    cancel.addListener(SWT.Selection, {evt -> self.close() })
  }

  fun okClicked() {
    val post = Post()
    post.path = pathEntry.text
    val btd = formatSelect.data as List<BodyType>
    post.bodyType = btd[formatSelect.selectionIndex]
    val ptd = typeSelect.data as List<PostType>
    post.type = ptd[typeSelect.selectionIndex]
    ctx.blog!!.posts.add(post)
    bus.post(FileAdded(post))
    bus.post(FileOpened(post))
    self.close()
  }

  fun show() {
    typeSelect.select(0)
    pathEntry.text = ""
    ok.enabled = false
    self.open()
  }
}

class PostInfoView @Inject constructor(
  val ctx: Context,
  val display: Display,
): View<Composite>() {
  var post: Post? = null
  lateinit var title: Text
  lateinit var path: Text
  lateinit var postType: Combo
  lateinit var publicationStatus: Button
  lateinit var publishDate: DateTime
  lateinit var publishTime: DateTime
  lateinit var expander: ExpandItem
  lateinit var expandBar: ExpandBar
  val listeners = mutableListOf<ModifyListener>()

  override fun build() {
    expandBar = ExpandBar(parent as Composite, SWT.V_SCROLL.or(SWT.FILL))
    expandBar.layout = FillLayout()
    expandBar.layoutData = GridData(SWT.FILL, SWT.TOP, true, false)
    self = Composite(expandBar, SWT.FILL)
    self.layout = GridLayout(2, false)

    fun label(text: String) {
      val label = Label(self, 0)
      label.text = text
      label.layoutData = GridData(SWT.LEFT, SWT.CENTER, false, false)
    }

    // title
    label("Title")
    title = Text(self, SWT.BORDER)
    title.editable = true
    title.layoutData = GridData(SWT.FILL, SWT.CENTER, true, false)
    title.addListener(SWT.Modify, { modified(it) })
    // path
    label("Path")
    path = Text(self, SWT.BORDER)
    path.editable = true
    path.layoutData = GridData(SWT.FILL, SWT.CENTER, true, false)
    path.addListener(SWT.Modify, { modified(it) })
    // type (post vs page)
    label("Type")
    postType = Combo(self, SWT.DROP_DOWN)
    postType.setItems("Page", "Post")
    postType.data = listOf(PostType.PAGE, PostType.BLOGPOST)
    postType.layoutData = GridData(SWT.FILL, SWT.CENTER, true, false)
    postType.addListener(SWT.Selection, { modified(it) })
    // publication status
    publicationStatus = Button(self, SWT.CHECK)
    publicationStatus.text = "Published"
    publicationStatus.layoutData = GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1)
    publicationStatus.addListener(SWT.Selection, { modified(it) })

    label("Publish Date")
    val datePanel = Composite(self, 0)
    datePanel.layoutData = GridData(SWT.LEFT, SWT.CENTER, false, false, 1, 1)
    datePanel.layout = RowLayout()
    // publication date
    publishDate = DateTime(datePanel, SWT.DATE)
    publishDate.addListener(SWT.Selection, { modified(it) })
    // publication time
    publishTime = DateTime(datePanel, SWT.TIME)
    publishTime.addListener(SWT.Selection, { modified(it) })

    expander = ExpandItem(expandBar, SWT.FILL, 0)
    expander.expanded = true
    expander.text = "Post details"
    expander.control = self
    expander.height = self.computeSize(SWT.DEFAULT, SWT.DEFAULT).y
    expandBar.addExpandListener(object: ExpandListener {
      override fun itemCollapsed(e: ExpandEvent) {
        resized()
      }
      override fun itemExpanded(e: ExpandEvent) {
        resized()
      }
    })
  }

  fun resized() {
    display.asyncExec({
      expander.height = self.computeSize(SWT.DEFAULT, SWT.DEFAULT).y
      expandBar.requestLayout()
    })
  }

  fun modified(event: Event) {
    val p = post
    if (p == null) return
    p.title = title.text
    p.path = path.text
    p.publishDate = java.time.ZonedDateTime.of(
      publishDate.year,
      publishDate.month + 1,
      publishDate.day,
      publishTime.hours,
      publishTime.minutes,
      0,
      0,
      java.time.ZoneId.systemDefault()
    )
    p.type = (postType.data as List<PostType>)[postType.selectionIndex]
    if (publicationStatus.selection) {
      p.status = PostStatus.PUBLISHED
    } else {
      p.status = PostStatus.DRAFT
    }

    val mod = ModifyEvent(event)
    for (m in listeners) {
      m.modifyText(mod)
    }
  }

  fun addModifyListener(m: ModifyListener) {
    listeners.add(m)
  }

  @Subscribe
  fun fileOpened(f: FileOpened) {
    this.post = null
    val file = f.file
    if (file !is Post) return
    title.text = file.title
    path.text = file.path
    postType.select(0)
    publicationStatus.selection = file.status == PostStatus.PUBLISHED
    val d = file.publishDate
    publishDate.setDate(d.year, d.month.value - 1, d.dayOfMonth)
    publishTime.setTime(d.hour, d.minute, d.second)
    this.post = file
  }
}

@Singleton
class EditView @Inject constructor(
  val ctx: Context,
  val infoView: PostInfoView,
  val display: Display
): View<Composite>() {
  lateinit var bodyEdit: StyledText
  var post: Post? = null
  val listeners = mutableListOf<ModifyListener>()

  override fun build() {
    self = Composite(parent as Composite, SWT.FILL)
    self.setLayout(GridLayout(1, true))
    infoView.parent = self
    infoView.addModifyListener({
      for (listener in listeners) {
        listener.modifyText(it)
      }
    })

    val fonts = display.getFontList("Monospace", true)
    bodyEdit = StyledText(self, SWT.MULTI.or(SWT.V_SCROLL))
    bodyEdit.layoutData = GridData(SWT.FILL, SWT.FILL, true, true)
    bodyEdit.font = Font(display, fonts[0])
    bodyEdit.addModifyListener({
      val p = post
      if (p != null) {
        p.unsavedBody = text
        for (listener in listeners) {
          listener.modifyText(it)
        }
      }
    })
  }

  @Subscribe
  fun beforeSave(evt: BeforeSave) {
    val e = post
    if (e == null) return
    e.body = bodyEdit.text
  }

  @Subscribe
  fun fileOpened(evt: FileOpened) {
    val f = evt.file
    if (f !is Post) {
      return
    }
    post = f
    infoView.post = f
    f.unsavedBody = f.body
    bodyEdit.text = f.body
    bodyEdit.editable = true
  }

  fun addModifyListener(m: ModifyListener) {
    listeners.add(m)
  }

  val text: String
    get() {
      // For some reason, `text` often comes with trailing null bytes
      return bodyEdit.text.replace("\u0000", "")
    }
}

@Singleton
class Preview @Inject constructor(
  val edit: EditView,
): View<Browser>() {
  var blog: Blog? = null
  var post: Post? = null

  override fun build() {
    self = Browser(parent as Composite, SWT.NONE)
    self.javascriptEnabled = false
    // I want a callback that lets me reject attempts to browse outside the correct domain
    // But that seems not to be possible
    // Disabling javascript disables a lot of potential badness
    edit.addModifyListener({ evt -> this.update() })
    showDefaultText()
  }

  fun showDefaultText() {
    self.setText("<html><body>Open a post or page to see a preview of it</body></html>", false)
  }

  @Subscribe
  fun changedBlog(evt: ChangedBlog) {
    blog = evt.blog
    showDefaultText()
  }

  @Subscribe
  fun fileOpened(evt: FileOpened) {
    val f = evt.file
    if (f is Post) {
      post = f
    } else {
      post = null
    }
    update()
  }

  fun update() {
    val b = blog
    val p = post
    if (b == null || p == null) {
      showDefaultText()
      return
    }
    val url = "http://localhost:${SERVER_PORT}${p.path}"
    if (self.url == url) {
      self.refresh()
    } else {
      self.url = url
    }
  }
}

