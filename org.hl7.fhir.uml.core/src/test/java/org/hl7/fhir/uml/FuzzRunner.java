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
package org.hl7.fhir.uml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/**
 * Runs inputs through the public API and checks the WP-7.2 invariants on every output: nothing escapes
 * {@link UmlRenderer#render}, the wall-clock time stays within a bound proportional to the layout budget, the output
 * passes {@link FuzzInvariants}, and a repeat render is identical. A failing source is shrunk line by line and saved
 * below {@code target/fuzz/}. Family-agnostic: it knows only the API, so a new family needs no change here.
 *
 * <p>System properties: {@code fuzz.iterations} (per test, default 150), {@code fuzz.seed} (default 20261202),
 * {@code fuzz.threads}, {@code fuzz.budgetMillis} (layout budget, default 2000).
 */
final class FuzzRunner {

  /** The result of one run of one input. */
  record Failure(String id, String key, List<String> violations, String source, String minimized) {
  }

  /** What a run covered. */
  record Report(String name, int iterations, int failures, long maxMillis, String slowest, long totalMillis,
      List<Failure> distinct) {
    String summary() {
      return name + ": " + iterations + " inputs, " + failures + " failing (" + distinct.size() + " distinct), max "
          + maxMillis + " ms" + (slowest.isEmpty() ? "" : " (" + slowest + ")") + ", total " + totalMillis + " ms";
    }
  }

  static int iterations(int dflt) {
    return Integer.getInteger("fuzz.iterations", dflt);
  }

  static long seed() {
    return Long.getLong("fuzz.seed", 20261202L);
  }

  static Duration budget() {
    return Duration.ofMillis(Long.getLong("fuzz.budgetMillis", 2000L));
  }

  /** The limits every fuzz render uses: the defaults with a short layout budget. */
  static Limits limits() {
    return Limits.defaults().withLayoutBudget(budget());
  }

  /** The time one render may take: the budget three times over plus a fixed allowance for parsing and writing. */
  static long boundMillis() {
    return 3 * budget().toMillis() + 3000;
  }

  /** How many first renders produced an image, only errors, or neither (the whole life of this runner). */
  final AtomicInteger withImages = new AtomicInteger();
  final AtomicInteger errorsOnly = new AtomicInteger();
  final AtomicInteger bothImagesAndIssues = new AtomicInteger();

  private final UmlRenderer renderer;
  private final Limits limits;
  private final long bound;

  FuzzRunner() {
    this(limits());
  }

  FuzzRunner(Limits limits) {
    this.limits = limits;
    this.bound = 3 * limits.layoutBudget().toMillis() + 3000;
    // a fixed clock: %date() reads it, and the repeat-render check compares bytes (decision 1346)
    this.renderer = UmlRenderer.builder().limits(limits)
        .clock(java.time.Clock.fixed(java.time.Instant.parse("2026-12-03T12:34:56.789Z"), java.time.ZoneOffset.UTC)).build();
  }

  /** Checks one input once; empty if it is fine. {@code resolver} may be null. */
  List<String> check(String source, String name, IncludeResolver resolver) {
    List<String> v = new ArrayList<>();
    RenderRequest req = RenderRequest.of(source).sourceName(name);
    if (resolver != null) {
      req = req.includeResolver(resolver);
    }
    long t0 = System.nanoTime();
    RenderResult first;
    try {
      first = renderer.render(req);
    } catch (Throwable t) {
      v.add("escaped: " + t);
      return v;
    }
    long ms = (System.nanoTime() - t0) / 1_000_000;
    if (ms > bound) {
      v.add("slow: " + ms + " ms (bound " + bound + " ms)");
    }
    if (!first.images().isEmpty()) {
      withImages.incrementAndGet();
      if (!first.issues().isEmpty()) {
        bothImagesAndIssues.incrementAndGet();
      }
    } else if (first.hasErrors()) {
      errorsOnly.incrementAndGet();
    }
    v.addAll(FuzzInvariants.check(first));
    if (ms < bound / 2 && first.issues().stream().noneMatch(i -> i.message().contains("budget"))) {
      try {
        RenderResult second = renderer.render(req);
        if (!sameResult(first, second)
            && second.issues().stream().noneMatch(i -> i.message().contains("budget"))) {
          v.add("not deterministic on repeat");
        }
      } catch (Throwable t) {
        v.add("escaped on repeat: " + t);
      }
    }
    return v;
  }

  private static boolean sameResult(RenderResult a, RenderResult b) {
    if (!a.issues().equals(b.issues()) || a.images().size() != b.images().size()) {
      return false;
    }
    for (int i = 0; i < a.images().size(); i++) {
      if (!a.images().get(i).name().equals(b.images().get(i).name())
          || !a.images().get(i).svg().equals(b.images().get(i).svg())) {
        return false;
      }
    }
    return true;
  }

  /** A way to make input number {@code i} (with its own random) and the name and resolver to render it with. */
  interface Source {
    /** The source text for this iteration. */
    String make(Random r, int i);

    /** The source name, for resolving includes. */
    default String name(int i) {
      return "fuzz.puml";
    }

    default IncludeResolver resolver(int i) {
      return null;
    }
  }

  /** Runs {@code iterations} inputs in parallel, each seeded from {@code seed + i}. */
  Report run(String name, int iterations, Source src) {
    int threads = Integer.getInteger("fuzz.threads", Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors() / 2)));
    ExecutorService pool = Executors.newFixedThreadPool(threads, rn -> {
      Thread t = new Thread(rn, "fuzz");
      t.setDaemon(true);
      return t;
    });
    Map<Integer, String> inFlight = new ConcurrentHashMap<>();
    AtomicLong maxMs = new AtomicLong();
    AtomicInteger slowest = new AtomicInteger(-1);
    AtomicLong total = new AtomicLong();
    List<Future<Failure>> futures = new ArrayList<>();
    long base = seed();
    int only = Integer.getInteger("fuzz.only", -1);
    for (int i = 0; i < iterations; i++) {
      final int n = i;
      if (only >= 0 && n != only) {
        futures.add(java.util.concurrent.CompletableFuture.completedFuture(null));
        continue;
      }
      futures.add(pool.submit(() -> {
        Random r = new Random(base * 1_000_003L + n);
        String text = src.make(r, n);
        inFlight.put(n, text);
        long t0 = System.nanoTime();
        List<String> v = check(text, src.name(n), src.resolver(n));
        long ms = (System.nanoTime() - t0) / 1_000_000;
        inFlight.remove(n);
        total.addAndGet(ms);
        long prev;
        while ((prev = maxMs.get()) < ms && !maxMs.compareAndSet(prev, ms)) {
          // retry
        }
        if (ms >= maxMs.get()) {
          slowest.set(n);
        }
        if (ms * 4 > budget().toMillis() * 3) {
          saveSlow(name + "-" + n, ms, text);
        }
        if (v.isEmpty()) {
          return null;
        }
        String key = key(v.get(0));
        String min = key.startsWith("slow") || key.startsWith("escaped: java.lang.OutOfMemory") ? null
            : minimize(text, src.name(n), src.resolver(n), key);
        return new Failure(name + "#" + n, key, v, text, min);
      }));
    }
    List<Failure> all = new ArrayList<>();
    for (int i = 0; i < futures.size(); i++) {
      try {
        Failure f = futures.get(i).get(bound * 3 + 20_000, TimeUnit.MILLISECONDS);
        if (f != null) {
          all.add(f);
        }
      } catch (TimeoutException e) {
        dumpThreads(name + "-" + i);
        all.add(new Failure(name + "#" + i, "hang", List.of("hang: no result after " + (bound * 3 + 20_000) + " ms"),
            inFlight.getOrDefault(i, ""), null));
        break;
      } catch (ExecutionException e) {
        all.add(new Failure(name + "#" + i, "harness", List.of("harness error: " + e.getCause()), "", null));
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        break;
      }
    }
    pool.shutdownNow();
    Map<String, Failure> distinct = new LinkedHashMap<>();
    for (Failure f : all) {
      distinct.putIfAbsent(f.key(), f);
    }
    List<Failure> d = new ArrayList<>(distinct.values());
    for (Failure f : d) {
      save(f);
    }
    System.out.println(name + " coverage: " + withImages.get() + " with images (" + bothImagesAndIssues.get()
        + " also with issues), " + errorsOnly.get() + " errors only, "
        + " seed " + base);
    return new Report(name, iterations, all.size(), maxMs.get(), slowest.get() < 0 ? "" : name + "#" + slowest.get(),
        total.get(), d);
  }

  private static void dumpThreads(String id) {
    try {
      Path dir = Path.of("target", "fuzz", "failures");
      Files.createDirectories(dir);
      StringBuilder b = new StringBuilder();
      for (var e : Thread.getAllStackTraces().entrySet()) {
        if (e.getKey().getName().equals("fuzz")) {
          b.append("thread ").append(e.getKey().getId()).append('\n');
          StackTraceElement[] st = e.getValue();
          for (int k = 0; k < Math.min(st.length, 40); k++) {
            b.append("  at ").append(st[k]).append('\n');
          }
        }
      }
      Files.writeString(dir.resolve(id + "-threads.txt"), b.toString());
    } catch (IOException ex) {
      // best effort
    }
  }

  /** A stable key for a violation: its kind, without the variable detail. */
  static String key(String violation) {
    String k = violation.replaceAll("[0-9]+", "N");
    return k.length() > 70 ? k.substring(0, 70) : k;
  }

  /** Delta-debugging over lines: the smallest line subset that still fails with the same key. */
  String minimize(String source, String name, IncludeResolver resolver, String key) {
    List<String> lines = new ArrayList<>(List.of(source.split("\n", -1)));
    Predicate<List<String>> fails = ls -> {
      List<String> v = check(String.join("\n", ls), name, resolver);
      return !v.isEmpty() && v.stream().anyMatch(x -> key(x).equals(key));
    };
    int budget = 120;
    int chunk = Math.max(1, lines.size() / 2);
    while (chunk >= 1 && budget > 0 && lines.size() > 1) {
      boolean reduced = false;
      for (int i = 0; i < lines.size() && budget > 0; i += chunk) {
        List<String> cand = new ArrayList<>(lines.subList(0, i));
        cand.addAll(lines.subList(Math.min(lines.size(), i + chunk), lines.size()));
        budget--;
        if (!cand.isEmpty() && fails.test(cand)) {
          lines = cand;
          reduced = true;
          i -= chunk;
        }
      }
      if (!reduced) {
        chunk /= 2;
      }
    }
    return String.join("\n", lines);
  }

  /** Source text with everything outside printable ASCII escaped, so lone surrogates and NUL survive a file. */
  static String escape(String s) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '\n' || c >= 0x20 && c < 0x7f && c != '\\') {
        b.append(c);
      } else {
        b.append(String.format("\\u%04x", (int) c));
      }
    }
    return b.toString();
  }

  /** An input that took three quarters of the layout budget or more (two renders): kept below target/fuzz/slow. */
  private static void saveSlow(String id, long ms, String text) {
    try {
      Path dir = Path.of("target", "fuzz", "slow");
      Files.createDirectories(dir);
      Files.writeString(dir.resolve(id + ".txt"), "# " + ms + " ms\n" + escape(text), StandardCharsets.UTF_8);
    } catch (IOException e) {
      // a convenience only
    }
  }

  private static void save(Failure f) {
    try {
      Path dir = Path.of("target", "fuzz", "failures");
      Files.createDirectories(dir);
      String file = f.id().replace('#', '-') + ".txt";
      String text = "# " + String.join("\n# ", f.violations().stream().map(FuzzInvariants::clip).toList()) + "\n"
          + "# (chars outside printable ASCII are written as \\uXXXX; a literal backslash as \\u005c)\n"
          + (f.minimized() != null ? "# --- minimized ---\n" + escape(f.minimized()) + "\n# --- original ---\n" : "")
          + escape(f.source());
      Files.writeString(dir.resolve(file), text, StandardCharsets.UTF_8);
    } catch (IOException e) {
      // saving is a convenience; the failure is reported either way
    }
  }

  /** The assertion message for a report: every distinct failure with its shrunk input. */
  static String describe(Report rep) {
    StringBuilder b = new StringBuilder(rep.summary()).append('\n');
    for (Failure f : rep.distinct()) {
      b.append("--- ").append(f.id()).append(": ").append(f.violations().stream().limit(3).toList()).append('\n');
      String shown = f.minimized() != null ? f.minimized() : f.source();
      b.append(escape(shown.length() > 1500 ? shown.substring(0, 1500) + "..." : shown)).append('\n');
    }
    b.append("(inputs saved below target/fuzz/failures)");
    return b.toString();
  }

  /** Convenience for tests that build one source per call: a {@link Source} from a function of the random. */
  static Source of(BiFunction<Random, Integer, String> make) {
    return (r, i) -> make.apply(r, i);
  }
}
