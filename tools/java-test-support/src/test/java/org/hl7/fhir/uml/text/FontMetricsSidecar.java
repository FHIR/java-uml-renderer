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
package org.hl7.fhir.uml.text;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.hl7.fhir.uml.conformance.compare.HostIdentity;
import org.hl7.fhir.uml.data.DataValue;
import org.hl7.fhir.uml.data.JsonReader;

/**
 * The font-metrics sidecar of an {@code official/} folder (decision 1433): for every text run of every stored SVG,
 * the width, line height and ascent the JDK measured on the oracle host, bound to the SVG's SHA-256 and to the host
 * and font fingerprints. It lets a font-dependent test on another host tell a font difference from a defect. A
 * sidecar that is absent, unreadable or bound to other SVG bytes is never used; the evidence then reads as it did
 * before the sidecar existed.
 */
public final class FontMetricsSidecar {

  /** The sidecar's file name in an {@code official/} folder. */
  public static final String FILE_NAME = "font-metrics.json";

  /** The format version this reader understands. */
  public static final int SCHEMA = 1;

  /** The value of the {@code format} member. */
  public static final String FORMAT = "font-metrics-sidecar";

  /** Provenance of values measured by the oracle runner in the same run that generated the SVG. */
  public static final String CAPTURED = "captured";

  /** Provenance of values measured later, for stored output whose oracle font list matches the measuring host. */
  public static final String REMEASURED = "remeasured";

  /** The host fields a sidecar must record (decision 1433). */
  public static final List<String> REQUIRED_HOST_FIELDS = List.of("id", "os", "arch", "fontFamiliesHash",
      "fontMetrics", "fontMetricsHash", "awtFontMetricsHash");

  /** Two measurements closer than this are the same; one JDK on one host gives bit-identical values. */
  static final double SAME = 1e-9;

  private static final int MAX_JSON_VALUES = 20_000_000;

  /** One run's measurements in px. */
  public record Metrics(double width, double lineHeight, double ascent) {
    /** Whether every value equals the other's. */
    public boolean sameAs(Metrics other) {
      return Math.abs(width - other.width) <= SAME && Math.abs(lineHeight - other.lineHeight) <= SAME
          && Math.abs(ascent - other.ascent) <= SAME;
    }
  }

  /** A text run as the sidecar records it (the writer refuses a run whose font cannot be read). */
  public record Run(int index, String text, FontSpec font, Metrics metrics) {}

  /**
   * One stored SVG: its file name, its SHA-256 and its runs in document order. {@code unreadable} is empty, or the
   * parser's message for an SVG that is not well-formed XML (it then has no runs).
   */
  public record Image(String name, String sha256, String unreadable, List<Run> runs) {}

  /**
   * The writer's cross-check of every run against the SVG's {@code textLength} (decision 1433): the tolerance in px,
   * the runs measured, those compared and agreeing (of which {@code multiLine} were compared without their line breaks
   * and {@code emFraction}, made only of en, em and thin spaces, within the tolerance per character), and those with
   * no {@code textLength}, which nothing checks.
   */
  public record TextLengthCheck(double tolerance, int runs, int checked, int agreed, int multiLine, int emFraction,
      int noTextLength) {}

  private final Path file;
  private final String provenance;
  private final Map<String, String> host;
  private final Map<String, String> oracle;
  private final Map<String, Image> images;
  private final TextLengthCheck textLengthCheck;

  private FontMetricsSidecar(Path file, String provenance, Map<String, String> host, Map<String, String> oracle,
      Map<String, Image> images, TextLengthCheck textLengthCheck) {
    this.file = file;
    this.provenance = provenance;
    this.host = host;
    this.oracle = oracle;
    this.images = images;
    this.textLengthCheck = textLengthCheck;
  }

  /** The sidecar file this was read from. */
  public Path file() {
    return file;
  }

  /** {@link #CAPTURED} or {@link #REMEASURED}. */
  public String provenance() {
    return provenance;
  }

  /** A field of the measuring host's block ({@code id}, {@code fontFamiliesHash}, {@code fontMetricsHash}, ...). */
  public String host(String key) {
    return host.getOrDefault(key, "");
  }

  /** A field of the oracle block copied from {@code oracle.json} ({@code font_list_hash}, {@code version}, ...). */
  public String oracle(String key) {
    return oracle.getOrDefault(key, "");
  }

  /** The writer's textLength cross-check. */
  public TextLengthCheck textLengthCheck() {
    return textLengthCheck;
  }

  /** The images in the sidecar's order. */
  public List<Image> images() {
    return List.copyOf(images.values());
  }

  /** The image with this file name, if listed. */
  public Optional<Image> image(String name) {
    return Optional.ofNullable(images.get(name));
  }

  /** A short label for evidence lines: {@code sidecar(provenance=… host=…)}. */
  public String label() {
    return "sidecar(provenance=" + provenance + " host=" + host("id") + ")";
  }

  // ------------------------------------------------------------------ font environment

  /**
   * Whether the sidecar was measured in the font environment these fingerprints describe: the same JDK font families
   * ({@link HostIdentity#fontFamiliesHash()}) and the same AWT font metrics ({@link #awtFontMetricsHash()}). Both are
   * independent of {@link JdkTextMeasurer}, so a change of the measurer on the sidecar's host is not mistaken for a
   * change of fonts.
   */
  public boolean sameFontEnvironment(String fontFamiliesHash, String awtFontMetricsHash) {
    return host("fontFamiliesHash").equals(fontFamiliesHash) && host("awtFontMetricsHash").equals(awtFontMetricsHash);
  }

  /** As {@link #sameFontEnvironment(String, String)} for this JVM's fingerprints. */
  public boolean sameFontEnvironmentAsThisHost() {
    return sameFontEnvironment(ThisHost.FAMILIES, ThisHost.AWT);
  }

  /** This JVM's JDK font families fingerprint and AWT font metrics fingerprint. */
  public static List<String> thisHostFingerprints() {
    return List.of(ThisHost.FAMILIES, ThisHost.AWT);
  }

  private static final class ThisHost {
    static final String FAMILIES = HostIdentity.fontFamiliesHash();
    static final String AWT = awtFontMetricsHash();
  }

  private static final String PROBE = "The quick brown fox jumps over the lazy dog. 0123456789 THE QUICK BROWN FOX "
      + "(){}[]<>:;,.!?\"'-_=+*/\\|@#$%&~ ÄÖÜäöüßéèçñ €£«»–—…";

  /**
   * A SHA-256 over what AWT itself reports for the logical fonts, without {@link JdkTextMeasurer}: the probe text's
   * string-bounds width and the line metrics' height, ascent and descent for SansSerif, Serif and Monospaced, plain,
   * bold and italic, at 13 and 14 px.
   */
  public static String awtFontMetricsHash() {
    FontRenderContext frc = new FontRenderContext(null, true, true);
    StringBuilder b = new StringBuilder();
    for (String family : List.of(Font.SANS_SERIF, Font.SERIF, Font.MONOSPACED)) {
      for (float size : new float[] {13, 14}) {
        for (int style : new int[] {Font.PLAIN, Font.BOLD, Font.ITALIC}) {
          Font f = new Font(family, style, 1).deriveFont(size);
          LineMetrics lm = f.getLineMetrics("Ag", frc);
          b.append(family).append(' ').append(size).append(' ').append(style).append(' ')
              .append(f.getStringBounds(PROBE, frc).getWidth()).append(' ').append(lm.getHeight()).append(' ')
              .append(lm.getAscent()).append(' ').append(lm.getDescent()).append('\n');
        }
      }
    }
    return HostIdentity.sha256(b.toString().getBytes(StandardCharsets.UTF_8));
  }

  // ------------------------------------------------------------------ reading

  /** The sidecar of an {@code official/} folder; empty when the folder has none. Throws when it is not valid. */
  public static Optional<FontMetricsSidecar> read(Path officialDir) throws IOException {
    Path file = officialDir.resolve(FILE_NAME);
    if (!Files.isRegularFile(file)) {
      return Optional.empty();
    }
    String text = Files.readString(file, StandardCharsets.UTF_8);
    DataValue root = JsonReader.read(text, MAX_JSON_VALUES).orElseThrow(() -> invalid(file, "not one JSON value"));
    try {
      return Optional.of(parse(file, root));
    } catch (IllegalArgumentException e) {
      throw invalid(file, e.getMessage());
    }
  }

  private static IOException invalid(Path file, String reason) {
    return new IOException("invalid font-metrics sidecar " + file + ": " + reason);
  }

  private static FontMetricsSidecar parse(Path file, DataValue root) {
    Map<String, DataValue> top = object(root, "sidecar");
    if (!"1".equals(scalar(top, "schema"))) {
      throw new IllegalArgumentException("schema " + scalar(top, "schema") + " is not " + SCHEMA);
    }
    if (!FORMAT.equals(scalar(top, "format"))) {
      throw new IllegalArgumentException("format is not " + FORMAT);
    }
    String provenance = scalar(top, "provenance");
    if (!CAPTURED.equals(provenance) && !REMEASURED.equals(provenance)) {
      throw new IllegalArgumentException("provenance " + provenance + " is neither captured nor remeasured");
    }
    if (!"jdk".equals(scalar(top, "measurer"))) {
      throw new IllegalArgumentException("measurer is not jdk");
    }
    Map<String, String> host = strings(object(top.get("host"), "host"));
    for (String field : REQUIRED_HOST_FIELDS) {
      if (host.getOrDefault(field, "").isEmpty()) {
        throw new IllegalArgumentException("host block lacks " + field);
      }
    }
    if (!"jdk".equals(host.get("fontMetrics"))) {
      throw new IllegalArgumentException("host fontMetrics is not jdk");
    }
    Map<String, String> oracle = strings(object(top.get("oracle"), "oracle"));
    if (oracle.getOrDefault("font_list_hash", "").isEmpty()) {
      throw new IllegalArgumentException("oracle block lacks font_list_hash");
    }
    Map<String, DataValue> checks = object(top.get("checks"), "checks");
    Map<String, DataValue> tl = object(checks.get("textLength"), "textLength check");
    TextLengthCheck check = new TextLengthCheck(number(tl, "tolerance"), count(tl, "runs"), count(tl, "checked"),
        count(tl, "agreed"), count(tl, "multiLine"), count(tl, "emFraction"), count(tl, "noTextLength"));
    if (check.agreed() != check.checked()) {
      throw new IllegalArgumentException("textLength check: " + check.agreed() + " of " + check.checked() + " agree");
    }
    if (check.checked() + check.noTextLength() != check.runs() || check.multiLine() + check.emFraction() > check.checked()) {
      throw new IllegalArgumentException("textLength check counts do not add up: " + check);
    }
    List<FontSpec> fonts = new ArrayList<>();
    List<double[]> vertical = new ArrayList<>();
    for (DataValue f : array(top.get("fonts"), "fonts")) {
      Map<String, DataValue> m = object(f, "font");
      fonts.add(new FontSpec(scalar(m, "family"), number(m, "size"), bool(m, "bold"), bool(m, "italic")));
      vertical.add(new double[] {number(m, "lineHeight"), number(m, "ascent")});
    }
    Map<String, Image> images = new LinkedHashMap<>();
    int total = 0;
    for (DataValue i : array(top.get("images"), "images")) {
      Map<String, DataValue> m = object(i, "image");
      String name = scalar(m, "name");
      String sha = scalar(m, "sha256");
      if (name.isEmpty() || !sha.matches("[0-9a-f]{64}")) {
        throw new IllegalArgumentException("image without a name or SHA-256");
      }
      List<Run> runs = new ArrayList<>();
      for (DataValue r : array(m.get("runs"), "runs")) {
        List<DataValue> row = array(r, "run");
        if (row.size() != 3) {
          throw new IllegalArgumentException("run of " + name + " is not [text, font, width]");
        }
        String text = text(row.get(0), "run text");
        double index = numeric(row.get(1), "run font");
        int font = (int) index;
        if (font != index || font < 0 || font >= fonts.size()) {
          throw new IllegalArgumentException("run of " + name + " names font " + font);
        }
        runs.add(new Run(runs.size(), text, fonts.get(font),
            new Metrics(numeric(row.get(2), "run width"), vertical.get(font)[0], vertical.get(font)[1])));
      }
      String unreadable = scalar(m, "unreadable");
      if (!unreadable.isEmpty() && !runs.isEmpty()) {
        throw new IllegalArgumentException("unreadable image " + name + " has runs");
      }
      if (images.put(name, new Image(name, sha, unreadable, List.copyOf(runs))) != null) {
        throw new IllegalArgumentException("image " + name + " listed twice");
      }
      total += runs.size();
    }
    if (total != check.runs()) {
      throw new IllegalArgumentException("textLength check counts " + check.runs() + " runs, the images hold " + total);
    }
    return new FontMetricsSidecar(file, provenance, host, oracle, Collections.unmodifiableMap(images), check);
  }

  private static Map<String, DataValue> object(DataValue v, String what) {
    if (!(v instanceof DataValue.Obj obj)) {
      throw new IllegalArgumentException(what + " is not an object");
    }
    Map<String, DataValue> m = new HashMap<>();
    obj.members().forEach(member -> m.putIfAbsent(member.key(), member.value()));
    return m;
  }

  private static List<DataValue> array(DataValue v, String what) {
    if (!(v instanceof DataValue.Arr arr)) {
      throw new IllegalArgumentException(what + " is not an array");
    }
    return arr.items();
  }

  private static int count(Map<String, DataValue> m, String key) {
    double d = number(m, key);
    if (d < 0 || d != Math.rint(d) || d > Integer.MAX_VALUE) {
      throw new IllegalArgumentException(key + " is not a count");
    }
    return (int) d;
  }

  private static String scalar(Map<String, DataValue> m, String key) {
    return m.get(key) instanceof DataValue.Scalar s && s.kind() != DataValue.Kind.NULL ? s.text() : "";
  }

  private static String text(DataValue v, String what) {
    if (v instanceof DataValue.Scalar s && s.kind() == DataValue.Kind.STRING) {
      return s.text();
    }
    throw new IllegalArgumentException(what + " is not a string");
  }

  private static double number(Map<String, DataValue> m, String key) {
    DataValue v = m.get(key);
    if (v == null) {
      throw new IllegalArgumentException(key + " is missing");
    }
    return numeric(v, key);
  }

  private static double numeric(DataValue v, String what) {
    if (v instanceof DataValue.Scalar s && s.kind() == DataValue.Kind.NUMBER) {
      double d = Double.parseDouble(s.text());
      if (Double.isFinite(d)) {
        return d;
      }
    }
    throw new IllegalArgumentException(what + " is not a finite number");
  }

  private static boolean bool(Map<String, DataValue> m, String key) {
    if (m.get(key) instanceof DataValue.Scalar s && (s.kind() == DataValue.Kind.TRUE || s.kind() == DataValue.Kind.FALSE)) {
      return s.kind() == DataValue.Kind.TRUE;
    }
    throw new IllegalArgumentException(key + " is not a boolean");
  }

  private static Map<String, String> strings(Map<String, DataValue> m) {
    Map<String, String> out = new HashMap<>();
    m.forEach((k, v) -> {
      if (v instanceof DataValue.Scalar s && s.kind() != DataValue.Kind.NULL) {
        out.put(k, s.text());
      }
    });
    return Collections.unmodifiableMap(out);
  }

  // ------------------------------------------------------------------ binding one SVG

  /** Whether a stored SVG has usable sidecar measurements. */
  public enum Status {
    /** The folder has no sidecar: the evidence reads as before the sidecar existed. */
    ABSENT,
    /** The sidecar lists the SVG with the SHA-256 of its current bytes. */
    BOUND,
    /** The sidecar does not list this SVG. */
    NOT_LISTED,
    /** The sidecar lists the SVG with another SHA-256: it describes other bytes and is not used. */
    DIGEST_MISMATCH,
    /** The sidecar or the SVG cannot be read. */
    INVALID
  }

  /** The result of binding an SVG to its folder's sidecar. Only a {@link Status#BOUND} binding has runs. */
  public record Binding(Status status, String reason, FontMetricsSidecar sidecar, Image image) {

    /** Whether the runs may be used. */
    public boolean bound() {
      return status == Status.BOUND;
    }

    /** The run at this index, provided its text and font are the given ones. */
    public Optional<Run> run(int index, String text, FontSpec font) {
      if (!bound() || index < 0 || index >= image.runs().size()) {
        return Optional.empty();
      }
      Run run = image.runs().get(index);
      return run.metrics() != null && run.text().equals(text) && run.font().equals(font)
          ? Optional.of(run) : Optional.empty();
    }

    /** The first measured run of this image with this text and font. */
    public Optional<Run> find(String text, FontSpec font) {
      if (!bound()) {
        return Optional.empty();
      }
      return image.runs().stream().filter(r -> r.metrics() != null && r.text().equals(text) && r.font().equals(font))
          .findFirst();
    }

    /** Why the sidecar is not used, for an evidence line; empty when it is. */
    public String unusedReason() {
      return bound() ? "" : status.name().toLowerCase(Locale.ROOT).replace('_', '-') + ": " + reason;
    }
  }

  /** Binds a stored SVG to the sidecar of its folder, checking the SHA-256 of the SVG's bytes. */
  public static Binding bind(Path svg) {
    Path dir = svg.toAbsolutePath().getParent();
    FontMetricsSidecar sidecar;
    try {
      Optional<FontMetricsSidecar> read = read(dir);
      if (read.isEmpty()) {
        return new Binding(Status.ABSENT, "no " + FILE_NAME + " next to the SVG", null, null);
      }
      sidecar = read.get();
    } catch (IOException | RuntimeException e) {
      return new Binding(Status.INVALID, String.valueOf(e.getMessage()), null, null);
    }
    return bind(svg, sidecar);
  }

  /** Binds a stored SVG to an already read sidecar of its folder, checking the SHA-256 of the SVG's bytes. */
  public static Binding bind(Path svg, FontMetricsSidecar sidecar) {
    String name = svg.getFileName().toString();
    Optional<Image> image = sidecar.image(name);
    if (image.isEmpty()) {
      return new Binding(Status.NOT_LISTED, name + " is not listed", sidecar, null);
    }
    String actual;
    try {
      actual = HostIdentity.sha256(Files.readAllBytes(svg));
    } catch (IOException e) {
      return new Binding(Status.INVALID, "cannot read " + name + ": " + e.getMessage(), sidecar, null);
    }
    if (!actual.equals(image.get().sha256())) {
      return new Binding(Status.DIGEST_MISMATCH, "SVG SHA-256 " + actual + " is not the sidecar's "
          + image.get().sha256(), sidecar, null);
    }
    return new Binding(Status.BOUND, "", sidecar, image.get());
  }

  // ------------------------------------------------------------------ classification

  /** What a failure's text measurements say about it (decision 1433). */
  public enum Verdict {
    /** In another font environment, this host measures at least one referenced text run differently. */
    FONT_DIFFERENCE("font-difference"),
    /** Every measurement used has a reference and this host measures each exactly as the oracle host did. */
    DEFECT("defect"),
    /** The referenced runs measure alike, but some measurements had no reference (or a raster tier failed). */
    INCONCLUSIVE("inconclusive"),
    /** Same font environment as the sidecar, yet different measurements: the sidecar or the JDK measurer changed. */
    STALE_REFERENCE("stale-reference");

    private final String label;

    Verdict(String label) {
      this.label = label;
    }

    /** The label printed in evidence lines. */
    public String label() {
      return label;
    }
  }

  /**
   * How the measurements a failure used compare with the sidecar references: how many had a reference, how many did
   * not, which referenced ones this host measures differently, whether the sidecar hosts share this host's font
   * environment, and the verdict. Call it only while no {@link MeasurementObserver} records (when a failure is being
   * reported).
   */
  public record Comparison(int referenced, int unreferenced, int differing, String sameEnvironment, Verdict verdict,
      FontMetricsSidecar sidecar, List<String> differences, boolean raster) {

    private static final int DIFFERENCE_LIMIT = 3;

    /** One reference next to this host's measurement of the same text and font. */
    public record Pair(References.Reference reference, Metrics here) {}

    /** This host's measurements of these references with {@code measurer}; widths only for runs with a text. */
    public static List<Pair> measure(List<References.Reference> references, JdkTextMeasurer measurer) {
      List<Pair> pairs = new ArrayList<>(references.size());
      for (References.Reference r : references) {
        pairs.add(new Pair(r, new Metrics(r.text() == null ? r.metrics().width() : measurer.width(r.text(), r.font()),
            measurer.lineHeight(r.font()), measurer.ascent(r.font()))));
      }
      return pairs;
    }

    /**
     * The comparison of these pairs, with {@code unreferenced} further measurements the failure used that no sidecar
     * run covers; {@code raster} when the failing tier compares rasters, which glyph shapes affect beyond the run
     * metrics. Null when there is no pair: the evidence then reads as before decision 1433.
     */
    public static Comparison of(List<Pair> pairs, int unreferenced, boolean raster) {
      if (pairs.isEmpty()) {
        return null;
      }
      int differing = 0;
      int stale = 0;
      int same = 0;
      List<String> differences = new ArrayList<>();
      for (Pair p : pairs) {
        boolean sameEnvironment = p.reference().sidecar().sameFontEnvironmentAsThisHost();
        same += sameEnvironment ? 1 : 0;
        if (!p.here().sameAs(p.reference().metrics())) {
          differing++;
          stale += sameEnvironment ? 1 : 0;
          if (differences.size() < DIFFERENCE_LIMIT) {
            References.Reference r = p.reference();
            differences.add("difference " + (r.text() == null ? "" : "text=" + FontEvidence.quoted(r.text()) + " ")
                + FontEvidence.font(r.font()) + " reference width=" + r.metrics().width() + " height="
                + r.metrics().lineHeight() + " ascent=" + r.metrics().ascent() + " here width=" + p.here().width()
                + " height=" + p.here().lineHeight() + " ascent=" + p.here().ascent());
          }
        }
      }
      Verdict verdict = stale > 0 ? Verdict.STALE_REFERENCE : differing > 0 ? Verdict.FONT_DIFFERENCE
          : unreferenced > 0 || raster ? Verdict.INCONCLUSIVE : Verdict.DEFECT;
      String environment = same == pairs.size() ? "all" : same == 0 ? "none" : "mixed";
      return new Comparison(pairs.size(), unreferenced, differing, environment, verdict,
          pairs.get(0).reference().sidecar(), List.copyOf(differences), raster);
    }

    /** The evidence fields: verdict, coverage, fingerprints of both sides, the reason and the first differences. */
    public String describe() {
      List<String> here = thisHostFingerprints();
      int total = referenced + unreferenced;
      String reason = switch (verdict) {
        case FONT_DIFFERENCE -> "this host measures " + differing + " of " + referenced + " referenced text runs "
            + "differently from the oracle host, in another font environment (" + unreferenced + " of " + total
            + " measurements had no reference): fonts differ for this text, and a defect is not ruled out";
        case DEFECT -> "every one of the " + total + " measurements used has a reference and this host measures each "
            + "exactly as the oracle host did: a font difference does not explain the failure";
        case INCONCLUSIVE -> raster
            ? "the referenced runs measure alike, but raster scores also depend on glyph shapes, which run metrics "
                + "do not cover"
            : "the " + referenced + " referenced runs measure alike, but " + unreferenced + " of " + total
                + " measurements had no reference: a font difference is not ruled out";
        case STALE_REFERENCE -> "this host has a sidecar host's font families and AWT font metrics but measures "
            + "referenced runs differently: the sidecar or JdkTextMeasurer changed";
      };
      return "fontClassification=" + verdict.label() + " measurements=" + total + " referenced=" + referenced
          + " unreferenced=" + unreferenced + " differing=" + differing + " sameFontEnvironment=" + sameEnvironment
          + " referenceHost=" + sidecar.host("id") + " referenceFontFamiliesHash=" + sidecar.host("fontFamiliesHash")
          + " referenceAwtFontMetricsHash=" + sidecar.host("awtFontMetricsHash") + " fontFamiliesHash=" + here.get(0)
          + " awtFontMetricsHash=" + here.get(1) + " reason=\"" + reason + "\""
          + (differences.isEmpty() ? "" : " " + String.join(" ", differences));
    }
  }

  /** The reference values as evidence fields: {@code reference width=… height=… ascent=… source=sidecar(…)}. */
  public static String referenceFields(References.Reference r, boolean withWidth) {
    return "reference" + (withWidth ? " width=" + r.metrics().width() : "") + " height=" + r.metrics().lineHeight()
        + " ascent=" + r.metrics().ascent() + " source=" + r.sidecar().label();
  }

  // ------------------------------------------------------------------ references across committed sidecars

  /**
   * The reference measurements of every bound run in the sidecars below some folders, looked up by text and font.
   * Only sidecars whose SVGs still have the recorded SHA-256 contribute.
   */
  public static final class References {
    /** No references: evidence reads as before the sidecar existed. */
    public static final References NONE = new References(Map.of(), Map.of(), List.of());

    /** One reference: a run's text, font and measurements, and the sidecar and image that hold them. */
    public record Reference(String text, FontSpec font, Metrics metrics, FontMetricsSidecar sidecar, String image) {
      /** The run of a bound image as a reference. */
      public static Reference of(Run run, Binding binding) {
        return new Reference(run.text(), run.font(), run.metrics(), binding.sidecar(), binding.image().name());
      }
    }

    private record Key(String text, FontSpec font) {}

    private final Map<Key, Reference> widths;
    private final Map<FontSpec, Reference> vertical;
    private final List<Reference> all;

    private References(Map<Key, Reference> widths, Map<FontSpec, Reference> vertical, List<Reference> all) {
      this.widths = widths;
      this.vertical = vertical;
      this.all = all;
    }

    /** The references of the sidecars in {@code official/} folders below these roots (missing roots are skipped). */
    public static References of(List<Path> roots) {
      Map<Key, Reference> widths = new HashMap<>();
      Map<FontSpec, Reference> vertical = new HashMap<>();
      List<Reference> all = new ArrayList<>();
      for (Path root : roots) {
        if (!Files.isDirectory(root)) {
          continue;
        }
        List<Path> files;
        try (Stream<Path> s = Files.walk(root)) {
          files = s.filter(p -> p.getFileName().toString().equals(FILE_NAME)
              && p.getParent().getFileName().toString().equals("official")).sorted().toList();
        } catch (IOException | RuntimeException e) {
          continue;
        }
        for (Path file : files) {
          FontMetricsSidecar sidecar;
          try {
            sidecar = read(file.getParent()).orElse(null);
          } catch (IOException | RuntimeException e) {
            continue;
          }
          if (sidecar == null) {
            continue;
          }
          for (Image image : sidecar.images()) {
            Binding b = bind(file.resolveSibling(image.name()), sidecar);
            if (!b.bound()) {
              continue;
            }
            for (Run run : image.runs()) {
              if (run.metrics() != null) {
                Reference ref = Reference.of(run, b);
                widths.putIfAbsent(new Key(run.text(), run.font()), ref);
                vertical.putIfAbsent(run.font(), ref);
                all.add(ref);
              }
            }
          }
        }
      }
      return new References(Map.copyOf(widths), Map.copyOf(vertical), List.copyOf(all));
    }

    /** The committed feature and publisher sidecars, read once on first use (relative to a module folder). */
    public static References committed() {
      return Committed.INSTANCE;
    }

    private static final class Committed {
      static final References INSTANCE = of(List.of(Path.of("..", "testdata", "features"),
          Path.of("..", "testdata", "publisher")));
    }

    /** Every reference, in sidecar, image and run order. */
    public List<Reference> all() {
      return all;
    }

    /** Whether there are no references at all. */
    public boolean isEmpty() {
      return widths.isEmpty() && vertical.isEmpty();
    }

    /** The reference for this exact text and font. */
    public Optional<Reference> width(String text, FontSpec font) {
      return Optional.ofNullable(widths.get(new Key(text, font)));
    }

    /** A reference for this font's line height and ascent (from any run in that font). */
    public Optional<Reference> vertical(FontSpec font) {
      return Optional.ofNullable(vertical.get(font));
    }
  }
}
