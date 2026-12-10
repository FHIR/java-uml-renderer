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

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntFunction;
import org.hl7.fhir.uml.activity.ActivityParser;
import org.hl7.fhir.uml.activity.ActivityRenderer;
import org.hl7.fhir.uml.data.DataRenderer;
import org.hl7.fhir.uml.graph.clazz.ClassParseResult;
import org.hl7.fhir.uml.graph.clazz.ClassParser;
import org.hl7.fhir.uml.graph.description.DescriptionParseResult;
import org.hl7.fhir.uml.graph.description.DescriptionParser;
import org.hl7.fhir.uml.graph.description.DescriptionRenderer;
import org.hl7.fhir.uml.graph.object.ObjectParseResult;
import org.hl7.fhir.uml.graph.object.ObjectParser;
import org.hl7.fhir.uml.graph.object.ObjectRenderer;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityParseResult;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityParser;
import org.hl7.fhir.uml.graph.oldactivity.OldActivityRenderer;
import org.hl7.fhir.uml.graph.state.StateParseResult;
import org.hl7.fhir.uml.graph.state.StateParser;
import org.hl7.fhir.uml.graph.state.StateRenderer;
import org.hl7.fhir.uml.graph.clazz.ClassRenderer;
import org.hl7.fhir.uml.layout.LayoutClock;
import org.hl7.fhir.uml.layout.Regex;
import org.hl7.fhir.uml.preproc.PreprocessResult;
import org.hl7.fhir.uml.preproc.Preprocessor;
import org.hl7.fhir.uml.sequence.ParseResult;
import org.hl7.fhir.uml.sequence.SequenceRenderer;
import org.hl7.fhir.uml.source.BlockSplitter;
import org.hl7.fhir.uml.source.ImageNames;
import org.hl7.fhir.uml.source.SourceBlock;
import org.hl7.fhir.uml.svg.IdScope;
import org.hl7.fhir.uml.style.Themes;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.SpriteSet;
import org.hl7.fhir.uml.text.TextMeasurer;
import org.hl7.fhir.uml.tree.TreeRenderer;

/**
 * Renders PlantUML source text to SVG. Immutable and thread-safe: build one and share it.
 *
 * <p>
 * The pipeline per source: split into blocks, preprocess each (includes through the {@link IncludeResolver}),
 * detect the diagram type, render. {@link #render} never throws, never prints, and touches no file, network or system
 * property; the only static state is caches of bundled resources and per-render sprite and regex scopes that are left
 * before {@code render} returns (decisions 1317 and 1430). Every problem, including an unexpected internal failure, is an {@link Issue}. A
 * block with an error produces no image; the other blocks are still rendered.
 */
public final class UmlRenderer {

  private final IncludeResolver includeResolver;
  private final Limits limits;
  /**
   * The measurer the render paths draw with. On a built renderer it is the builder's measurer, or null for the JDK
   * default, which is made on the first render that needs it ({@link #configuredMeasurer}); a render works on a copy
   * that always holds the measurer selected for its request ({@link #render}).
   */
  private final TextMeasurer measurer;
  private final Clock clock;
  private final RenderBudget budget;
  private final IdPrefix idPrefix;
  private final Object defaultLock;
  private volatile TextMeasurer jdkDefault;

  private UmlRenderer(Builder b) {
    this.clock = b.clock == null ? Clock.systemUTC() : b.clock;
    this.budget = b.budget;
    this.idPrefix = b.idPrefix == null ? IdPrefix.off() : b.idPrefix;
    this.includeResolver = b.includeResolver == null ? IncludeResolver.none() : b.includeResolver;
    this.limits = b.limits == null ? Limits.defaults() : b.limits;
    this.measurer = b.measurer;
    this.defaultLock = new Object();
  }

  /** The renderer of one request: {@code base}'s settings with the measurer selected for the request. */
  private UmlRenderer(UmlRenderer base, TextMeasurer selected) {
    this.clock = base.clock;
    this.budget = base.budget;
    this.idPrefix = base.idPrefix;
    this.includeResolver = base.includeResolver;
    this.limits = base.limits;
    this.measurer = selected;
    this.defaultLock = base.defaultLock;
  }

  /**
   * The builder's measurer, else the JDK default. The default is made on the first request that needs it, so a request
   * with built-in font metrics never initialises the JDK font machinery.
   */
  private TextMeasurer configuredMeasurer() {
    if (measurer != null) {
      return measurer;
    }
    TextMeasurer m = jdkDefault;
    if (m == null) {
      synchronized (defaultLock) {
        m = jdkDefault;
        if (m == null) {
          m = new JdkTextMeasurer();
          jdkDefault = m;
        }
      }
    }
    return m;
  }

  /** A builder with the defaults: no includes resolvable, {@link Limits#defaults()}, the JDK text measurer. */
  public static Builder builder() {
    return new Builder();
  }

  /** Builds a {@link UmlRenderer}. */
  public static final class Builder {
    private IncludeResolver includeResolver;
    private Limits limits;
    private TextMeasurer measurer;
    private Clock clock;
    private RenderBudget budget;
    private IdPrefix idPrefix;

    private Builder() {
    }

    /**
     * A total time budget every render of this renderer shares (decision 1441); a request may replace it with
     * {@link RenderRequest#budget}. The default is none: each render is bounded by its {@link Limits} alone.
     */
    public Builder budget(RenderBudget newBudget) {
      this.budget = Objects.requireNonNull(newBudget, "budget");
      return this;
    }

    /**
     * How image ids are prefixed (decision 1442); the default is {@link IdPrefix#off()}. A request may replace it with
     * {@link RenderRequest#idPrefix}.
     */
    public Builder idPrefix(IdPrefix prefix) {
      this.idPrefix = Objects.requireNonNull(prefix, "prefix");
      return this;
    }

    /** Where {@code !include} looks files up; the caller decides what is reachable. */
    public Builder includeResolver(IncludeResolver resolver) {
      this.includeResolver = Objects.requireNonNull(resolver, "resolver");
      return this;
    }

    public Builder limits(Limits newLimits) {
      this.limits = Objects.requireNonNull(newLimits, "limits");
      return this;
    }

    /**
     * Replaces the default text measurer; it must be deterministic and thread-safe. A request with
     * {@link RenderRequest#builtInFontMetrics(boolean) built-in font metrics} uses the built-in tables instead.
     */
    public Builder textMeasurer(TextMeasurer newMeasurer) {
      this.measurer = Objects.requireNonNull(newMeasurer, "measurer");
      return this;
    }

    /**
     * The clock {@code %date()} reads. The instant is read once when a render starts and formatted in UTC, so a render
     * is internally consistent and a fixed clock gives byte-identical output (decision 1346). The default is
     * {@link Clock#systemUTC()}. A request may replace it with {@link RenderRequest#clock}.
     */
    public Builder clock(Clock newClock) {
      this.clock = Objects.requireNonNull(newClock, "clock");
      return this;
    }

    public UmlRenderer build() {
      return new UmlRenderer(this);
    }
  }

  /** Renders every diagram block of the request's source. Never throws for any input. */
  public RenderResult render(RenderRequest request) {
    Objects.requireNonNull(request, "request");
    // Request setup may load font metrics, even when called from another render's include resolver, which has its own
    // deadlines and budget: no regex deadline and no cap of the outer render (decision 1441).
    return LayoutClock.uncapped(() -> Regex.within(LayoutClock.NO_DEADLINE, () -> renderRequest(request)));
  }

  private RenderResult renderRequest(RenderRequest request) {
    Map<String, BlockImage> images = new LinkedHashMap<>();
    List<Issue> issues = new ArrayList<>();
    String name = request.sourceName();
    RenderBudget total = request.budget() == null ? budget : request.budget();
    if (total != null && total.exhausted()) {
      issues.add(totalExceeded(name, 0));
      return new RenderResult(List.of(), issues);
    }
    try {
      Limits lim = request.limits() == null ? limits : request.limits();
      IncludeResolver resolver = request.includeResolver() == null ? includeResolver : request.includeResolver();
      Clock c = request.clock() == null ? clock : request.clock();
      IdPrefix ids = request.idPrefix() == null ? idPrefix : request.idPrefix();
      // the request's measurer is chosen inside the error boundary: a bad built-in resource is an internal error
      TextMeasurer m = request.builtInFontMetrics() ? BuiltInTextMeasurer.instance() : configuredMeasurer();
      UmlRenderer target = m == measurer ? this : new UmlRenderer(this, m);
      java.time.Instant now = c.instant();
      long start = LayoutClock.nanoTime();
      // the total budget caps every deadline of this render, the data blocks' and the regex scans' included (1441)
      LayoutClock.hardCapped(total == null ? LayoutClock.NO_DEADLINE : total.deadline(), () -> {
        Regex.within(start + LayoutClock.nanos(lim.layoutBudget()),
            () -> target.renderAll(request.source(), name, lim, resolver, now, start, ids, total, images, issues));
        return null;
      });
    } catch (Regex.Expired | LayoutClock.Expired e) {
      issues.add(total != null && total.exhausted() ? totalExceeded(name, 0) : Issue.budgetExceeded(name, 0));
    } catch (Exception | StackOverflowError | LinkageError t) {
      // OutOfMemoryError (like every other VirtualMachineError but a stack overflow) is not caught: in a host's JVM it
      // may have left other state damaged, and the host must see it (decision 1441)
      issues.add(Issue.error(Issue.Code.INTERNAL_ERROR, name, 0, internal(t)));
    }
    return new RenderResult(images.values().stream().map(BlockImage::image).toList(), coded(issues));
  }

  /** The error of a render stopped by the total budget ({@link Issue.Code#TOTAL_TIME_BUDGET_EXCEEDED}). */
  private static Issue totalExceeded(String file, int line) {
    return Issue.error(Issue.Code.TOTAL_TIME_BUDGET_EXCEEDED, file, line, "The total time budget was exceeded");
  }

  /**
   * The issues with their codes: a time budget error from any part of the renderer has
   * {@link Issue.Code#TIME_BUDGET_EXCEEDED} and an internal error from any part {@link Issue.Code#INTERNAL_ERROR}
   * (decisions 1440, 1441). A block stopped by the total budget already has the total budget's error.
   */
  private static List<Issue> coded(List<Issue> issues) {
    List<Issue> out = new ArrayList<>(issues.size());
    for (Issue i : issues) {
      Issue.Code code = i.code();
      if (code == Issue.Code.GENERAL && timeBudget(i)) {
        code = Issue.Code.TIME_BUDGET_EXCEEDED;
      }
      if (code == Issue.Code.GENERAL && i.isError() && i.message().regionMatches(true, 0, "internal error", 0, 14)) {
        code = Issue.Code.INTERNAL_ERROR;
      }
      out.add(code == i.code() ? i : i.with(i.severity(), i.message(), code));
    }
    return out;
  }

  /** True for a time budget error of a block or a step, whatever part of the renderer reported it. */
  private static boolean timeBudget(Issue i) {
    return i.isError() && (i.code() == Issue.Code.TIME_BUDGET_EXCEEDED || i.code() == Issue.Code.GENERAL
        && (i.message().equals(Issue.BUDGET_EXCEEDED) || i.message().equals("layout budget exceeded")
        || i.message().startsWith("The macros ran for longer than the time budget")));
  }

  /**
   * After a block that ran past the total budget: its time budget errors are the total budget's, and a block that drew
   * images without reporting one gets one, since its images are dropped (decision 1441).
   */
  private static void totalBudgetPassed(SourceBlock block, List<Issue> issues, int from, boolean drew) {
    boolean reported = false;
    for (int k = from; k < issues.size(); k++) {
      Issue i = issues.get(k);
      if (timeBudget(i)) {
        issues.set(k, totalExceeded(i.file(), i.line()));
        reported = true;
      }
    }
    if (!reported && drew) {
      issues.add(totalExceeded(block.file(), block.startLine()));
    }
  }

  private record BlockImage(RenderedImage image, int startLine) {
  }

  private void renderAll(String text, String name, Limits lim, IncludeResolver resolver, java.time.Instant now, long start,
      IdPrefix ids, RenderBudget total, Map<String, BlockImage> images, List<Issue> issues) {
    BlockSplitter.Result split = BlockSplitter.split(name, text, lim);
    issues.addAll(split.issues());
    ImageNames.Counter names = new ImageNames.Counter(name);
    List<RenderedImage> blockImages = new ArrayList<>();
    Preprocessor pre = new Preprocessor(name, resolver, lim, start, now);
    long sourceDeadline = LayoutClock.clamp(start + LayoutClock.nanos(lim.layoutBudget()));
    int produced = 0;
    boolean stemReported = false;
    for (SourceBlock block : split.blocks()) {
      ImageNames.BlockName blockName = names.next(block);
      int first = produced;
      int mark = issues.size();
      IntFunction<String> prefixes = page -> ids.forImage(blockName.fileName(page), first + page);
      try {
        // JSON and YAML blocks do not share the source's budget (decision 1416). Each has one of its own from its start,
        // and it caps every step of the block, so none runs on without a deadline (decision 1441). Other blocks keep
        // the deadlines of decisions 1416 and 1430 (a sequence or activity layout has its own budget).
        boolean data = block.kind().equals("json") || block.kind().equals("yaml");
        long deadline = data ? LayoutClock.after(lim.layoutBudget()) : sourceDeadline;
        LayoutClock.capped(data ? deadline : LayoutClock.NO_DEADLINE, () -> {
          Regex.within(deadline, () -> IdScope.within(prefixes, () -> {
            renderBlock(block, blockName, pre, lim, deadline, blockImages, issues);
            return null;
          }));
          return null;
        });
      } catch (Regex.Expired | LayoutClock.Expired e) {
        blockImages.clear();
        budgetExceeded(block, issues);
      } catch (Exception | StackOverflowError | LinkageError t) {
        issues.add(Issue.error(Issue.Code.INTERNAL_ERROR, name, block.startLine(), internal(t)));
      }
      if (total != null && total.exhausted()) {
        // the total budget is a hard limit: a block that finished after it has no image, whichever step ran last
        totalBudgetPassed(block, issues, mark, !blockImages.isEmpty());
        blockImages.clear();
      }
      names.advance(blockName, blockImages.size());
      RenderedImage tooLong = blockImages.stream().filter(image -> ImageNames.tooLong(image.name())).findFirst()
          .orElse(null);
      if (tooLong != null) {
        issues.add(Issue.error(Issue.Code.IMAGE_NAME_TOO_LONG, block.file(), block.startLine(), "The image name \""
            + tooLong.name() + "\" is longer than " + ImageNames.MAX_FILE_NAME_BYTES
            + " bytes in UTF-8, the longest file name every platform stores; the block has no image"));
        blockImages.clear();
      }
      // only images returned count for the id prefix ordinal (decision 1442)
      produced += blockImages.size();
      if (!blockImages.isEmpty() && blockName.changed() && (blockName.named() || !stemReported)) {
        stemReported |= !blockName.named();
        issues.add(nameChanged(block, blockName));
      }
      for (RenderedImage image : blockImages) {
        keepImage(block, image, images, issues);
      }
      blockImages.clear();
    }
  }

  /** The warning that the block's image name was changed to be a file name on every platform (decision 1440). */
  private static Issue nameChanged(SourceBlock block, ImageNames.BlockName name) {
    String what = name.named() ? "The image name \"" + name.original() + "\""
        : "The source name \"" + name.original() + "\", which names this block's image,";
    return Issue.warning(Issue.Code.IMAGE_NAME_CHANGED, block.file(), name.named() ? block.startLine() : 0, what
        + " is not allowed as a file name on every platform; the image is named \""
        + name.fileName(0) + "\"");
  }

  /**
   * Keeps the block's image, removing a kept image with the same name key (docs/spec/image-names.md 8.3): the later
   * image wins under its own spelling, and the warning names the image it replaces.
   */
  private static void keepImage(SourceBlock block, RenderedImage image, Map<String, BlockImage> images,
      List<Issue> issues) {
    String name = image.name();
    String key = ImageNames.key(name);
    BlockImage previous = images.remove(key);
    if (previous != null) {
      String earlier = previous.image().name();
      String clash = earlier.equals(name) ? " is used again"
          : " equals \"" + earlier + "\" ignoring case and Unicode normalisation";
      issues.add(Issue.warning(Issue.Code.IMAGE_NAME_REUSED, block.file(), block.startLine(), "The image name \"" + name
          + "\"" + clash + "; the image from the block at line " + previous.startLine() + " is replaced"));
    }
    images.put(key, new BlockImage(image, block.startLine()));
  }

  private void renderBlock(SourceBlock block, ImageNames.BlockName name, Preprocessor pre, Limits lim, long deadline,
      List<RenderedImage> images, List<Issue> issues) {
    if (!block.kind().equals("uml") && !block.kind().equals("json") && !block.kind().equals("yaml")
        && !TreeRenderer.handles(block.kind())) {
      // the kind decides the diagnostic, not the body: the same line whatever the block holds (docs/spec/errors.md 3)
      unsupportedKind(block, issues);
      return;
    }
    if (deadline != LayoutClock.NO_DEADLINE && LayoutClock.passed(deadline)) {
      budgetExceeded(block, issues);
      return;
    }
    PreprocessResult pr = pre.preprocess(block);
    issues.addAll(pr.issues());
    if (pr.hasErrors()) {
      return;
    }
    if (block.kind().equals("json") || block.kind().equals("yaml")) {
      // data blocks have no sprites: their lines are data, whatever they start with
      if (!themeError(pr, block, issues, lim)) {
        renderData(block, name, pr, lim, images, issues);
      }
      return;
    }
    if (themeError(pr, block, issues, null)) {
      return;
    }
    // the sprites of the diagram are known before any family parser runs (decision 1315); reading them is bounded
    // by the limits and the layout clock (decision 1317)
    SpriteSet.Collected sprites = SpriteSet.collect(pr.lines(), block.file(), lim, deadline);
    issues.addAll(sprites.issues());
    if (sprites.hasErrors()) {
      return;
    }
    PreprocessResult parsed = new PreprocessResult(pr.block(), sprites.lines(), pr.pragmas(), pr.issues());
    int before = images.size();
    SpriteSet.within(sprites.set(), () -> {
      renderParsed(block, name, parsed, lim, deadline, images, issues);
      return null;
    });
    if (sprites.set().exceeded()) {
      // the sprites used would have drawn more than the work limit allows: no image (plan 6.7)
      while (images.size() > before) {
        images.remove(images.size() - 1);
      }
      issues.add(Issue.error(block.file(), block.startLine(), "The sprites used by the diagram draw more than "
          + sprites.set().useLimit() + " shapes and path segments in all"));
    }
  }

  /** True when the first statement of the block is {@code scale -3} (or another {@code scale - name}): a link. */
  private static boolean startsWithScaleLink(PreprocessResult pr) {
    for (var sl : pr.lines()) {
      String t = sl.text().strip();
      if (t.isEmpty() || t.startsWith("'")) {
        continue;
      }
      return org.hl7.fhir.uml.model.CommonCommandParser.isScaleLinkFirst(t);
    }
    return false;
  }

  /**
   * The block kinds (besides {@code uml}) the oracle recognises; a block of another kind is unknown and fails without a
   * line. Every entry and its source (a plantuml.com page or a committed oracle case) is in docs/spec/errors.md
   * section 3, "Provenance of the kind list", and decision 1336.
   */
  private static final java.util.Set<String> KNOWN_KINDS = java.util.Set.of("salt", "gantt", "mindmap", "wbs", "json",
      "yaml", "ditaa", "dot", "latex", "math", "ebnf", "regex", "files", "chart", "chen", "creole", "nwdiag", "board",
      "flow", "git", "hcl", "def", "project", "wire");

  /** The error for a block whose kind is not drawn: line 0 for a kind no diagram has, the start line for one we lack. */
  private static void unsupportedKind(SourceBlock block, List<Issue> issues) {
    if (!KNOWN_KINDS.contains(block.kind())) {
      // a kind that no PlantUML diagram has fails the whole run without a line (docs/spec/errors.md section 3);
      // here the block alone fails, the others of the source are drawn
      issues.add(Issue.error(block.file(), 0, "Unknown diagram type '@start" + block.kind() + "'"));
      return;
    }
    issues.add(Issue.error(block.file(), block.startLine(),
        "The diagram type '@start" + block.kind() + "' is not yet supported"));
  }

  private void renderParsed(SourceBlock block, ImageNames.BlockName name, PreprocessResult pr, Limits lim, long end,
      List<RenderedImage> images, List<Issue> issues) {
    if (TreeRenderer.handles(block.kind())) {
      renderTree(block, name, pr, lim, end, images, issues);
      return;
    }
    if (!block.kind().equals("uml")) {
      unsupportedKind(block, issues);
      return;
    }
    // the layout budget is for the whole source: later blocks get what the earlier ones left
    long left = end - LayoutClock.nanoTime();
    if (left <= 0) {
      issues.add(Issue.budgetExceeded(block.file(), block.startLine()));
      return;
    }
    Limits blockLimits = lim.withLayoutBudget(Duration.ofNanos(left));
    // the block's one absolute deadline: the family probes and parsers poll it, and it is checked before drawing.
    // The class, object, description, state and legacy activity renderers also stop during drawing when it expires
    // (decisions 1374 F3, 1400, 1416, 1430).
    if (startsWithScaleLink(pr)
        && (descriptionBlock(pr, blockLimits, end, block, name, images, issues)
            || classBlock(pr, blockLimits, end, block, name, images, issues, false))) {
      // "scale -3" is the link "scale - 3": the oracle reads the block as a class or description diagram from its
      // first line on, so a state, activity or sequence statement after it is the error (spec scale.md 11)
      return;
    }
    ActivityRenderer.Result ar = ActivityRenderer.render(pr, blockLimits, measurer, end);
    // one deadline for the block: a layout that ran out of time is reported, not retried as a class diagram, and the
    // class fallback of a rejected activity gets only what is left (decision 1369 S7); a probe that passed the deadline
    // is the budget error, and no other family is tried (decision 1416)
    if (ar.outcome() == ActivityParser.Outcome.ERROR && !ar.timedOut()) {
      // the block's absolute deadline, read once to decide whether the fallback starts: with no time left it is
      // skipped and the activity's issues stay; once started, every step reads it again (decisions 1374 F3, 1416)
      Limits fallback = until(lim, end);
      if (fallback == null) {
        issues.addAll(skippedFallbackIssues(ar.issues(), block.file(), block.startLine()));
        return;
      }
      if (classOverride(pr, lim, fallback, end, block, name, images, issues)) {
        return;
      }
    }
    if (ar.outcome() != ActivityParser.Outcome.NOT_ACTIVITY) {
      issues.addAll(ar.issues());
      for (ActivityRenderer.Page pg : ar.pages()) {
        images.add(new RenderedImage(name.fileName(pg.index()), pg.svg()));
      }
      return;
    }
    SequenceRenderer.Result r = SequenceRenderer.render(pr, blockLimits, measurer, end);
    if (r.outcome() != ParseResult.Outcome.SEQUENCE && LayoutClock.passed(end)) {
      // the sequence probe or layout ended after the block deadline, or drawing had no time left to start.
      // No other family is tried (decisions 1416, 1430).
      budgetExceeded(block, issues);
      return;
    }
    if (r.nestingLimitExceeded()) {
      issues.addAll(r.issues());
      return;
    }
    switch (r.outcome()) {
      case SEQUENCE -> {
        issues.addAll(r.issues());
        for (SequenceRenderer.Page pg : r.pages()) {
          images.add(new RenderedImage(name.fileName(pg.index()), pg.svg()));
        }
      }
      case ERROR -> {
        if (!descriptionBlock(pr, blockLimits, end, block, name, images, issues)
            && !classBlock(pr, blockLimits, end, block, name, images, issues, true)
            && !graphBlock(pr, blockLimits, end, block, name, images, issues)
            && !noteOnlyBlock(pr, blockLimits, end, block, name, images, issues)) {
          issues.addAll(r.issues());
        }
      }
      case NOT_SEQUENCE -> {
        issues.addAll(r.issues());
        if (descriptionBlock(pr, blockLimits, end, block, name, images, issues)
            || classBlock(pr, blockLimits, end, block, name, images, issues, false)
            || graphBlock(pr, blockLimits, end, block, name, images, issues)) {
          return;
        }
        issues.add(Issue.error(block.file(), block.startLine(),
            "This diagram type is not yet supported (only sequence diagrams can be rendered)"));
      }
      default -> throw new IllegalStateException(String.valueOf(r.outcome()));
    }
  }

  /**
   * A {@code !theme} line that names no built-in theme, or uses the {@code from} form, is an error at that line and
   * the diagram has no image (docs/spec/themes.md sections 2 and 7; nothing is read from a directory). Reports the
   * first such line and returns true.
   */
  private static boolean themeError(PreprocessResult pr, SourceBlock block, List<Issue> issues, Limits dataLimits) {
    for (var sl : pr.lines()) {
      if (!Themes.isThemeLine(sl.text())) {
        continue;
      }
      Regex.checkDeadline();
      var ref = dataLimits == null ? Themes.parse(sl.text())
          : Regex.within(LayoutClock.after(dataLimits.layoutBudget()), () -> Themes.parse(sl.text()));
      var problem = ref.flatMap(Themes::problem);
      if (problem.isPresent()) {
        issues.add(sl.report(Issue.Severity.ERROR, block.file(), problem.get()));
        return true;
      }
    }
    return false;
  }

  private void renderData(SourceBlock block, ImageNames.BlockName name, PreprocessResult pr, Limits lim,
      List<RenderedImage> images, List<Issue> issues) {
    DataRenderer.Result r = DataRenderer.render(pr, block.kind().equals("yaml"), lim, measurer);
    issues.addAll(r.issues());
    if (r.ok()) {
      images.add(new RenderedImage(name.fileName(0), r.svg()));
    }
  }

  /** Mindmap and WBS blocks (the tree family). */
  private void renderTree(SourceBlock block, ImageNames.BlockName name, PreprocessResult pr, Limits lim, long deadline,
      List<RenderedImage> images, List<Issue> issues) {
    long left = deadline - LayoutClock.nanoTime();
    if (left <= 0) {
      issues.add(Issue.budgetExceeded(block.file(), block.startLine()));
      return;
    }
    TreeRenderer.Result r = TreeRenderer.render(pr, lim.withLayoutBudget(Duration.ofNanos(left)), measurer);
    issues.addAll(r.issues());
    if (!r.hasErrors()) {
      images.add(new RenderedImage(name.fileName(0), r.svg()));
    }
  }

  /**
   * Description diagrams (component, deployment, use case; decisions 0800, 0810) are offered before the class parser,
   * which also accepts some of their syntax; the oracle draws what both accept as a description diagram. Returns true
   * when the block is a description diagram: its image, or its parse error, is then added. The description parse, its
   * drawing and the class parse that decides an erroneous block poll the block's deadline {@code end}; one that ends at
   * or after it is the budget error, and no other family is tried (decisions 1406, 1416). A size limit the class parse
   * passed is reported instead of the description's error (decision 1411).
   */
  private boolean descriptionBlock(PreprocessResult pr, Limits lim, long end, SourceBlock block,
      ImageNames.BlockName name, List<RenderedImage> images, List<Issue> issues) {
    DescriptionParseResult d = DescriptionParser.parse(pr, lim, end);
    if (LayoutClock.passed(end)) {
      return budgetExceeded(block, issues);
    }
    switch (d.outcome()) {
      case DESCRIPTION -> {
        issues.addAll(d.issues());
        DescriptionRenderer.Result r = DescriptionRenderer.render(d.diagram().orElseThrow(), pr, lim, measurer, end);
        issues.addAll(r.issues());
        if (!r.hasErrors()) {
          images.add(new RenderedImage(name.fileName(0), r.svg()));
        }
      }
      case ERROR -> {
        ClassParseResult c = ClassParser.parse(pr, lim, end);
        if (LayoutClock.passed(end)) {
          return budgetExceeded(block, issues);
        }
        if (c.outcome() == ClassParseResult.Outcome.CLASS) {
          return false;
        }
        // a size limit the class parser passed is not hidden behind the description's error (decisions 1406, 1411)
        issues.addAll(c.limitExceeded() ? c.issues() : d.issues());
      }
      default -> {
        return false;
      }
    }
    return true;
  }

  /**
   * Offers the block to the class parser (decision 0601) and draws a class diagram (decision 0700). Returns true when
   * the block is a class diagram: its image, or its parse error, is then added. The parse polls the block's deadline
   * {@code end}; a parse that ends at or after it is the budget error, and no other family is tried (decision 1406).
   */
  private boolean classBlock(PreprocessResult pr, Limits lim, long end, SourceBlock block, ImageNames.BlockName name,
      List<RenderedImage> images, List<Issue> issues, boolean needClassSyntax) {
    ClassParseResult c = ClassParser.parse(pr, lim, end);
    if (LayoutClock.passed(end)) {
      return budgetExceeded(block, issues);
    }
    return classDrawn(c, pr, lim, end, block, name, images, issues, needClassSyntax);
  }

  /**
   * {@link #classBlock} for a block the class parser has already read; the drawing ends at {@code end}, the block's
   * absolute deadline ({@link System#nanoTime()} scale).
   */
  private boolean classDrawn(ClassParseResult c, PreprocessResult pr, Limits lim, long end, SourceBlock block,
      ImageNames.BlockName name, List<RenderedImage> images, List<Issue> issues, boolean needClassSyntax) {
    switch (c.outcome()) {
      case CLASS -> {
        if (needClassSyntax && !c.diagram().orElseThrow().classSyntax()) {
          return false;
        }
        issues.addAll(c.issues());
        ClassRenderer.Result r = ClassRenderer.render(c.diagram().orElseThrow(), pr, lim, measurer, end);
        issues.addAll(r.issues());
        if (!r.hasErrors()) {
          images.add(new RenderedImage(name.fileName(0), r.svg()));
        }
      }
      case ERROR -> issues.addAll(c.issues());
      default -> {
        return objectBlock(pr, lim, end, block, name, images, issues);
      }
    }
    return true;
  }

  /**
   * A diagram of nothing but floating notes is a class diagram, which the sequence parser rejects at its first
   * {@code note as} (decision 1314: the OpenIconic note probes). Returns true when drawn as one.
   */
  private boolean noteOnlyBlock(PreprocessResult pr, Limits lim, long end, SourceBlock block,
      ImageNames.BlockName name, List<RenderedImage> images, List<Issue> issues) {
    ClassParseResult c = ClassParser.parse(pr, lim, end);
    if (LayoutClock.passed(end)) {
      return budgetExceeded(block, issues);
    }
    return noteOnly(c) && classDrawn(c, pr, lim, end, block, name, images, issues, false);
  }

  private static boolean noteOnly(ClassParseResult c) {
    if (c.outcome() != ClassParseResult.Outcome.CLASS) {
      return false;
    }
    var d = c.diagram().orElseThrow();
    return !d.notes().isEmpty() && d.entities().isEmpty() && d.relations().isEmpty();
  }

  /**
   * Object diagrams (the class parser leaves them: decision 1000) are drawn by the object renderer (decision 1010).
   * Returns true when the block is one, with its image or its parse error added. The parse polls the block's deadline
   * {@code end}, as the class parse does (decision 1406).
   */
  private boolean objectBlock(PreprocessResult pr, Limits lim, long end, SourceBlock block, ImageNames.BlockName name,
      List<RenderedImage> images, List<Issue> issues) {
    ObjectParseResult o = ObjectParser.parse(pr, lim, end);
    if (LayoutClock.passed(end)) {
      return budgetExceeded(block, issues);
    }
    switch (o.outcome()) {
      case OBJECT -> {
        issues.addAll(o.issues());
        ClassRenderer.Result r = ObjectRenderer.render(o.diagram().orElseThrow(), pr, lim, measurer, end);
        issues.addAll(r.issues());
        if (!r.hasErrors()) {
          images.add(new RenderedImage(name.fileName(0), r.svg()));
        }
      }
      case ERROR -> issues.addAll(o.issues());
      default -> {
        return false;
      }
    }
    return true;
  }

  /**
   * State and legacy activity diagrams (decisions 0900, 0901, 0910). Returns true when the block is one of them: its
   * image, or its parse error, is then added. The parses and the drawing poll the block's deadline {@code end}; one
   * that ends at or after it is the budget error, and no other family is tried (decision 1416).
   */
  private boolean graphBlock(PreprocessResult pr, Limits lim, long end, SourceBlock block, ImageNames.BlockName name,
      List<RenderedImage> images, List<Issue> issues) {
    StateParseResult s = StateParser.parse(pr, lim, end);
    if (LayoutClock.passed(end)) {
      return budgetExceeded(block, issues);
    }
    if (s.outcome() == StateParseResult.Outcome.ERROR) {
      issues.addAll(s.issues());
      return true;
    }
    if (s.outcome() == StateParseResult.Outcome.STATE) {
      StateRenderer.Result r = StateRenderer.render(s.diagram().orElseThrow(), pr, lim, measurer, end);
      issues.addAll(r.issues());
      if (!r.hasErrors()) {
        images.add(new RenderedImage(name.fileName(0), r.svg()));
      }
      return true;
    }
    OldActivityParseResult o = OldActivityParser.parse(pr, lim, end);
    if (LayoutClock.passed(end)) {
      return budgetExceeded(block, issues);
    }
    if (o.outcome() == OldActivityParseResult.Outcome.ERROR) {
      issues.addAll(o.issues());
      return true;
    }
    if (o.outcome() == OldActivityParseResult.Outcome.OLD_ACTIVITY) {
      OldActivityRenderer.Result r = OldActivityRenderer.render(o.diagram().orElseThrow(), pr, lim, measurer, end);
      issues.addAll(r.issues());
      if (!r.hasErrors()) {
        images.add(new RenderedImage(name.fileName(0), r.svg()));
      }
      return true;
    }
    return false;
  }

  /**
   * A block the activity parser rejected that is a class diagram by its own syntax (for example when a class member
   * named {@code stop} also looks like an activity statement) is drawn as the class diagram the oracle draws.
   */
  private boolean classOverride(PreprocessResult pr, Limits lim, Limits now, long end, SourceBlock block,
      ImageNames.BlockName name, List<RenderedImage> images, List<Issue> issues) {
    // the fallback runs within the block's one absolute deadline (decision 1374 F3): it starts with `now`, the time
    // the caller found left, every later step gets the time left until `end`, the class parser polls it, and a
    // drawing finished after it is not returned
    ClassParseResult c = ClassParser.parse(pr, now, end);
    if ((now = until(lim, end)) == null) {
      return budgetExceeded(block, issues);
    }
    if (c.limitExceeded()) {
      // a size limit the class parser passed is reported, not hidden behind the activity parser's error (decision 1406)
      issues.addAll(c.issues());
      return true;
    }
    if (c.outcome() != ClassParseResult.Outcome.CLASS) {
      return false;
    }
    List<RenderedImage> drawnImages = new ArrayList<>();
    List<Issue> drawnIssues = new ArrayList<>();
    boolean drawn;
    // what the description parser claims is drawn as a description diagram, as the oracle does
    if (DescriptionParser.parse(pr, now, end).outcome() == DescriptionParseResult.Outcome.DESCRIPTION) {
      if ((now = until(lim, end)) == null) {
        return budgetExceeded(block, issues);
      }
      drawn = descriptionBlock(pr, now, end, block, name, drawnImages, drawnIssues);
    } else if ((now = until(lim, end)) == null) {
      return budgetExceeded(block, issues);
    } else if (!c.diagram().orElseThrow().classSyntax()) {
      drawn = noteOnly(c) && classDrawn(c, pr, now, end, block, name, drawnImages, drawnIssues, false);
    } else {
      drawn = classDrawn(c, pr, now, end, block, name, drawnImages, drawnIssues, true);
    }
    if (until(lim, end) == null) {
      return budgetExceeded(block, issues);
    }
    images.addAll(drawnImages);
    issues.addAll(drawnIssues);
    return drawn;
  }

  /** {@code lim} with the time left until {@code end} ({@link System#nanoTime()} scale), or null when none is left. */
  private static Limits until(Limits lim, long end) {
    long left = end - LayoutClock.nanoTime();
    return left <= 0 ? null : lim.withLayoutBudget(Duration.ofNanos(left));
  }

  private static boolean budgetExceeded(SourceBlock block, List<Issue> issues) {
    issues.add(Issue.budgetExceeded(block.file(), block.startLine()));
    return true;
  }

  /**
   * The issues of a rejected activity whose class fallback was skipped because the block had no time left: its own
   * parse errors and the budget error (decision 1374 F3).
   */
  static List<Issue> skippedFallbackIssues(List<Issue> activityIssues, String file, int line) {
    List<Issue> out = new ArrayList<>(activityIssues);
    out.add(Issue.budgetExceeded(file, line));
    return out;
  }

  private static String internal(Throwable t) {
    String detail = t instanceof StackOverflowError ? "the diagram is nested too deeply" : String.valueOf(t);
    return "Internal error: " + detail;
  }
}
