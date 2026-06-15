package potatoblog

import java.time.*
import java.io.*
import java.nio.charset.*
import java.nio.ByteBuffer
import java.net.URLConnection
import org.apache.commons.io.IOUtils
import com.fasterxml.jackson.annotation.JsonIgnore
import org.reflections.*
import org.reflections.scanners.Scanners.*

class BlogLoadException (msg: String): Exception(msg)

fun defaultBlog(): Blog {
  val blog = Blog()
  val firstPost = Post()
  firstPost.status = PostStatus.PUBLISHED
  firstPost.path = "/posts/first.html"
  firstPost.author = blog.author
  blog.posts.add(firstPost)
  val aboutMe = Post()
  aboutMe.type = PostType.PAGE
  aboutMe.title = "About Me!"
  aboutMe.path = "/about.html"
  aboutMe.body = "I'm a person with a blog!"
  aboutMe.status = PostStatus.PUBLISHED
  blog.posts.add(aboutMe)
  return blog
}

fun defaultTheme(): Theme {
  val prefix = "potatoblog/defaultTheme/"
  val theme = Theme()
  theme.name = "Default Theme"
  // This should be built into Java. Alas.
  val reflections = org.reflections.Reflections(org.reflections.util.ConfigurationBuilder()
    .forPackage("potatoblog")
    .addScanners(org.reflections.scanners.Scanners.Resources)
    .addClassLoaders(Blog::class.java.classLoader))
  // These filenames are full resource paths
  val filenames = reflections.getAll(org.reflections.scanners.Scanners.Resources)
  for (filename in filenames) {
    if (filename.indexOf(prefix) < 0) {
      continue
    }
    // The files are stored at potatoblog/defaultTheme/whatever
    // I need to strip off the first two path components
    val name = filename.substring(prefix.length, filename.length)
    val file = StaticFile()
    file.path = name

    // Guava needs the resource path relative to the directory containing the class I give it.
    // This is, needless to say, annoying.
    val resourceName = "defaultTheme/" + name
    val uri = com.google.common.io.Resources.getResource(Blog::class.java, resourceName)
    file.data = com.google.common.io.Resources.toByteArray(uri)
    theme.files.add(file)
  }
  return theme
}

class Blog {
  var name = "My Blog"
  var baseURL = "https://my-blog.invalid"
  var author = "My Own Self"
  var staticFiles = java.util.ArrayList<StaticFile>()
  @JsonIgnore var theme = defaultTheme()
  var posts = java.util.ArrayList<Post>()

  fun resource(name: String): StaticFile? {
    return null;
  }
}

enum class PostType {
  PAGE,
  BLOGPOST,
}

enum class BodyType {
  MARKDOWN,
  HTML,
}

enum class PostStatus {
  PUBLISHED,
  DRAFT
}

fun now(): ZonedDateTime = ZonedDateTime.ofInstant(
  Clock.systemDefaultZone().instant(),
  Clock.systemDefaultZone().zone)

interface BlogFile {
  var path: String
  val mimeType: String
  var body: String
  val canEditAsText: Boolean
  var unsavedBody: String?
}

class Post: BlogFile {
  var type = PostType.BLOGPOST
  var status = PostStatus.DRAFT
  var title = "A Very Good Post"
  override var path = ""
  var publishDate = now()
  var bodyType = BodyType.MARKDOWN

  var overrideAuthor: String? = null
  @JsonIgnore
  var author: String? = null

  @JsonIgnore
  override var body = "This is my post, and I am proud of it"
  @JsonIgnore
  override var unsavedBody: String? = null

  override val canEditAsText = true

  override val mimeType: String
    get() {
      return when (bodyType) {
        BodyType.MARKDOWN -> "text/markdown"
        BodyType.HTML -> "text/html"
      }
    }
  @JsonIgnore
  var bodyHTML: String = ""
  val date: String
    @JsonIgnore
    get() {
      return publishDate.format(java.time.format.DateTimeFormatter.ofLocalizedDate(
        java.time.format.FormatStyle.LONG))
    }
}

enum class FileUsage {
  PUBLISH,
  TEMPLATE,
}

class StaticFile: BlogFile {
  var usage = FileUsage.PUBLISH
  override var path = "static/newfile"
  override val mimeType: String
    @JsonIgnore get() {
      return URLConnection.guessContentTypeFromName(path) ?: "application/octet-stream"
    }
  @JsonIgnore
  var data = ByteArray(0)

  val shouldCopy: Boolean
    get() { return usage == FileUsage.PUBLISH }

  var _canEditAsText: Boolean? = null
  override val canEditAsText: Boolean
    @JsonIgnore
    get() {
      // I want to memoize this
      val c = _canEditAsText
      if (c != null) {
        return c
      }
      try {
        val b = body
        _canEditAsText = true
      } catch (e: CharacterCodingException) {
        _canEditAsText = false
      }
      return _canEditAsText as Boolean
    }

  override var body: String
    @JsonIgnore
    get() {
      return StandardCharsets.UTF_8.decode(ByteBuffer.wrap(data)).toString()
    }
    @JsonIgnore
    set(v) {
      data = StandardCharsets.UTF_8.encode(v).array()
    }
  @JsonIgnore
  override var unsavedBody: String? = null
}

class Theme {
  var name = "Custom theme"
  var files = java.util.ArrayList<StaticFile>()
}

fun pathParent(p: String): String {
  val s = p.lastIndexOf("/")
  if (s <= 0) {
    return ""
  }
  return p.subSequence(0, s).toString()
}

fun basename(p: String): String {
  val s = p.lastIndexOf("/")
  if (s < 0) {
    return p
  }
  return p.subSequence(s + 1, p.length).toString()
}

fun bareFileName(p: String): String {
  var s = p.lastIndexOf("/")
  if (s < 0) {
    s = -1
  }
  var p2 = p.subSequence(s + 1, p.length)
  s = p2.lastIndexOf(".")
  if (s > 0) {
    p2 = p2.substring(0, s)
  }
  return p2.toString()
}
