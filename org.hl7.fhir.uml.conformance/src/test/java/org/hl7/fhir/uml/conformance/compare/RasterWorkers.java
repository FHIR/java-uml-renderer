/*
 * MIT License
 *
 * Copyright (c) 2026 java-uml-renderer contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package org.hl7.fhir.uml.conformance.compare;

import java.awt.image.DataBufferInt;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.hl7.fhir.uml.conformance.svg.SvgModel;

/** One suite's bounded pool of killable Batik JVMs. A worker handles one SVG at a time. */
final class RasterWorkers implements AutoCloseable {
  private final ConcurrentLinkedQueue<Worker> idle = new ConcurrentLinkedQueue<>();
  private final ScheduledThreadPoolExecutor watchdog = new ScheduledThreadPoolExecutor(1);
  private final Semaphore slots;
  private final Duration timeout;
  private final List<String> command;
  private final Map<String, String> environment;

  RasterWorkers(int threads) {
    this(Math.min(threads, 8), Duration.ofSeconds(Raster.SECONDS_PER_IMAGE), javaCommand(RasterWorkers.class));
  }

  RasterWorkers(int threads, Duration timeout, List<String> command) {
    this(threads, timeout, command, Map.of());
  }

  /** As above, with variables added to the worker's inherited environment (tests: {@code _JAVA_OPTIONS}). */
  RasterWorkers(int threads, Duration timeout, List<String> command, Map<String, String> environment) {
    slots = new Semaphore(threads, true);
    this.timeout = timeout;
    this.command = command;
    this.environment = Map.copyOf(environment);
    watchdog.setRemoveOnCancelPolicy(true);
  }

  /**
   * The worker JVM's command. It names the {@code en-US} locale, the documented raster host's (decision 1422): with a
   * Turkish default locale Batik and AWT drew italic Arial labels differently, which moved ten corpus T3 scores by up
   * to 0.0005 with both SVGs byte-identical. These options override {@code JAVA_TOOL_OPTIONS} but not
   * {@code _JAVA_OPTIONS}, which HotSpot applies after the command line, so {@link #main} pins the locale again
   * ({@link #pinLocale}) before AWT or Batik starts.
   */
  static List<String> javaCommand(Class<?> main) {
    String cp = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
    return List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Xmx256m",
        "-Djava.awt.headless=true", "-Duser.language=en", "-Duser.country=US", "-Duser.variant=", "-Duser.script=",
        "-cp", cp, main.getName());
  }

  static final class Timeout extends IOException {
    Timeout(Duration timeout) {
      super("rasterisation timed out after " + timeout.toMillis() + " ms");
    }
  }

  Raster.Canvas measure(Path svg, SvgModel model, double scale) throws IOException {
    try {
      slots.acquire();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IOException("interrupted while waiting for a raster worker", e);
    }
    Worker worker = null;
    try {
      worker = idle.poll();
      if (worker == null) {
        ProcessBuilder launch = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT);
        launch.environment().putAll(environment);
        worker = new Worker(launch.start());
      }
      Raster.Canvas raster = request(worker, svg, Math.max(1, model.width * scale), Math.max(1, model.height * scale));
      idle.add(worker);
      worker = null;
      return raster;
    } catch (RenderError e) {
      // The subprocess reported a normal Batik error and its protocol remains in sync.
      idle.add(worker);
      worker = null;
      throw e;
    } finally {
      if (worker != null) {
        worker.stop();
      }
      slots.release();
    }
  }

  private Raster.Canvas request(Worker worker, Path svg, double width, double height) throws IOException {
    AtomicBoolean finished = new AtomicBoolean();
    var deadline = watchdog.schedule(() -> {
      if (finished.compareAndSet(false, true)) {
        worker.process.destroyForcibly();
      }
    }, timeout.toNanos(), TimeUnit.NANOSECONDS);
    try {
      worker.in.writeUTF(svg.toAbsolutePath().toString());
      worker.in.writeFloat((float) width);
      worker.in.writeFloat((float) height);
      worker.in.flush();
      return readRaster(worker.out);
    } finally {
      boolean completed = finished.compareAndSet(false, true);
      deadline.cancel(false);
      if (!completed) {
        throw new Timeout(timeout);
      }
    }
  }

  @Override
  public void close() {
    // All callers join before closing the pool.
    for (Worker worker : idle) {
      worker.stop();
    }
    idle.clear();
    watchdog.shutdown();
  }

  private static final class Worker {
    final Process process;
    final DataOutputStream in;
    final DataInputStream out;

    Worker(Process process) {
      this.process = process;
      this.in = new DataOutputStream(new BufferedOutputStream(process.getOutputStream()));
      this.out = new DataInputStream(new BufferedInputStream(process.getInputStream()));
    }

    void stop() {
      process.destroyForcibly().onExit().join();
      try {
        in.close();
      } catch (IOException ignored) {
        // The subprocess is already gone.
      }
      try {
        out.close();
      } catch (IOException ignored) {
        // The subprocess is already gone.
      }
    }
  }

  private static final class RenderError extends IOException {
    RenderError(String message) {
      super(message);
    }
  }

  private static Raster.Canvas readRaster(DataInputStream in) throws IOException {
    if (!in.readBoolean()) {
      throw new RenderError(in.readUTF());
    }
    int width = in.readInt();
    int height = in.readInt();
    int background = in.readInt();
    if (width < 1 || width > Raster.MAX_SIDE || height < 1 || height > Raster.MAX_SIDE) {
      throw new IOException("unexpected raster size " + width + " x " + height);
    }
    Raster.Canvas image = new Raster.Canvas(width, height, background);
    int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    byte[] bytes = new byte[pixels.length * Integer.BYTES];
    in.readFully(bytes);
    ByteBuffer.wrap(bytes).asIntBuffer().get(pixels);
    return image;
  }

  // Worker protocol: request path and pixel size, then success and RGB bytes or an error string.
  /**
   * Pins the worker's locale to {@code en-US} in every category and in the {@code user.*} properties the JDK's font
   * configuration reads when AWT starts, whatever options the JVM was given (decision 1422). Must run before the
   * first AWT or Batik class is used.
   */
  static void pinLocale() {
    for (String category : List.of("", ".format", ".display")) {
      System.setProperty("user.language" + category, "en");
      System.setProperty("user.country" + category, "US");
      System.setProperty("user.variant" + category, "");
      System.setProperty("user.script" + category, "");
    }
    Locale.setDefault(Locale.US);
    Locale.setDefault(Locale.Category.FORMAT, Locale.US);
    Locale.setDefault(Locale.Category.DISPLAY, Locale.US);
  }

  public static void main(String[] args) throws IOException {
    pinLocale();
    var in = new DataInputStream(new BufferedInputStream(System.in));
    var out = new DataOutputStream(new BufferedOutputStream(System.out));
    System.setOut(System.err);
    while (true) {
      Path path;
      try {
        path = Path.of(in.readUTF());
      } catch (EOFException end) {
        return;
      }
      float width = in.readFloat();
      float height = in.readFloat();
      Raster.Canvas image = null;
      String error = "";
      try {
        image = Raster.transcode(path, width, height, true);
      } catch (IOException | RuntimeException e) {
        error = e.getMessage() == null ? e.toString() : e.getMessage();
      }
      out.writeBoolean(image != null);
      if (image == null) {
        out.writeUTF(error.substring(0, Math.min(4000, error.length())));
      } else {
        out.writeInt(image.getWidth());
        out.writeInt(image.getHeight());
        out.writeInt(image.background);
        int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        byte[] bytes = new byte[pixels.length * Integer.BYTES];
        ByteBuffer.wrap(bytes).asIntBuffer().put(pixels);
        out.write(bytes);
      }
      out.flush();
    }
  }
}
