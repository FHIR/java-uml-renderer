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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Input makers for the fuzz run (WP-7.2): mutations of an existing source (line, token and character level, edge
 * strings, nesting, huge counts) and small grammar-based generators for every family the library parses. Nothing here
 * knows what the renderer supports; a family that lands later only needs its statements added to {@link #FAMILIES}.
 * Every method is a pure function of the {@link Random} it is given, so a seed reproduces an input.
 */
final class FuzzInputs {

  /** Strings that break naive text handling. */
  static final String[] EDGE_STRINGS = {"\u0000", "\ud800", "\udc00", "\ud83d", "\ud83d\ude00", "\u202e", "\u202d",
      "\u2066", "\u2069", "\u200b", "\u200d", "\ufeff", "\uffff", "\ufffe", "\u0301\u0301\u0301\u0301", "\u0085",
      "\u2028", "\u2029", "\r", "\r\n", "\t", "\u000b", "\u000c", "\u001b[31m", "\\", "\\\\", "\\n", "\\u0041", "&", "&amp;",
      "&#0;", "&#x110000;", "<", ">", "\"", "'", "]]>", "<!--", "-->", "<script>alert(1)</script>",
      "<img src=x onerror=alert(1)>", "javascript:alert(1)", "data:text/html,x", "[[javascript:alert(1) x]]",
      "[[ java\tscript:alert(1)]]", "[[//evil.example/x y]]", "[[file:///etc/passwd]]", "[[#frag]]", "[[mailto:a@b c]]",
      "[[http://x.example/?a=1&b=<>\" label]]", "$", "%", "%%", "%date%", "%newline()", "%{", "}", "{", "{{", "}}", "[", "]",
      "<<", ">>", "<&", "<color:red>", "</color>", "<size:99999>", "<size:-5>", "<size:0>", "<font:x>", "<img:",
      "<img:http://x/y.png>", "<img:data:image/png;base64,AAAA>", "<code>", "<b><i><u><s><w>", "**", "//", "\"\"",
      "~~", "--", "__", "!", "!!", "@", "@startuml", "@enduml", "@startmindmap", "@startjson", "@endjson", "#", "##",
      "#red", "#zzz", "#1234567", "#ffffffff", "-1", "0", "1e308", "1e-320", "NaN", "Infinity", "2147483647",
      "-2147483648", "4294967296", "99999999999999999999", "0.0000000001", "\u00bd", "\u0663", "\u221e"};

  /** Statements from each family, for injecting across families and for the generators. */
  static final String[][] FAMILIES = {
      // sequence
      {"participant A", "participant \"Long name here\" as B", "actor C", "database D #pink", "A -> B : hi", "B --> A : ok",
          "A ->> B", "A -> A : self", "A ->x B", "A -\\ B : half", "[-> A : in", "A ->] : out", "activate A",
          "deactivate A", "destroy B", "alt cond", "else other", "end", "loop 3", "opt x", "par", "critical", "group g",
          "note left of A : note", "note over A, B : both", "rnote right of B\nmulti\nend note", "== sep ==", "...",
          "... delay ...", "|||", "||45||", "autonumber", "autonumber 10 5", "newpage", "newpage title", "title T",
          "header h", "footer f", "hide footbox", "box \"b\" #lightblue", "end box", "ref over A, B : see", "return x",
          "skinparam sequenceMessageAlign center", "autoactivate on", "create X", "A -> X", "== a ==\n== b =="},
      // activity
      {"start", "stop", "end", ":action;", ":multi\nline;", "if (c?) then (yes)", "else (no)", "endif", "elseif (x) then",
          "while (w?)", "endwhile", "repeat", "repeat while (r?)", "fork", "fork again", "end fork", "end merge",
          "split", "split again", "end split", "partition P {", "}", "|lane|", "note right: n", "floating note left: f",
          "detach", "kill", "#pink:colored;", ":a;\n:b;", "switch (s)", "case (1)", "endswitch", "label l", "goto l",
          "-> text;", "backward :b;", ":x|", ":y>", ":z]", ":w/", "<<stereo>>", "(A)", "break"},
      // mindmap / wbs
      {"* root", "** child", "*** grand", "**** great", "+ plus", "++ plus2", "- minus", "-- minus2", "*_ boxless",
          "**_ b2", "*[#red] coloured", "** <&star> icon", "left side", "right side", "** multi\n line", ":block\nof\ntext;",
          "<code>\ncode\n</code>", "* root\n** a\n** b", "+ r\n++ x\n+++ y", "caption c", "legend\nl\nend legend",
          "center footer f", "scale 2", "scale 1000", "<style>\nmindmapDiagram {\n  node { BackgroundColor red }\n}\n</style>"},
      // json / yaml
      {"{\"a\": 1}", "[1, 2, 3]", "{\"a\": {\"b\": [1, {\"c\": null}]}}", "\"str\"", "true", "null", "1.5e3",
          "{\"a\": \"\\u0041\\n\"}", "{\"k\": [[[[[]]]]]}", "a: 1", "b:\n  - x\n  - y", "c: {d: e}", "- 1\n- 2",
          "? k\n: v", "a: &x 1\nb: *x", "k: |\n  text\n  more", "k: >\n  folded", "'q': \"d\"", "---", "...",
          "#highlight \"a\"", "#highlight \"a\" / \"b\" <<h>>", "{\"a\":1,\"a\":2}", "{", "[", "}", "]"},
      // class / object / description / state / legacy
      {"class A", "class B extends A", "interface I", "abstract class C", "enum E {\n X\n Y\n}", "A <|-- B", "A *-- B",
          "A o-- B : label", "A --> B", "A ..> B", "A .. B", "A - B", "class K {\n  +field : int\n  -method()\n  {static} s\n}",
          "package p {\n class Q\n}", "namespace n {\n}", "note \"n\" as N", "note left of A : x", "A \"1\" -- \"*\" B",
          "object O", "object O {\n  a = 1\n}", "O1 --> O2", "map M {\n a => b\n}", "component C", "[Comp] --> [Other]",
          "node N", "cloud Cl", "database Db", "rectangle R {\n}", "usecase U", "(use) --> (case)", ":actor: --> (use)",
          "state S", "state S1 : desc", "[*] --> S", "S --> [*]", "state C {\n  [*] --> In\n}", "S1 -> S2 : ev", "--",
          "||", "state F <<fork>>", "state Ch <<choice>>", "(*) --> \"a\"", "\"a\" --> (*)", "--> [x] \"b\"", "if \"c\" then",
          "endif", "set namespaceSeparator ::", "left to right direction", "top to bottom direction", "hide empty members",
          "together {\n class T1\n class T2\n}"},
      // preprocessor, skinparam, style, creole, common commands
      {"!define X Y", "!define F(a) a a", "!$v = 1", "!$v = $v + 1", "!$s = \"str\"", "!if ($v == 1)", "!elseif (1)",
          "!else", "!endif", "!ifdef X", "!ifndef X", "!while $v < 3", "!endwhile", "!function $f($a)\n!return $a\n!endfunction",
          "!procedure $p()\n!endprocedure", "!unquoted procedure $u()\n!endprocedure", "!include a.iuml", "!include_once a.iuml",
          "!include_many a.iuml", "!includesub a.iuml!S", "!includeurl http://x.example/a", "!include <std/x>",
          "!theme plain", "!theme spacelab", "!theme nope", "!theme x from /tmp", "!pragma layout smetana", "!pragma teoz true",
          "!undef X", "!assert 1 == 1 : msg", "!log x", "!dump_memory", "!import x.zip", "!local $x = 1", "!final $y = 2",
          "!startsub S", "!endsub", "%strlen(\"a\")", "%substr(\"abc\", 1)", "%upper(\"a\")", "%call_user_func(\"$f\", 1)",
          "%eval(1 + 1)", "%getenv(\"HOME\")", "%file_exists(\"/etc/passwd\")", "%load_json(\"x\")", "%invoke_procedure(\"$p\")",
          "%size(\"a\")", "%random(5)", "%date()", "%now()", "%version()", "%newline()", "%true()", "%false()", "%not(1)",
          "%intval(\"x\")", "%string(1)", "%chr(65)", "%ord(\"A\")", "%dirpath()", "%filename()", "$x ?: 1",
          "skinparam handwritten true", "skinparam dpi 99999", "skinparam dpi 0", "skinparam dpi -3", "skinparam scale 1000",
          "skinparam wrapWidth 1", "skinparam maxMessageSize 1", "skinparam defaultFontSize 0", "skinparam defaultFontSize 9999",
          "skinparam defaultFontName \"\"", "skinparam backgroundColor #zzz", "skinparam monochrome true",
          "skinparam shadowing true", "skinparam roundCorner 99999", "skinparam padding -5", "skinparam svgLinkTarget _blank",
          "skinparam ParticipantFontSize 1", "skinparam sequence {\n ArrowColor red\n}", "skinparam {\n}", "skinparam",
          "<style>\nsequenceDiagram {\n  participant { LineColor red }\n}\n</style>", "<style>", "</style>",
          "scale 0", "scale -1", "scale 1e9", "scale 500 width", "scale 50 height", "scale max 100x100", "scale 2/0",
          "title **bold** //it// \"\"mono\"\" --del-- __u__ ~~w~~", "title <b><i>x", "header\nmulti\nend header",
          "legend right\nL\nend legend", "caption cap", "mainframe frame", "hide stereotype", "show footbox",
          "url of A is [[http://x.example/]]", "[[http://x.example/ tip{tt} label]]", "[[javascript:x()]]", "<&heart>",
          "<$sprite>", "sprite $s [2x2/16]\nFFFF\nFFFF\nend sprite", "!procedure $p()", "title\nline1\n----\nline2\n====\n.... \nend title",
          "* bullet", "# numbered", "|= h |= h2 |\n| a | b |", "<#red>|x|", "----", "====", "____", "....", "<U+1F600>",
          "&#9731;", "\\t", "%%", "\\u+0041", "left to right direction", "title " + "w".repeat(300)}};

  private static final String[] OPENERS = {"alt x\n", "loop x\n", "group g\n", "opt\n", "par\n", "box b\n", "if (c) then\n",
      "while (w)\n", "repeat\n", "fork\n", "partition p {\n", "{\n", "[\n", "state s {\n", "package p {\n", "class k {\n",
      "!if (1)\n", "!function $f()\n", "!procedure $p()\n", "!while 1\n", "<code>\n", "legend\n", "note left\n", "title\n",
      "<style>\n", "(((", "{{{{", "[[[[", "<b><i><u>", "\"\"", "**", "//", "<size:9>", "<color:red>"};
  private static final String[] STARTS = {"@startuml", "@startmindmap", "@startwbs", "@startjson", "@startyaml",
      "@startsalt", "@startgantt", "@startditaa", "@startdot", "@startlatex", "@startmath", "@startebnf",
      "@startregex", "@startnwdiag", "@startchronology", "@startuml(id=x)", "@startuml x.svg", "@startuml \"q\""};
  private static final String[] ENDS = {"@enduml", "@endmindmap", "@endwbs", "@endjson", "@endyaml", "@endsalt"};

  private FuzzInputs() {
  }

  static <T> T pick(Random r, T[] a) {
    return a[r.nextInt(a.length)];
  }

  static String statement(Random r) {
    String[] fam = pick(r, FAMILIES);
    return pick(r, fam);
  }

  /** A mutation of {@code source}: one to {@code 1 + maxOps} stacked operations. */
  static String mutate(Random r, String source, int maxOps) {
    String s = source;
    int ops = 1 + r.nextInt(Math.max(1, maxOps));
    for (int i = 0; i < ops; i++) {
      s = mutateOnce(r, s);
      if (s.length() > 400_000) {
        s = s.substring(0, 400_000);
      }
    }
    return s;
  }

  private static String mutateOnce(Random r, String s) {
    List<String> lines = new ArrayList<>(List.of(s.split("\n", -1)));
    int n = lines.size();
    int op = r.nextInt(30);
    switch (op) {
      case 0 -> {
        if (n > 1) {
          lines.remove(r.nextInt(n));
        }
      }
      case 1 -> {
        int i = r.nextInt(n);
        int k = 1 + r.nextInt(r.nextInt(8) == 0 ? 400 : 4);
        String line = lines.get(i);
        for (int j = 0; j < k; j++) {
          lines.add(i, line);
        }
      }
      case 2 -> {
        int i = r.nextInt(n);
        int j = r.nextInt(n);
        String t = lines.get(i);
        lines.set(i, lines.get(j));
        lines.set(j, t);
      }
      case 3 -> {
        return s.isEmpty() ? s : s.substring(0, r.nextInt(s.length()));
      }
      case 4 -> {
        int i = r.nextInt(n);
        int k = 1 + r.nextInt(3);
        for (int j = 0; j < k; j++) {
          lines.add(i, statement(r));
        }
      }
      case 5 -> {
        int i = r.nextInt(n);
        lines.add(i, pick(r, EDGE_STRINGS));
      }
      case 6 -> {
        int i = r.nextInt(n);
        String line = lines.get(i);
        int at = line.isEmpty() ? 0 : r.nextInt(line.length() + 1);
        lines.set(i, line.substring(0, at) + pick(r, EDGE_STRINGS) + line.substring(at));
      }
      case 7 -> {
        int i = r.nextInt(n);
        String line = lines.get(i);
        if (!line.isEmpty()) {
          int at = r.nextInt(line.length());
          lines.set(i, line.substring(0, at) + line.substring(at + 1));
        }
      }
      case 8 -> {
        int i = r.nextInt(n);
        String line = lines.get(i);
        if (!line.isEmpty()) {
          int at = r.nextInt(line.length());
          char c = r.nextInt(3) == 0 ? (char) r.nextInt(0x10000) : (char) (0x20 + r.nextInt(0x5f));
          lines.set(i, line.substring(0, at) + c + line.substring(at + 1));
        }
      }
      case 9 -> {
        // very long line
        int i = r.nextInt(n);
        String unit = r.nextBoolean() ? "x" : r.nextBoolean() ? "word " : lines.get(i);
        int k = 100 + r.nextInt(r.nextInt(6) == 0 ? 30_000 : 3_000);
        lines.set(i, lines.get(i) + unit.repeat(k / Math.max(1, unit.length())));
      }
      case 10 -> {
        // deep nesting
        int i = r.nextInt(n);
        String opener = pick(r, OPENERS);
        int k = 10 + r.nextInt(r.nextInt(6) == 0 ? 5_000 : 300);
        lines.add(i, opener.repeat(k));
      }
      case 11 -> {
        // numbers to extremes
        for (int t = 0; t < 8; t++) {
          int i = r.nextInt(n);
          String line = lines.get(i);
          String repl = line.replaceFirst("\\d+", pick(r, EDGE_STRINGS_NUM));
          if (!repl.equals(line)) {
            lines.set(i, repl);
            break;
          }
        }
      }
      case 12 -> {
        // swap two words in a line / replace a token with a token from elsewhere
        int i = r.nextInt(n);
        int j = r.nextInt(n);
        String[] a = lines.get(i).split(" ");
        String[] b = lines.get(j).split(" ");
        if (a.length > 0 && b.length > 0) {
          a[r.nextInt(a.length)] = b[r.nextInt(b.length)];
          lines.set(i, String.join(" ", a));
        }
      }
      case 13 -> {
        // duplicate a block of lines many times
        int i = r.nextInt(n);
        int len = Math.min(n - i, 1 + r.nextInt(6));
        List<String> block = new ArrayList<>(lines.subList(i, i + len));
        int k = 2 + r.nextInt(r.nextInt(5) == 0 ? 300 : 12);
        for (int j = 0; j < k; j++) {
          lines.addAll(i, block);
        }
      }
      case 14 -> {
        // change the block kind
        for (int i = 0; i < n; i++) {
          if (lines.get(i).startsWith("@start")) {
            lines.set(i, pick(r, STARTS));
            break;
          }
        }
      }
      case 15 -> {
        for (int i = 0; i < n; i++) {
          if (lines.get(i).startsWith("@end")) {
            lines.set(i, r.nextBoolean() ? pick(r, ENDS) : "");
            break;
          }
        }
      }
      case 16 -> {
        // indent / prefix a line
        int i = r.nextInt(n);
        lines.set(i, pick(r, new String[] {" ", "\t", "    ", "'", "/'", "'/", "\\", "&", "* ", "** ", "+ ", "- ", "!",
            "\u202e", "\u00a0", "\u3000"}).repeat(1 + r.nextInt(4)) + lines.get(i));
      }
      case 17 -> {
        // join lines with a continuation or CR
        if (n > 1) {
          int i = r.nextInt(n - 1);
          lines.set(i, lines.get(i) + pick(r, new String[] {"\\", "\r", "\u0000", " \\\n", ";", "\\n"}) + lines.get(i + 1));
          lines.remove(i + 1);
        }
      }
      case 18 -> {
        // keep only a random window of lines
        int i = r.nextInt(n);
        int len = 1 + r.nextInt(n - i);
        List<String> w = new ArrayList<>(lines.subList(i, i + len));
        lines.clear();
        lines.addAll(w);
      }
      case 19 -> {
        // huge repeat count of one injected statement
        int i = r.nextInt(n);
        String st = statement(r);
        int k = 50 + r.nextInt(r.nextInt(5) == 0 ? 3_000 : 400);
        lines.add(i, (st + "\n").repeat(k));
      }
      case 20 -> {
        // unbalanced quotes / brackets
        int i = r.nextInt(n);
        lines.set(i, lines.get(i) + pick(r, new String[] {"\"", "'", "[[", "]]", "{", "(", "<", "<<", "[", "\\", "%"}));
      }
      case 21 -> {
        // wrap whole source in another block header
        lines.add(0, pick(r, STARTS));
        lines.add(pick(r, ENDS));
      }
      case 22 -> {
        // empty out the text of a line
        lines.set(r.nextInt(n), "");
      }
      case 23 -> {
        // lone surrogates and invalid code points scattered
        int i = r.nextInt(n);
        String line = lines.get(i);
        StringBuilder b = new StringBuilder(line);
        int k = 1 + r.nextInt(6);
        for (int j = 0; j < k; j++) {
          b.insert(r.nextInt(b.length() + 1), (char) (0xd800 + r.nextInt(0x800)));
        }
        lines.set(i, b.toString());
      }
      case 24 -> {
        // macro blow-up seeds
        int i = r.nextInt(n);
        lines.add(i, "!define Z0 " + "x ".repeat(1 + r.nextInt(8)));
        for (int j = 1; j < 1 + r.nextInt(30); j++) {
          lines.add(i + j, "!define Z" + j + " Z" + (j - 1) + " Z" + (j - 1));
        }
        lines.add("Z" + (1 + r.nextInt(8)));
      }
      case 25 -> {
        int i = r.nextInt(n);
        lines.add(i, "!include " + pick(r, new String[] {"a.iuml", "../a.iuml", "/etc/passwd", "http://x.example/a",
            "<std/x>", "a.iuml!1", "a.iuml!S", "\u0000", "a b", "", "~/x", "C:\\x", "a.iuml\u202e", "x".repeat(2000)}));
      }
      case 26 -> {
        int i = r.nextInt(n);
        lines.set(i, new StringBuilder(lines.get(i)).reverse().toString());
      }
      case 27 -> {
        return s + s;
      }
      case 28 -> {
        return String.join("\n", lines).replace(r.nextBoolean() ? " " : ":", pick(r, EDGE_STRINGS));
      }
      default -> {
        return s.toUpperCase(java.util.Locale.ROOT).equals(s) ? s.toLowerCase(java.util.Locale.ROOT)
            : s.toUpperCase(java.util.Locale.ROOT);
      }
    }
    return String.join("\n", lines);
  }

  private static final String[] EDGE_STRINGS_NUM = {"0", "1", "-1", "2147483647", "2147483648", "99999999999999999999",
      "1000000", "65536", "255", "256", "100000", "0000", "9".repeat(40)};

  /** A generated source: one or more blocks, each from a random family's statements, with random nesting. */
  static String generate(Random r) {
    StringBuilder sb = new StringBuilder();
    int blocks = 1 + (r.nextInt(5) == 0 ? r.nextInt(3) : 0);
    for (int b = 0; b < blocks; b++) {
      int fam = r.nextInt(6);
      switch (fam) {
        case 0 -> sb.append("@startmindmap\n").append(tree(r, "*")).append("@endmindmap\n");
        case 1 -> sb.append("@startwbs\n").append(tree(r, r.nextBoolean() ? "*" : "+")).append("@endwbs\n");
        case 2 -> sb.append("@startjson\n").append(json(r, 0)).append("\n@endjson\n");
        case 3 -> sb.append("@startyaml\n").append(yaml(r, 0)).append("@endyaml\n");
        default -> {
          int family = r.nextInt(FAMILIES.length);
          sb.append(r.nextInt(8) == 0 ? pick(r, STARTS) : "@startuml").append('\n');
          int n = 1 + r.nextInt(r.nextInt(6) == 0 ? 60 : 12);
          for (int i = 0; i < n; i++) {
            String[] pool = r.nextInt(6) == 0 ? pick(r, FAMILIES) : FAMILIES[family];
            sb.append(pick(r, pool)).append('\n');
          }
          sb.append("@enduml\n");
        }
      }
    }
    return sb.toString();
  }

  private static String word(Random r) {
    int n = 1 + r.nextInt(r.nextInt(8) == 0 ? 80 : 8);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < n; i++) {
      sb.append(r.nextInt(12) == 0 ? pick(r, EDGE_STRINGS) : String.valueOf((char) ('a' + r.nextInt(26))));
    }
    return sb.toString();
  }

  private static String tree(Random r, String marker) {
    StringBuilder sb = new StringBuilder();
    int n = 1 + r.nextInt(r.nextInt(6) == 0 ? 120 : 15);
    int depth = 1;
    for (int i = 0; i < n; i++) {
      depth = Math.max(1, Math.min(depth + r.nextInt(3) - 1 + (r.nextInt(30) == 0 ? 40 : 0), 200));
      String m = r.nextInt(10) == 0 ? (marker.equals("*") ? "-" : "-") : marker;
      sb.append(m.repeat(depth)).append(r.nextInt(8) == 0 ? "_" : "").append(' ').append(word(r)).append('\n');
    }
    return sb.toString();
  }

  private static String json(Random r, int depth) {
    int k = depth > 6 ? r.nextInt(3) : r.nextInt(6);
    return switch (k) {
      case 0 -> String.valueOf(r.nextInt(1000) - 100);
      case 1 -> "\"" + word(r).replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
      case 2 -> r.nextBoolean() ? "true" : "null";
      case 3, 4 -> {
        StringBuilder sb = new StringBuilder("{");
        int n = r.nextInt(r.nextInt(8) == 0 ? 40 : 5);
        for (int i = 0; i < n; i++) {
          sb.append(i > 0 ? "," : "").append("\"k").append(i).append("\":").append(json(r, depth + 1));
        }
        yield sb.append('}').toString();
      }
      default -> {
        StringBuilder sb = new StringBuilder("[");
        int n = r.nextInt(r.nextInt(8) == 0 ? 40 : 5);
        for (int i = 0; i < n; i++) {
          sb.append(i > 0 ? "," : "").append(json(r, depth + 1));
        }
        yield sb.append(']').toString();
      }
    };
  }

  private static String yaml(Random r, int depth) {
    StringBuilder sb = new StringBuilder();
    int n = 1 + r.nextInt(r.nextInt(8) == 0 ? 30 : 5);
    String pad = "  ".repeat(depth);
    for (int i = 0; i < n; i++) {
      if (depth < 6 && r.nextInt(3) == 0) {
        sb.append(pad).append("k").append(i).append(":\n").append(yaml(r, depth + 1));
      } else if (r.nextInt(5) == 0) {
        sb.append(pad).append("- ").append(word(r)).append('\n');
      } else {
        sb.append(pad).append("k").append(i).append(": ").append(word(r)).append('\n');
      }
    }
    return sb.toString();
  }
}
