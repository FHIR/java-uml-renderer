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

import java.awt.GraphicsEnvironment;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.hl7.fhir.uml.text.BuiltInTextMeasurer;
import org.hl7.fhir.uml.text.FontSpec;
import org.hl7.fhir.uml.text.JdkTextMeasurer;
import org.hl7.fhir.uml.text.TextMeasurer;

/**
 * The identity of the host a corpus run was made on (decision 1397): the operating system and architecture, the JDK,
 * the font environment the JDK measures text with, and the oracle that made the official output. T0 and T1 depend on
 * none of them; the ratchet compares T2 only against a baseline recorded for the same {@code id}, and T3 also only on
 * the same raster host (decision 1391).
 *
 * <p>The id is {@code <os>-<arch>-<12 hex digits>}: a readable prefix and the start of a SHA-256 over the T2
 * determinants ({@link #ID_FIELDS}), one {@code key=value} line each: what decides how text is measured and laid out
 * (decision 1410). The OS version, the JDK version and the JDK vendor are recorded but not part of the id: an OS or
 * JDK update that leaves the font metrics alone is the same host; one that changes them changes
 * {@code fontMetricsHash} or {@code fontFamiliesHash}. The T3 raster host still compares those versions.
 */
public final class HostIdentity {

  /** The text measurement of a default run: the JDK's font system, so the output depends on the host's fonts. */
  public static final String FONT_METRICS_JDK = "jdk";

  /**
   * The text measurement of the opt-in corpus report mode ({@code -Dconformance.builtInFontMetrics=true}, decisions
   * 1396 and 1402): the tables bundled in the library, so the output is meant to be byte-identical on every host.
   */
  public static final String FONT_METRICS_BUILTIN = "builtin";

  /**
   * The T2 determinants, the fields the id is computed from, in this order (decision 1410): the OS name and
   * architecture, the JDK's font families and font metrics fingerprint, the font metrics mode, and the oracle's
   * version, OS name and fonts.
   */
  public static final List<String> ID_FIELDS = List.of("os", "arch", "fontFamiliesHash", "fontMetrics",
      "fontMetricsHash", "oracleVersion", "oracleOs", "oracleFontListHash");

  /** Recorded host fields that are not T2 determinants (the T3 raster host compares the versions, decision 1391). */
  public static final List<String> RECORDED_FIELDS = List.of("osVersion", "javaVendor", "javaVersion",
      "oracleOsDetail", "oracleJava");

  /**
   * The platform information an approved baseline must carry (decisions 1414 item 6, 1421): the id, the T2
   * determinants, the OS version and the JDK vendor and version. {@code merge_scorecards.py} refuses to approve a run
   * whose host block lacks one of them ({@code PLATFORM_FIELDS} there) or holds a field outside the id,
   * {@link #ID_FIELDS} and {@link #RECORDED_FIELDS}. Nothing names the user or the machine: no user name, home
   * directory or network name is read.
   */
  public static final List<String> PLATFORM_FIELDS = List.of("id", "os", "arch", "fontFamiliesHash", "fontMetrics",
      "fontMetricsHash", "oracleVersion", "oracleOs", "oracleFontListHash", "osVersion", "javaVendor", "javaVersion");

  /** Probe text: Latin letters in both cases, digits, punctuation, accented letters and a few common symbols. */
  static final String PROBE = "The quick brown fox jumps over the lazy dog. 0123456789 THE QUICK BROWN FOX "
      + "(){}[]<>:;,.!?\"'-_=+*/\\|@#$%&~ ÄÖÜäöüßéèçñ €£«»–—…";

  private HostIdentity() {
  }

  /**
   * The host block of a corpus scorecard: this JVM's identity plus the oracle facts gathered from the official
   * output's {@code oracle.json} files ({@code oracleVersion}; {@code oracleOs}, the system names only, such as
   * {@code Darwin}; {@code oracleOsDetail} with the release and machine; {@code oracleJava};
   * {@code oracleFontListHash}). Several values are joined with commas, as in the scorecard's {@code oracle} block.
   * The text measurement is the JDK's ({@link #FONT_METRICS_JDK}).
   */
  public static Map<String, Object> describe(String oracleVersion, String oracleOs, String oracleOsDetail,
      String oracleJava, String oracleFontListHash) {
    return describe(oracleVersion, oracleOs, oracleOsDetail, oracleJava, oracleFontListHash, false);
  }

  /**
   * As {@link #describe(String, String, String, String, String)}, for a run that measured with the built-in tables
   * when {@code builtInFontMetrics} is true: {@code fontMetrics} is then {@link #FONT_METRICS_BUILTIN} and
   * {@code fontMetricsHash} fingerprints the built-in measurer (the same value on every host). The mode is an id
   * field, so a built-in run never shares its id, and so never its baseline, with a JDK-measured run.
   */
  public static Map<String, Object> describe(String oracleVersion, String oracleOs, String oracleOsDetail,
      String oracleJava, String oracleFontListHash, boolean builtInFontMetrics) {
    Map<String, Object> h = new LinkedHashMap<>();
    h.put("os", System.getProperty("os.name"));
    h.put("osVersion", System.getProperty("os.version"));
    h.put("arch", System.getProperty("os.arch"));
    h.put("javaVendor", System.getProperty("java.vendor"));
    h.put("javaVersion", System.getProperty("java.runtime.version"));
    h.put("fontFamiliesHash", fontFamiliesHash());
    h.put("fontMetrics", builtInFontMetrics ? FONT_METRICS_BUILTIN : FONT_METRICS_JDK);
    h.put("fontMetricsHash",
        fontMetricsHash(builtInFontMetrics ? BuiltInTextMeasurer.instance() : new JdkTextMeasurer()));
    h.put("oracleVersion", oracleVersion);
    h.put("oracleOs", oracleOs);
    h.put("oracleOsDetail", oracleOsDetail);
    h.put("oracleJava", oracleJava);
    h.put("oracleFontListHash", oracleFontListHash);
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("id", id(h));
    out.putAll(h);
    return out;
  }

  /** The id of a host block: {@code <os>-<arch>-<12 hex digits>} over {@link #ID_FIELDS}. */
  public static String id(Map<String, Object> host) {
    StringBuilder canonical = new StringBuilder();
    for (String k : ID_FIELDS) {
      Object v = host.get(k);
      canonical.append(k).append('=').append(v == null ? "" : v).append('\n');
    }
    return slug(String.valueOf(host.get("os"))) + "-" + slug(String.valueOf(host.get("arch"))) + "-"
        + sha256(canonical.toString()).substring(0, 12);
  }

  /** Lower-case letters and digits only, runs of anything else as one hyphen ({@code Mac OS X} is {@code macosx}). */
  static String slug(String s) {
    String t = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
    return t.isEmpty() ? "unknown" : t;
  }

  /**
   * The installed font families as the JDK lists them (the same fingerprint the T3 raster host records as
   * {@code fontListHash}, decision 1371).
   */
  public static String fontFamiliesHash() {
    String[] names = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.ROOT);
    return UUID.nameUUIDFromBytes(String.join("\n", Arrays.stream(names).sorted().toList())
        .getBytes(StandardCharsets.UTF_8)).toString();
  }

  /**
   * A SHA-256 over what the renderer's text measurer reports for the logical fonts the diagrams use: the probe
   * text's width, the line height, ascent and descent for sans-serif, serif and monospace, plain, bold and italic,
   * at 13 and 14 px. Two hosts with the same value measure these fonts alike, whatever else they have installed.
   */
  public static String fontMetricsHash(TextMeasurer m) {
    StringBuilder b = new StringBuilder();
    for (String family : List.of("sans-serif", "serif", "monospace")) {
      for (double size : new double[] {13, 14}) {
        for (int style = 0; style < 3; style++) {
          FontSpec f = new FontSpec(family, size, style == 1, style == 2);
          b.append(family).append(' ').append(size).append(' ').append(style).append(' ')
              .append(m.width(PROBE, f)).append(' ').append(m.lineHeight(f)).append(' ')
              .append(m.ascent(f)).append(' ').append(m.descent(f)).append('\n');
        }
      }
    }
    return sha256(b.toString());
  }

  static String sha256(String s) {
    return sha256(s.getBytes(StandardCharsets.UTF_8));
  }

  /** The lower-case hex SHA-256 of some bytes. */
  public static String sha256(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
