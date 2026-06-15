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
    newItem.accelerator = ctrl('o')

    val renderItem = MenuItem(fileMenu, SWT.PUSH)
    renderItem.text = "&Render"
    renderItem.addListener(SWT.Selection, {e -> controller.renderBlog()})
    newItem.accelerator = ctrl('s')

    val saveItem = MenuItem(fileMenu, SWT.PUSH)
    saveItem.text = "&Save"
    saveItem.addListener(SWT.Selection, {e -> controller.saveBlog()})
    newItem.accelerator = ctrl('s')

    val quitItem = MenuItem(fileMenu, SWT.PUSH)
    quitItem.text = "&Quit"
    quitItem.addListener(SWT.Selection, {e -> controller.quit()})
    newItem.accelerator = ctrl('q')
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
}

@Singleton
class MainMenu @Inject constructor(
  val shell: Shell,
  val files: FileMenuView,
) {
  init {
    val menu = Menu(shell, SWT.BAR)
    shell.menuBar = menu
    files.build(menu)
  }
}

@Singleton
class MainGui @Inject constructor(
    val ctx: Context,
    val shell: Shell,
    val display: Display,
    val mainMenu: MainMenu,
    val fileTree: BlogTreeView,
    val editView: EditView,
    val preview: Preview,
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
    preview.parent = sash
    sash.setWeights(1, 4, 4)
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
