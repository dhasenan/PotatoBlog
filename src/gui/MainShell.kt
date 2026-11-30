package potatoblog.gui

import potatoblog.*
import com.google.common.eventbus.Subscribe
import org.apache.commons.io.FilenameUtils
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

@Singleton
class EditBlogView @Inject constructor(val bus: EventBus, val mainShell: Shell) {
  val self: Shell = Shell(mainShell)
  val name: Text
  val baseURL: Text
  val author: Text

  var blog: Blog? = null

  init {
    self.layout = GridLayout(2, false)
    formLabel(self, "Name")
    name = Text(self, SWT.BORDER.or(SWT.FILL))
    formLabel(self, "Base URL")
    baseURL = Text(self, SWT.BORDER.or(SWT.FILL))
    formLabel(self, "Author")
    author = Text(self, SWT.BORDER.or(SWT.FILL))

    val okCancelComposite = Composite(self, 0)
    val okCancelData = GridData()
    okCancelData.horizontalSpan = 2
    okCancelData.horizontalAlignment = SWT.END
    okCancelComposite.layoutData = okCancelData
    val row = RowLayout()
    row.justify = true
    row.marginRight = 0
    okCancelComposite.layout = row
    val cancelButton = Button(okCancelComposite, SWT.RIGHT)
    cancelButton.text = "&Cancel"
    cancelButton.addSelectionListener(object: SelectionListener {
      override fun widgetSelected(evt: SelectionEvent) { self.visible = false }
      override fun widgetDefaultSelected(evt: SelectionEvent) { self.close() }
    })
    val okButton = Button(okCancelComposite, SWT.RIGHT)
    okButton.text = "&OK"
    okButton.addSelectionListener(object: SelectionListener {
      override fun widgetSelected(evt: SelectionEvent) { saveChanges() }
      override fun widgetDefaultSelected(evt: SelectionEvent) { saveChanges() }
    })
  }

  fun open() {
    self.open()
  }

  fun saveChanges() {
    val b = blog
    if (b == null) return
    b.name = name.text
    b.baseURL = baseURL.text
    b.author = author.text
    bus.post(BlogModified(b))
    self.visible = false
  }

  @Subscribe
  fun changedBlog(evt: BlogOpened) {
    this.blog = null // to suppress change events
    name.text = evt.blog.name
    baseURL.text = evt.blog.baseURL
    author.text = evt.blog.author
    this.blog = evt.blog
  }
}

@Singleton
class EditMenuView @Inject constructor(
  val editBlogView: EditBlogView,
) {
  lateinit var self: Menu
  fun build(parent: Menu) {
    val parentMenu = parent
    val editItem = MenuItem(parentMenu, SWT.CASCADE)
    val editMenu = Menu(parentMenu)
    self = editMenu
    editItem.text = "&Edit"
    editItem.menu = editMenu

    val editBlog = MenuItem(editMenu, SWT.PUSH)
    editBlog.text = "Edit &Blog"
    editBlog.addListener(SWT.Selection, { editBlogView.open() })
  }
}

@Singleton
class FileMenuView @Inject constructor(
  val controller: FileMenuController,
  val shell: Shell,
  val injector: com.google.inject.Injector
) {
  lateinit var self: Menu
  fun build(parent: Menu) {
    controller.view = this
    val parentMenu = parent
    val fileItem = MenuItem(parentMenu, SWT.CASCADE)
    val fileMenu = Menu(parentMenu)
    self = fileMenu
    fileItem.text = "&File"
    fileItem.menu = fileMenu

    val newItem = MenuItem(fileMenu, SWT.PUSH)
    newItem.text = "New &Blog"
    newItem.addListener(SWT.Selection, {e -> controller.newBlog()})

    val newPostItem = MenuItem(fileMenu, SWT.PUSH)
    newPostItem.text = "&New Post/Page"
    newPostItem.addListener(SWT.Selection, {e ->
      val newPost = injector.getInstance(NewPostPopup::class.java)
      newPost.show()
    })
    newPostItem.accelerator = ctrl('n')

    val openItem = MenuItem(fileMenu, SWT.PUSH)
    openItem.text = "&Open"
    openItem.addListener(SWT.Selection, {e -> controller.openBlog()})
    openItem.accelerator = ctrl('o')

    val renderItem = MenuItem(fileMenu, SWT.PUSH)
    renderItem.text = "&Render"
    renderItem.addListener(SWT.Selection, {e -> controller.renderBlog()})
    renderItem.accelerator = ctrl('r')

    val saveItem = MenuItem(fileMenu, SWT.PUSH)
    saveItem.text = "&Save"
    saveItem.addListener(SWT.Selection, {e -> controller.saveBlog()})
    saveItem.accelerator = ctrl('s')

    val addFileItem = MenuItem(fileMenu, SWT.PUSH)
    addFileItem.text = "A&dd File"
    addFileItem.addListener(SWT.Selection, {e -> controller.addFile()})
    addFileItem.accelerator = ctrl('d')

    val quitItem = MenuItem(fileMenu, SWT.PUSH)
    quitItem.text = "&Quit"
    quitItem.addListener(SWT.Selection, {e -> controller.quit()})
    quitItem.accelerator = ctrl('q')
  }

  fun getRenderPath(): String? {
    val fod = DirectoryDialog(shell, SWT.OPEN)
    val path = fod.open()
    if (path == null) return null
    if (Files.list(Paths.get(path)).findAny().isPresent()) {
      val warning = Shell(shell, SWT.DIALOG_TRIM.or(SWT.APPLICATION_MODAL))
      warning.layout = GridLayout(3, false)
      Label(warning, SWT.NONE).text = "This directory isn't empty. Delete everything in it first?"
    }
    return path
  }

  fun getSavePath(): String? {
    val fod = FileDialog(shell, SWT.SAVE)
    fod.setFilterExtensions(arrayOf("*.pblog"))
    return fod.open()
  }

  fun getOpenPath(): String? {
    val fod = FileDialog(shell, SWT.OPEN)
    fod.setFilterExtensions(arrayOf("*.pblog"))
    return fod.open()
  }

  fun openFile(): String? {
    return FileDialog(shell, SWT.OPEN).open()
  }
}

@Singleton
class FileMenuController @Inject constructor(
  val ctx: Context,
  val errors: ErrorDialog,
  val persist: Persist,
  val newPostPopup: NewPostPopup,
  val bus: EventBus,
) {
  lateinit var view: FileMenuView
  fun saveBlog() {
    var path = ctx.blogPath
    val blog = ctx.blog
    if (path == null || blog == null) return
    bus.post(BeforeSave())
    persist.save(blog, path)
  }

  fun newBlog() {
    // TODO check if there's an open blog already, prompt to save
    val path = view.getSavePath()
    if (path != null) ctx.openBlog(defaultBlog(), path)
  }

  fun openBlog() {
    // TODO check if there's an open blog already, prompt to save
    val path = view.getSavePath()
    if (path == null) return;
    var blog: Blog? = null
    try {
      blog = persist.load(path)
    } catch (e: BlogLoadException) {
      errors.show(e.message ?: "Unknown error")
      return
    }
    ctx.openBlog(blog, path)
  }

  fun renderBlog() {
    val path = view.getRenderPath()
    val blog = ctx.blog
    if (path == null || blog == null) return
    Renderer(blog).renderVisitor(FilesystemVisitor(path))
  }

  fun newPost() {
    newPostPopup.show()
  }

  fun quit() {
    ctx.eventBus.post(PleaseQuit())
  }

  fun addFile() {
    val blog = ctx.blog
    if (blog == null) return
    val path = view.openFile()
    if (path == null) return
    var name = FilenameUtils.getName(path)
    if (blog.resource(name) != null) {
      val baseName = FilenameUtils.getBaseName(name)
      var ext = FilenameUtils.getExtension(name)
      if (ext.length > 0) ext = ".$ext"
      for (i in 1..50) {
        name = "$baseName($i)$ext"
        if (blog.resource(name) == null) break
      }
      if (blog.resource(name) != null) {
        name = "$baseName-${java.util.UUID.randomUUID()}$ext"
      }
    }
    val file = StaticFile()
    file.path = name
    file.data = Files.readAllBytes(Paths.get(path))
    blog.staticFiles.add(file)
    ctx.eventBus.post(FileAdded(file))
  }
}

@Singleton
class MainMenu @Inject constructor(
  val shell: Shell,
  val files: FileMenuView,
  val edit: EditMenuView,
) {
  init {
    val menu = Menu(shell, SWT.BAR)
    shell.menuBar = menu
    files.build(menu)
    edit.build(menu)
  }
}

@Singleton
class MainEditView @Inject constructor(
    val editView: EditView,
    val editTextFile: EditTextFileView,
    val preview: Preview,
): View<SashForm>() {
  lateinit var editStack: StackLayout
  lateinit var editStackComposite: Composite
  var lastPost: Post? = null

  override fun build() {
    self = SashForm(parent, SWT.HORIZONTAL)
    self.layoutData = GridData(SWT.FILL, SWT.FILL, true, true)
    editStackComposite = Composite(self, SWT.FILL)
    editStack = StackLayout()
    editView.parent = editStackComposite
    editTextFile.parent = editStackComposite
    editStackComposite.layout = editStack
    editStack.topControl = editView.self
    preview.parent = self
    self.setWeights(1, 1)
  }

  @Subscribe
  fun fileOpened(f: FileOpened) {
    val e = f.file
    if (e is Post) {
      lastPost = e
      editStack.topControl = editView.self
    } else {
      // TODO non-text files
      editStack.topControl = editTextFile.self
    }
    editStackComposite.layout()
  }
}

@Singleton
class MainGui @Inject constructor(
    val ctx: Context,
    val shell: Shell,
    val display: Display,
    val mainMenu: MainMenu,
    val fileTree: BlogTreeView,
    val editView: MainEditView,
    val persist: Persist,
  ) : ShellAdapter() {
  init {
    shell.text = "PotatoBlog"
    val grid = GridLayout(1, false)
    shell.layout = grid
    val sash = SashForm(shell, SWT.HORIZONTAL)
    sash.layoutData = GridData(SWT.FILL, SWT.FILL, true, true)
    fileTree.parent = sash
    editView.parent = sash
    sash.setWeights(1, 8)
  }

  fun run(args: Array<String>) {
    shell.open()
    if (args.size == 1) {
      val blog = persist.load(args[0])
      ctx.openBlog(blog, args[0])
    }

    while (!shell.isDisposed()) {
      if (!display.readAndDispatch()) {
        display.sleep()
      }
    }
    ctx.eventBus.post(ShuttingDown())
    display.dispose()
  }

  @Subscribe
  fun pleaseQuit(p: PleaseQuit) {
    shell.close()
  }

  override fun shellClosed(e: ShellEvent) {
    // TODO "do you want to save before you quit?" dialog
  }
}
