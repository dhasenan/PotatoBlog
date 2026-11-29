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

class BlogTreeView @Inject constructor(val bus: EventBus): View<Tree>() {
  val pathToItem = mutableMapOf<String, TreeItem>()
  var blog: Blog? = null
  lateinit var blogItem: TreeItem
  lateinit var themeItem: TreeItem

  override fun build() {
    val c = Composite(parent as Composite, 0)
    c.layout = GridLayout(1, false)
    val header = Label(c, SWT.HORIZONTAL)
    header.text = "Blog!"
    header.pack()
    self = Tree(c, SWT.MULTI.or(SWT.BORDER))
    self.layoutData = GridData(GridData.FILL_HORIZONTAL.or(GridData.FILL_VERTICAL))
    self.clearAll(true)
    blogItem = TreeItem(self, 0)
    blogItem.text = "Blog"
    blogItem.expanded = true
    themeItem = TreeItem(self, 0)
    themeItem.text = "Theme"
    themeItem.expanded = true
    self.addMouseListener(object: MouseListener {
      override fun mouseDoubleClick(evt: MouseEvent) {
        activate(evt)
      }
      override fun mouseDown(evt: MouseEvent) {}
      override fun mouseUp(evt: MouseEvent) {}
    })
  }

  fun treeItemFromPoint(x: Int, y: Int, list: Array<TreeItem>): TreeItem? {
    for (ti in list) {
      if (ti.bounds.contains(x, y)) {
        return ti
      }
      val child = treeItemFromPoint(x, y, ti.items)
      if (child != null) return child
    }
    return null
  }

  fun activate(evt: MouseEvent) {
    val ti = treeItemFromPoint(evt.x, evt.y, self.items)
    if (ti == null) {
      return
    }
    val data = ti.data
    if (data is BlogFile) {
      bus.post(FileOpened(data))
    }
  }

  fun item(path: String, root: TreeItem): TreeItem {
    if (pathToItem.containsKey(path)) {
      return pathToItem[path]!!
    }
    if (path.length == 0) {
      return root
    }
    val p = pathParent(path)
    if (p == path && p.length > 0) {
      // root level item
      val ti = TreeItem(root, 0)
      ti.expanded = true
      ti.text = basename(p)
      pathToItem[p] = ti
      return root
    }
    val parent = item(p, root)
    val ti = TreeItem(parent, 0)
    ti.expanded = true
    ti.text = basename(path)
    pathToItem[path] = ti
    return ti
  }

  @Subscribe
  fun changedBlog(e: ChangedBlog) {
    blog = e.blog
    blogItem.clearAll(true)
    themeItem.clearAll(true)
    // TODO sorting
    for (post in e.blog.posts) {
      item(post.path, blogItem).data = post
    }
    for (staticFile in e.blog.staticFiles) {
      item(staticFile.path, blogItem).data = staticFile
    }
    for (staticFile in e.blog.theme.files) {
      item(staticFile.path, themeItem).data = staticFile
    }
  }

  @Subscribe
  fun fileAdded(e: FileAdded) {
    val b = blog
    if (b == null) return
    var root = blogItem
    if (e.file in b.theme.files) {
      root = themeItem
    }
    item(e.file.path, root).data = e.file
  }

  fun remove(it: TreeItem) {
    var parent = it.parentItem
    if (parent != null) {
      parent.clear(parent.indexOf(it), true)
      if (parent.itemCount == 0) {
        remove(parent)
      }
    } else {
      self.clear(self.indexOf(it), true)
    }
  }

  @Subscribe
  fun fileRemoved(e: FileRemoved) {
    if (e.file.path in pathToItem) {
      val it = pathToItem[e.file.path]
      // TODO
    }
  }

  @Subscribe
  fun fileRenamed(e: FileRenamed) {
    // TODO
  }
}
