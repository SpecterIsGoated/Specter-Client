package com.jfant.specter.web;

import com.jfant.specter.SpecterClientAddon;
import com.jfant.specter.core.SpecterCore;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Vector;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.cef.CefApp;
import org.cef.CefClient;
import org.cef.CefSettings;
import org.cef.SystemBootstrap;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.callback.CefBeforeDownloadCallback;
import org.cef.callback.CefContextMenuParams;
import org.cef.callback.CefDownloadItem;
import org.cef.callback.CefFileDialogCallback;
import org.cef.callback.CefJSDialogCallback;
import org.cef.callback.CefMenuModel;
import org.cef.handler.CefContextMenuHandlerAdapter;
import org.cef.handler.CefDialogHandler;
import org.cef.handler.CefDisplayHandlerAdapter;
import org.cef.handler.CefDownloadHandlerAdapter;
import org.cef.handler.CefJSDialogHandler;
import org.cef.handler.CefJSDialogHandlerAdapter;
import org.cef.handler.CefLifeSpanHandlerAdapter;
import org.cef.handler.CefLoadHandlerAdapter;
import org.cef.misc.BoolRef;
import org.jetbrains.annotations.Nullable;

/**
 * Chromium for Web Browse. The browser itself (about 170 MB) is not in the Specter jar: the first time Web Browse is
 * turned on it is downloaded once from Maven Central (the official JCEF build published by jcefmaven), checked
 * against a fixed SHA-256, unpacked to %LOCALAPPDATA%\Specter\web and started. Chromium can only be started once per
 * game session, so it stays running (idle) until the game closes; pages are opened and closed as the module toggles.
 */
public final class WebEngine {
   public enum Stage {
      IDLE,
      DOWNLOADING,
      UNPACKING,
      STARTING,
      READY,
      FAILED
   }

   private static final String VERSION = "152.0.6";
   private static final String TAG = "jcef-17e805a+cef-152.0.6+g708dc14+chromium-152.0.7977.83";
   private static final String SHA256 = "0dc2ce28766d267f551398e24af7a9bec244b888e651bd97a14ac2d128550875";
   private static final long SIZE = 171_200_308L;
   private static final String[] MIRRORS = {
      "https://repo1.maven.org/maven2/me/friwi/jcef-natives-windows-amd64/{tag}/jcef-natives-windows-amd64-{tag}.jar",
      "https://github.com/jcefmaven/jcefmaven/releases/download/" + VERSION + "/jcef-natives-windows-amd64-{tag}.jar"
   };
   private static final String MARKER = "specter-web-install.txt";

   private static volatile Stage stage = Stage.IDLE;
   private static volatile float progress;
   private static volatile String problem = "";
   private static volatile CefApp app;
   private static volatile CefClient client;
   private static final java.util.List<WebView> pages = new java.util.concurrent.CopyOnWriteArrayList<>();

   private WebEngine() {
   }

   /** Web Browse uses the 64-bit Windows build of Chromium. */
   public static boolean supported() {
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
      return os.startsWith("windows") && (arch.equals("amd64") || arch.equals("x86_64"));
   }

   public static Stage stage() {
      return stage;
   }

   /** Download progress 0..1 while {@link Stage#DOWNLOADING}. */
   public static float progress() {
      return progress;
   }

   public static String problem() {
      return problem;
   }

   public static boolean ready() {
      return stage == Stage.READY;
   }

   /** True once the browser files are on disk (no download needed). */
   public static boolean installed() {
      return isInstalled(installDir());
   }

   /** Starts the download/start-up in the background (does nothing if it is running or done). */
   public static synchronized void start() {
      if (stage != Stage.IDLE && stage != Stage.FAILED) return;
      if (!supported()) {
         fail("Web Browse needs 64-bit Windows", null);
         return;
      }
      if (app != null) {
         stage = Stage.READY;
         return;
      }
      stage = installed() ? Stage.STARTING : Stage.DOWNLOADING;
      progress = 0.0F;
      problem = "";
      Thread t = new Thread(WebEngine::setUp, "Specter-Web-Setup");
      t.setDaemon(true);
      t.start();
   }

   private static void setUp() {
      try {
         File dir = installDir();
         if (!isInstalled(dir)) install(dir);
         stage = Stage.STARTING;
         boot(dir);
         stage = Stage.READY;
         SpecterClientAddon.LOG.info("Web Browse: Chromium {} ready", VERSION);
      } catch (Throwable e) {
         fail(reason(e), e);
      }
   }

   private static void fail(String why, @Nullable Throwable e) {
      problem = why;
      stage = Stage.FAILED;
      if (e != null) SpecterClientAddon.LOG.warn("Web Browse: {}", why, e);
      else SpecterClientAddon.LOG.warn("Web Browse: {}", why);
   }

   private static String reason(Throwable e) {
      if (e instanceof UnsatisfiedLinkError) return "Chromium didn't load (" + e.getMessage() + ")";
      if (e instanceof IOException) return e.getMessage() == null ? e.toString() : e.getMessage();
      return e.toString();
   }

   static File installDir() {
      String local = System.getenv("LOCALAPPDATA");
      File base = local != null && !local.isBlank() ? new File(local) : new File(System.getProperty("user.home"), "AppData/Local");
      return new File(base, "Specter/web/chromium-" + VERSION);
   }

   private static boolean isInstalled(File dir) {
      try {
         Path marker = dir.toPath().resolve(MARKER);
         return Files.isRegularFile(marker) && Files.readString(marker).strip().equals(TAG)
            && new File(dir, "libcef.dll").isFile() && new File(dir, "jcef.dll").isFile() && new File(dir, "jcef_helper.exe").isFile();
      } catch (IOException e) {
         return false;
      }
   }

   // ---- install ----

   private static void install(File dir) throws IOException {
      Path root = dir.toPath();
      deleteTree(root);
      Files.createDirectories(root);
      Path download = root.resolveSibling("chromium-" + VERSION + ".download");
      stage = Stage.DOWNLOADING;
      download(download);
      stage = Stage.UNPACKING;
      try (ZipFile zip = new ZipFile(download.toFile())) {
         ZipEntry tarball = zip.stream().filter(e -> e.getName().endsWith(".tar.gz")).findFirst()
            .orElseThrow(() -> new IOException("the browser download has no files in it"));
         try (InputStream in = new GZIPInputStream(new BufferedInputStream(zip.getInputStream(tarball), 1 << 16), 1 << 16)) {
            Tar.extract(in, root);
         }
      }
      Files.writeString(root.resolve(MARKER), TAG, StandardCharsets.UTF_8);
      Files.deleteIfExists(download);
   }

   private static void download(Path to) throws IOException {
      HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build();
      String tag = TAG.replace("+", "%2B");
      IOException last = null;
      for (String mirror : MIRRORS) {
         String url = mirror.replace("{tag}", tag);
         try {
            fetch(http, url, to);
            return;
         } catch (IOException e) {
            last = e;
            SpecterClientAddon.LOG.warn("Web Browse: download from {} failed: {}", url, e.toString());
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("download interrupted");
         }
      }
      throw new IOException("Couldn't download the browser: " + (last == null ? "no mirror" : last.getMessage()));
   }

   private static void fetch(HttpClient http, String url, Path to) throws IOException, InterruptedException {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "Specter-Client").GET().build();
      HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
      if (response.statusCode() != 200) {
         response.body().close();
         throw new IOException("server answered " + response.statusCode());
      }
      long total = response.headers().firstValueAsLong("content-length").orElse(SIZE);
      MessageDigest sha;
      try {
         sha = MessageDigest.getInstance("SHA-256");
      } catch (NoSuchAlgorithmException e) {
         throw new IOException(e);
      }
      long done = 0L;
      try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(to)) {
         byte[] buf = new byte[1 << 16];
         int n;
         while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            sha.update(buf, 0, n);
            done += n;
            progress = Math.min(1.0F, (float)done / Math.max(1L, total));
         }
      }
      String got = HexFormat.of().formatHex(sha.digest());
      if (!got.equals(SHA256)) {
         Files.deleteIfExists(to);
         throw new IOException("the browser download was damaged (checksum mismatch)");
      }
   }

   private static void deleteTree(Path root) throws IOException {
      if (!Files.exists(root)) return;
      try (Stream<Path> walk = Files.walk(root)) {
         for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
      }
   }

   // ---- start ----

   private static void boot(File dir) throws IOException {
      // load the native libraries ourselves, from the install folder; JCEF's own loader then has nothing left to do
      SystemBootstrap.setLoader(name -> {
      });
      try {
         System.loadLibrary("jawt");
      } catch (Throwable e) {
         SpecterClientAddon.LOG.warn("Web Browse: jawt not loaded ({})", e.toString());
      }
      System.load(new File(dir, "chrome_elf.dll").getAbsolutePath());
      System.load(new File(dir, "libcef.dll").getAbsolutePath());
      System.load(new File(dir, "jcef.dll").getAbsolutePath());

      File data = new File(SpecterCore.FOLDER, "web");
      Files.createDirectories(new File(data, "profile").toPath());
      CefSettings settings = new CefSettings();
      settings.windowless_rendering_enabled = true;
      settings.browser_subprocess_path = new File(dir, "jcef_helper.exe").getAbsolutePath();
      settings.resources_dir_path = dir.getAbsolutePath();
      settings.locales_dir_path = new File(dir, "locales").getAbsolutePath();
      // cookies and logins are kept per Minecraft instance, next to Specter's other files
      settings.root_cache_path = data.getAbsolutePath();
      settings.cache_path = new File(data, "profile").getAbsolutePath();
      settings.persist_session_cookies = true;
      settings.log_severity = CefSettings.LogSeverity.LOGSEVERITY_ERROR;
      settings.log_file = new File(data, "chromium.log").getAbsolutePath();
      CefApp cef = CefApp.getInstance(new String[0], settings);
      CefClient c = cef.createClient();
      if (CefApp.getState() == CefApp.CefAppState.INITIALIZATION_FAILED) {
         throw new IOException("Chromium failed to start (see specter/web/chromium.log)");
      }
      handlers(c);
      app = cef;
      client = c;
      Runtime.getRuntime().addShutdownHook(new Thread(() -> {
         try {
            cef.dispose();
         } catch (Throwable ignored) {
         }
      }, "Specter-Web-Shutdown"));
   }

   private static void handlers(CefClient c) {
      // links that open a new window/tab open in the same window instead (there is only one)
      c.addLifeSpanHandler(new CefLifeSpanHandlerAdapter() {
         @Override
         public boolean onBeforePopup(CefBrowser browser, CefFrame frame, String targetUrl, String targetFrameName) {
            if (targetUrl != null && !targetUrl.isBlank() && !targetUrl.startsWith("javascript:")) browser.loadURL(targetUrl);
            return true;
         }
      });
      // Chromium's right-click menu would open as a separate Windows menu: there is none in the game
      c.addContextMenuHandler(new CefContextMenuHandlerAdapter() {
         @Override
         public void onBeforeContextMenu(CefBrowser browser, CefFrame frame, CefContextMenuParams params, CefMenuModel model) {
            model.clear();
         }
      });
      c.addDisplayHandler(new CefDisplayHandlerAdapter() {
         @Override
         public void onAddressChange(CefBrowser browser, CefFrame frame, String url) {
            WebView v = view(browser);
            if (v != null && (frame == null || frame.isMain())) v.url = url == null ? "" : url;
         }

         @Override
         public void onTitleChange(CefBrowser browser, String title) {
            WebView v = view(browser);
            if (v != null) v.title = title == null ? "" : title;
         }
      });
      c.addLoadHandler(new CefLoadHandlerAdapter() {
         @Override
         public void onLoadingStateChange(CefBrowser browser, boolean isLoading, boolean canGoBack, boolean canGoForward) {
            WebView v = view(browser);
            if (v == null) return;
            v.loading = isLoading;
            v.canBack = canGoBack;
            v.canForward = canGoForward;
            v.applyZoom();
         }
      });
      // alert/confirm boxes and "leave this page?" would be separate windows: answer them quietly instead
      c.addJSDialogHandler(new CefJSDialogHandlerAdapter() {
         @Override
         public boolean onJSDialog(CefBrowser browser, String originUrl, CefJSDialogHandler.JSDialogType type, String message, String prompt,
            CefJSDialogCallback callback, BoolRef suppress) {
            suppress.set(true);
            return false;
         }

         @Override
         public boolean onBeforeUnloadDialog(CefBrowser browser, String message, boolean isReload, CefJSDialogCallback callback) {
            callback.Continue(true, "");
            return true;
         }
      });
      // no file pickers (uploads) and no downloads
      c.addDialogHandler(new CefDialogHandler() {
         @Override
         public boolean onFileDialog(CefBrowser browser, CefDialogHandler.FileDialogMode mode, String title, String defaultPath,
            Vector<String> acceptFilters, Vector<String> acceptExtensions, Vector<String> acceptDescriptions, CefFileDialogCallback callback) {
            callback.Cancel();
            return true;
         }
      });
      c.addDownloadHandler(new CefDownloadHandlerAdapter() {
         @Override
         public boolean onBeforeDownload(CefBrowser browser, CefDownloadItem item, String suggestedName, CefBeforeDownloadCallback callback) {
            return true;
         }
      });
   }

   @Nullable
   private static WebView view(CefBrowser browser) {
      for (WebView v : pages) {
         if (v.browser == browser) return v;
      }
      return null;
   }

   /** Opens a page in its own browser (the Web Browse window and the phone's Browser app each have one). Only when {@link #ready()}. */
   public static WebView open(String url, int width, int height, int fps) {
      CefClient c = client;
      if (c == null) throw new IllegalStateException("Chromium is not ready");
      WebView v = new WebView(c, url, width, height, fps);
      pages.add(v);
      return v;
   }

   static void closed(WebView v) {
      pages.remove(v);
   }

   /** What is happening before a page can show, for a status line. */
   public static String status() {
      return switch (stage) {
         case IDLE -> "Starting the browser...";
         case DOWNLOADING -> "Downloading the browser... " + Math.round(progress * 100.0F) + "%";
         case UNPACKING -> "Unpacking the browser...";
         case STARTING -> "Starting the browser...";
         case READY -> "Loading...";
         case FAILED -> "Couldn't start: " + problem;
      };
   }

   /** Minimal tar reader for the browser archive (regular files and folders; GNU long names and pax paths). */
   private static final class Tar {
      private Tar() {
      }

      static void extract(InputStream in, Path root) throws IOException {
         Path base = root.toAbsolutePath().normalize();
         byte[] header = new byte[512];
         String longName = null;
         while (true) {
            if (!readFully(in, header)) return;
            if (allZero(header)) return;
            String name = longName != null ? longName : entryName(header);
            longName = null;
            long size = octal(header, 124, 12);
            char type = (char)header[156];
            if (type == 'L' || type == 'x') {
               byte[] data = readBytes(in, size);
               skipPadding(in, size);
               if (type == 'L') {
                  longName = cString(data, 0, data.length);
               } else {
                  longName = paxPath(data);
               }
               continue;
            }
            Path out = base.resolve(name).normalize();
            boolean inside = out.startsWith(base) && !out.equals(base);
            if (type == '5') {
               if (inside) Files.createDirectories(out);
               skip(in, size);
               skipPadding(in, size);
            } else if ((type == '0' || type == 0) && inside) {
               Files.createDirectories(out.getParent());
               copy(in, out, size);
               skipPadding(in, size);
            } else {
               skip(in, size);
               skipPadding(in, size);
            }
         }
      }

      private static String entryName(byte[] h) {
         String name = cString(h, 0, 100);
         boolean ustar = h[257] == 'u' && h[258] == 's' && h[259] == 't' && h[260] == 'a' && h[261] == 'r';
         if (ustar) {
            String prefix = cString(h, 345, 155);
            if (!prefix.isEmpty()) name = prefix + "/" + name;
         }
         return name;
      }

      @Nullable
      private static String paxPath(byte[] data) {
         String text = new String(data, StandardCharsets.UTF_8);
         for (String line : text.split("\n")) {
            int space = line.indexOf(' ');
            if (space < 0) continue;
            String record = line.substring(space + 1);
            if (record.startsWith("path=")) return record.substring(5);
         }
         return null;
      }

      private static String cString(byte[] b, int off, int len) {
         int end = off;
         while (end < off + len && b[end] != 0) end++;
         return new String(b, off, end - off, StandardCharsets.UTF_8);
      }

      private static long octal(byte[] b, int off, int len) throws IOException {
         long v = 0L;
         for (int i = off; i < off + len; i++) {
            byte c = b[i];
            if (c == 0 || c == ' ') {
               if (v != 0L) break;
               continue;
            }
            if (c < '0' || c > '7') throw new IOException("the browser download is not a valid archive");
            v = v * 8 + (c - '0');
         }
         return v;
      }

      private static boolean allZero(byte[] b) {
         for (byte x : b) if (x != 0) return false;
         return true;
      }

      private static boolean readFully(InputStream in, byte[] b) throws IOException {
         int got = 0;
         while (got < b.length) {
            int n = in.read(b, got, b.length - got);
            if (n < 0) {
               if (got == 0) return false;
               throw new IOException("the browser download ended early");
            }
            got += n;
         }
         return true;
      }

      private static byte[] readBytes(InputStream in, long size) throws IOException {
         if (size > 1 << 20) throw new IOException("the browser download is not a valid archive");
         byte[] b = new byte[(int)size];
         if (size > 0 && !readFully(in, b)) throw new IOException("the browser download ended early");
         return b;
      }

      private static void copy(InputStream in, Path out, long size) throws IOException {
         Path tmp = out.resolveSibling(out.getFileName() + ".part");
         try (OutputStream o = Files.newOutputStream(tmp)) {
            byte[] buf = new byte[1 << 16];
            long left = size;
            while (left > 0) {
               int n = in.read(buf, 0, (int)Math.min(buf.length, left));
               if (n < 0) throw new IOException("the browser download ended early");
               o.write(buf, 0, n);
               left -= n;
            }
         }
         Files.move(tmp, out, StandardCopyOption.REPLACE_EXISTING);
      }

      private static void skip(InputStream in, long size) throws IOException {
         long left = size;
         while (left > 0) {
            long n = in.skip(left);
            if (n <= 0) {
               if (in.read() < 0) throw new IOException("the browser download ended early");
               n = 1;
            }
            left -= n;
         }
      }

      private static void skipPadding(InputStream in, long size) throws IOException {
         long pad = (512 - size % 512) % 512;
         skip(in, pad);
      }
   }
}
