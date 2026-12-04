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
 * Input makers of the second fuzz round (decision 1347): statements and generators for the state and the legacy
 * (old syntax) activity families, and for the features added since round 1 (macros, the bundled libraries, sprites and
 * icons, Creole tables, notes, wrapping, the same-rank engine). Pure functions of the {@link Random} they are given.
 */
final class FuzzInputs2 {

  /** State diagram statements. */
  static final String[] STATE = {"state S", "state S1", "state S2", "state \"A long state name\" as L", "state C {",
      "state D {", "state Con {", "}", "}", "}", "[*] --> S", "S --> [*]", "[*] --> S1", "S1 --> S2", "S2 --> S1 : back",
      "S1 -> S2 : ev", "S1 -up-> S2", "S1 -left-> S2 : l", "S1 -right-> S", "S1 -down-> S", "S1 -[#red,dashed]-> S2",
      "S1 -[hidden]-> S2", "S1 -[bold]-> S2 : x", "S1 --> S1 : self", "S1 --> S1", "S : desc line", "S : \\n",
      "S1 : entry / act", "state F <<fork>>", "state J <<join>>", "state Ch <<choice>>", "state E <<end>>",
      "state St <<start>>", "state EP <<entryPoint>>", "state XP <<exitPoint>>", "state IP <<inputPin>>",
      "state OP <<outputPin>>", "state EC <<expansionInput>>", "state H <<history>>", "state H2 <<history*>>", "[H] --> S",
      "[H*] --> S", "C.In --> S", "S --> C.Out", "C --> D", "D --> C", "C --> C", "--", "||", "state a.b.c", "a.b.c --> S",
      "state a.b.d {", "S --> a.b.c", "state S #red;line:blue;text:white", "state S ##[bold]green", "state S #palegreen",
      "state S #zzz", "state S <<c1>>", "state S <<c1>> #red", "state S as T", "state S1 as", "state", "state {", "state \"\"",
      "S --> ", "--> S", "S -->", "S1 --> S2 --> S", "S1 --> S2 : <b>b</b> <i>i</i> <color:red>c</color>",
      "S1 --> S2 : <back:#aabbcc>hi</back>", "S1 --> S2 : <size:99999>x</size>", "S1 --> S2 : <img:x.png>",
      "S1 --> S2 : <$sp>", "S1 --> S2 : <&star>", "S1 --> S2 : \\n\\n\\n", "note left of S : n", "note right of S1\nmulti\nline\nend note",
      "note top of S : t", "note bottom of C : b", "note on link : on link", "note on link #pink\ntext\nend note",
      "note as N1\nfloating\nend note", "N1 .. S", "N1 --> S", "note \"inline\" as N2", "floating note left : f",
      "hide empty description", "hide footbox", "hide stereotype", "show S", "scale 2", "scale 1000", "scale 0.01",
      "scale 200 width", "scale 50 height", "scale max 100x100", "skinparam dpi 9999999", "skinparam dpi 0", "skinparam wrapWidth 1",
      "skinparam wrapWidth 99999999", "skinparam maxMessageSize 1", "skinparam defaultFontSize 0",
      "skinparam defaultFontSize 99999", "skinparam state {\n BackgroundColor red\n}", "skinparam stateBorderColor #zzz",
      "skinparam RoundCorner 99999", "skinparam padding 99999", "skinparam linetype ortho", "skinparam linetype polyline",
      "skinparam nodesep 99999", "skinparam ranksep 99999", "skinparam shadowing true", "skinparam handwritten true",
      "left to right direction", "top to bottom direction", "title T", "title\n**big**\nend title", "header h",
      "footer f", "legend\nL\nend legend", "caption c", "mainframe m", "<style>\nstateDiagram {\n state { BackgroundColor red }\n}\n</style>",
      "S --> S2 #line:red;line.dashed", "S1 --> S2 : a\\nb\\nc", "state S1 {\n [*] --> I\n I --> [*]\n}",
      "state C {\n state A\n --\n state B\n}", "state C1 {\n C1S --> C2S\n}\nC1S --> S", "S : a\nS : b\nS : c",
      "state S1 : a\nstate S1 : b", "S1 --> S2\nS1 --> S2\nS1 --> S2", "S1 --> S2 : \u202eRTL", "S1 --> S2 : \u200b\u200b",
      "S1 --> S2 : \u00a0\u00a0\u00a0", "state \u00a0 as NB", "state \"\ud83d\" as SU", "[[http://x.example/ tip]] S",
      "S --> S2 [[http://x.example/]]", "state S [[javascript:x()]]", "!theme plain", "!theme spacelab", "state S: x",
      "state S{", "state S {}", "state S {{", "S -> S2 -> S3", "S1 <-- S2", "S1 <--> S2", "S1 -- S2", "S1 ..> S2", "S1 --| S2",
      "(*) --> S", "[*]", "[*] [*]", "[*]-->[*]", "[*] --> [*]"};

  /** Legacy (old syntax) activity statements. */
  static final String[] LEGACY = {"(*) --> \"A\"", "(*) --> \"B\"", "\"A\" --> \"B\"", "\"B\" --> \"C\"",
      "\"A\" -->[label] \"B\"", "\"A\" -->[<color:red>label</color>] \"B\"", "--> \"C\"", "-->[l] \"D\"",
      "--> (*)", "\"A\" --> (*)", "(*) --> (*)", "(*)", "(*top) --> \"x\"", "(*) -up-> \"x\"", "\"A\" -up-> \"B\"",
      "\"A\" -left-> \"B\"", "\"A\" -right-> \"B\"", "\"A\" -down-> \"B\"", "\"A\" -[#red]-> \"B\"",
      "\"A\" -[hidden]-> \"B\"", "\"A\" -[bold,#blue]-> \"B\"", "A --> B", "A as a1 --> \"x\" as x1",
      "\"x\" as y --> y", "\"A\" --> \"A\"", "if \"cond\" then", "if \"c2\" then", "if \"cond\" as c then", "else",
      "else if \"x\" then", "elseif \"y\" then", "endif", "endif", "endif", "-->[yes] \"Y\"", "-->[no] \"N\"", "if \"c\" then\n-->[yes] \"Y\"\nelse\n-->[no] \"N\"\nendif",
      "partition P {", "partition \"Long name\" #pink {", "}", "}", "partition Q {\n\"a\" --> \"b\"\n}", "package K {", "rectangle R {",
      "===B1===", "===B1=== --> \"X\"", "--> ===B2===", "\"A\" --> ===B1===", "===B1=== --> ===B2===", "===B1===\n===B1===",
      "====", "===", "= = =", "note right: n", "note left: n", "note top: n", "note bottom: n", "note right of \"A\"\nm\nend note",
      "note left of \"A\" : x", "note \"n\" as N", "note as N3\nx\nend note", "N3 .. \"A\"", "floating note left: f", "\"A\" as",
      "\"\" --> \"\"", "\" --> \"", "-->", "--> ", "\"A\" -->", "\"A\" --", "(*) -->", "[label]", "[l] \"x\"",
      "\"A\" -->[] \"B\"", "\"A\" -->[[http://x.example/ t] \"B\"", "\"A\" --> \"B\" [[javascript:x()]]", "skinparam dpi 9999999",
      "skinparam ArrowFontSize 0", "skinparam ActivityFontSize 99999", "skinparam wrapWidth 1", "skinparam maxMessageSize 1",
      "skinparam activity {\n BackgroundColor red\n}", "skinparam ActivityDiamondBackgroundColor #zzz", "scale 1000",
      "scale 0.01", "scale 200 width", "scale max 100x100", "hide footbox", "left to right direction",
      "title T", "header h", "footer f", "legend\nL\nend legend", "mainframe m", "\"a\\nb\\nc\" --> \"d\"",
      "\"<b>b</b>\" --> \"<i>i</i>\"", "\"<size:99999>x\" --> \"y\"", "\"<img:x.png>\" --> \"y\"", "\"<&star>\" --> \"y\"",
      "\"\u202eRTL\" --> \"\u200b\"", "\"\u00a0\" --> \"\u00a0\u00a0\"", "\"\ud83d\" --> \"\ude00\"", "\"\ud83d\ude00\" --> \"x\"",
      "\"A\" --> \"B\"\n\"A\" --> \"B\"\n\"A\" --> \"B\"", "\"A\" --> \"B\" : x", "\"A\" --> \"B\"\n--> \"C\"\n--> \"D\"\n--> (*)",
      "(*) --> if \"c\" then", "--> if \"c\" then", "\"A\" --> if \"c\" then", "if \"c\" then\nif \"d\" then\nendif\nendif",
      "start", "stop", ":a;", "!theme plain", "<<stereo>>", "\"A\" <<s>> --> \"B\"", "\"A\" #red --> \"B\" #green",
      "\"A\" --> \"B\" #line:red"};

  /** Constructs added since round 1: macros, libraries, sprites and icons, tables, notes, wrapping, same-rank. */
  static final String[] FEATURES = {"!procedure $p($a)\nS1 --> $a\n!endprocedure", "$p(\"X\")", "$p(\"X\", \"Y\")", "$p()",
      "!function $f($a, $b=2)\n!return $a + $b\n!endfunction", "state $f(1)", "!$n = $f(\"a\", \"b\")", "!$n = %strlen(\"x\")",
      "!if (%strlen(\"x\") == 1)\nstate Q\n!else\nstate R\n!endif", "!global $g = \"x\"", "!global $g ?= 1",
      "!option x", "!unquoted procedure $u($x)\n!endprocedure", "$u(a b c)", "%date(\"yyyy\")", "%date()", "%date(\"\")",
      "%date(\"'''\")", "%date(\"dd MMMM yyyy HH:mm:ss.SSS Z XXX\")", "%mod(1, 0)", "%intval(\"99999999999999999999\")", "%substr(\"abc\", -5, 99999999999)",
      "%upper(%lower(%string(1)))", "%strlen(\"\ud83d\")", "!include <archimate/Archimate>", "!include <archimate/Nope>",
      "!include <archimate/Archimate>\nArchimate_Business_Actor(a, \"x\")", "!include <material/ic_add>", "!include <C4/C4>",
      "!include <archimate/Archimate>\nRel_Flow(a, b, \"x\")", "!include_many <archimate/Archimate>", "!includeurl <archimate/Archimate>",
      "!include <archimate/Archimate>\n!include <archimate/Archimate>", "!includesub <archimate/Archimate>!X",
      "sprite $a [4x4/16]\n0123\n4567\n89AB\nCDEF\nend sprite", "sprite $b [2x2/16] FFFFFFFF", "sprite $c <svg viewBox=\"0 0 10 10\"><rect width=\"10\" height=\"10\"/></svg>",
      "sprite $d <svg width=\"99999999\" height=\"1\"><path d=\"M0 0L1 1L2 2\"/></svg>", "sprite $e <svg>" + "<g>".repeat(50) + "</svg>",
      "sprite $f [100000x100000/16]\nFF\nend sprite", "sprite $g [0x0/16]\nend sprite", "sprite $h [2x2/4]\n12\n34\nend sprite",
      "sprite $i [2x2/8z] AAAA", "sprite $j [2x2/16z] eNpjYAAAAAIAAQ==", "sprite $k", "sprite", "sprite $ [1x1/16] F",
      "S1 : <$a> text", "S1 : <$a{scale=99999}>", "S1 : <$a,scale=0>", "S1 : <$a,scale=-1>", "S1 : <$nope>", "S1 : <$a,scale=1e308>",
      "S1 : <&star> t", "S1 : <&nope>", "S1 : <&star,scale=9999>", "S1 : <&star,color=red>", "S1 : <&\u0000>", "S1 : <&" + "x".repeat(200) + ">",
      "state S <<$a>>", "state S <<$a>> #red", "S1 --> S2 : <$a><$a><$a><$a>", "title <$a> <&star>", "note left : <$a>\n<&star>",
      "\"<$a>\" --> \"<&star>\"", "|= a |= b |\n| c | d |", "S : |= a |= b |\n| c | d |", "note left of S\n|= a |= b |\n| <b>c | <&star> |\n| d | \u202e |\nend note",
      "note left of S\n| a | b |\n| c |\nend note", "note left of S\n|\n|||\n| | |\nend note", "note left of S\n<#red>| x |\n|<#blue,#green> y |\nend note",
      "note left of S\n|=|=|\n|<size:99>x|\nend note", "note left of S\n" + "| a ".repeat(500) + "|\nend note",
      "note left of S\n* a\n** b\n*** c\n# d\n## e\n----\n====\n....\nend note", "note left of S\n<code>\n<b>x\nend note",
      "note left of S\n<code>\nx\n</code>\n<code>\nend note", "note left of S\n\\n\\n\\n\nend note", "note left of S\n<img:data:image/png;base64,AAAA>\nend note",
      "S1 --> S2 : {rank=same}", "S1 -[hidden]-> S2\nS2 -[hidden]-> S3", "S1 -[norank]-> S2", "S1 -[#red,thickness=99999]-> S2", "S1 -[#red,thickness=-1]-> S2",
      "S1 -[dotted,#zzz,bold]-> S2", "S1 -[[http://x.example/]]-> S2", "S1 -\"-> S2", "S1 -[ -> S2", "S1 -]-> S2", "S1 ---------------------------------------------------------> S2",
      "S1 -" + "-".repeat(4000) + "> S2", "S1 -up" + "-".repeat(500) + "> S2", "S1 -[hidden]" + "-".repeat(4000) + "> S2", "together {\nS1\nS2\n}", "together {\nstate X\ntogether {\n}\n}",
      "S1 -[hidden]-> S2\nS2 -[hidden]-> S1", "S1 -[hidden]-> S1", "note left of S1\nn\nend note\nnote right of S1\nn\nend note\nnote top of S1\nn\nend note\nnote bottom of S1\nn\nend note",
      "note left of S1 : " + "w ".repeat(500), "note left of S1 : " + "w".repeat(5000), "skinparam wrapWidth 10\nnote left of S1 : " + "w ".repeat(500),
      "skinparam wrapWidth 5\nS1 --> S2 : " + "w ".repeat(500), "skinparam maxMessageSize 5\nS1 --> S2 : a b c d e f g h", "skinparam wrapWidth -5", "skinparam wrapWidth 0",
      "skinparam wrapWidth abc", "skinparam wrapWidth 1e308", "skinparam wrapWidth 4294967296", "skinparam wrapWidth 300\nS1 : <img:x.png> a b c d e f g", "S1 : <b>" + "x ".repeat(1000),
      "<<\u202e>>", "\u200d\u200d\u200d", "\u2066x\u2069", "S1 --> S2 : \u0e01\u0e33\u0e33\u0e33\u0e33\u0e33", "S1 --> S2 : \u0645\u0631\u062d\u0628\u0627 hello \u05e9\u05dc\u05d5\u05dd",
      "S1 --> S2 : \ud83d\udc68\u200d\ud83d\udc69\u200d\ud83d\udc67\u200d\ud83d\udc66", "S1 --> S2 : \ud83c\uddfa\ud83c\uddf8", "S1 --> S2 : e\u0301\u0301\u0301\u0301\u0301\u0301",
      "S1 --> S2 : \u1100\u1161\u11a8", "S1 --> S2 : \u00ad\u00ad\u00ad", "S1 --> S2 : \ufe0f\ufe0f", "S1 --> S2 : \u3000\u3000", "S1 --> S2 : \ud800\udc00", "S1 --> S2 : \udbff\udfff",
      "S1 --> S2 : \u0000", "S1 --> S2 : \ufffe\uffff", "S1 --> S2 : \u0085\u2028\u2029", "A -> B : <size:99999999999>x", "<size:2147483648>x"};

  private static final String[] OPENERS = {"state s {\n", "state s <<fork>> {\n", "partition p {\n", "package p {\n", "if \"c\" then\n",
      "if \"c\" then\n-->[yes] \"A\"\nelse\n", "note left of S\n", "note left\n", "legend\n", "title\n", "!procedure $p()\n", "!function $f()\n",
      "sprite $s <svg>", "<style>\n", "state s {\n--\n", "state s {\nstate t {\n", "partition \"p\" {\nif \"c\" then\n", "{\n", "(", "\"", "[", "[["};

  private FuzzInputs2() {
  }

  private static <T> T pick(Random r, T[] a) {
    return a[r.nextInt(a.length)];
  }

  /** A statement from one of the pools of this round. */
  static String statement(Random r) {
    return switch (r.nextInt(5)) {
      case 0 -> pick(r, STATE);
      case 1 -> pick(r, LEGACY);
      case 2 -> pick(r, FEATURES);
      case 3 -> pick(r, STATE);
      default -> pick(r, LEGACY);
    };
  }

  /** A mutation of {@code source}: the stock operations plus statements and nesting of this round's pools. */
  static String mutate(Random r, String source) {
    String s = FuzzInputs.mutate(r, source, 4);
    int extra = r.nextInt(4);
    for (int e = 0; e < extra; e++) {
      List<String> lines = new ArrayList<>(List.of(s.split("\n", -1)));
      int at = r.nextInt(lines.size());
      switch (r.nextInt(6)) {
        case 0, 1 -> {
          int k = 1 + r.nextInt(3);
          for (int j = 0; j < k; j++) {
            lines.add(at, statement(r));
          }
        }
        case 2 -> lines.add(at, pick(r, OPENERS).repeat(5 + r.nextInt(r.nextInt(5) == 0 ? 3000 : 120)));
        case 3 -> {
          String st = statement(r);
          lines.add(at, (st + "\n").repeat(20 + r.nextInt(r.nextInt(5) == 0 ? 2000 : 200)));
        }
        case 4 -> lines.add(at, pick(r, FuzzInputs.EDGE_STRINGS) + pick(r, STATE) + pick(r, FuzzInputs.EDGE_STRINGS));
        default -> {
          int i = r.nextInt(lines.size());
          lines.set(i, lines.get(i).replace("-->", pick(r, new String[] {"-[hidden]->", "-up->", "-left->", "->", "<-",
              "-[#red]->", "--", "..>"})));
        }
      }
      s = String.join("\n", lines);
      if (s.length() > 400_000) {
        s = s.substring(0, 400_000);
      }
    }
    return s;
  }

  /** Label text: Creole, sprites, icons, wrapping and the awkward Unicode of decision 1327 and 1347. */
  static final String[] TEXTS = {"plain", "two words", "<b>bold</b> <i>it</i> <u>u</u> <s>s</s> <w>w</w> ", "<color:red>c</color>",
      "<back:#ccc>b</back>", "<size:20>big</size>", "<size:0>zero</size>", "<size:99999>huge</size>", "<size:-5>neg</size>",
      "<font:monospaced>m</font>", "\\n", "a\\nb\\nc", "a\\\\nb", "<$a>", "<$a,scale=3>", "<$a,scale=0>", "<$nope>", "<&star>",
      "<&star,scale=4,color=red>", "<&nope>", "<&star><&star><&star><&star><&star><&star><&star><&star>", "<$a><$a><$a><$a><$a><$a>", "<img:x.png>",
      "<img:data:image/png;base64,AAAA>", "**b** //i// \"\"m\"\" --d-- __u__ ~~w~~", "[[http://x.example/ tip]] link",
      "[[javascript:x()]] bad", "[[#frag]]", "<U+1F600>", "&#9731;", "%date()", "%date(\"yyyy-MM-dd\")", "%strlen(\"abc\")",
      "‮RTL‬", "⁦iso⁩", "مرحبا hello שלום", "กำำำ", "각",
      "😀", "👨‍👩‍👧", "🇺🇸", "é́́́́", "​​​",
      "‍", "   ", "a b c", "­­", "　", "️", "\u0000", "￾￿", "\u0085", "  ", "\ud83d", "\ude00",
      "x".repeat(300), "word ".repeat(100), "é".repeat(500), "😀".repeat(200), "‮".repeat(100), "<b>".repeat(200) + "x",
      "<size:9>".repeat(100) + "x", "<color:red>".repeat(100) + "x", "|= a |= b |", "<#red>|x|", "* a\\n** b", "----", "====", "....", "\\t\\t", "\\\\",
      "%newline()", "<code>x</code>", "<<‮>>", "$x", "${x}", "%%", "&", "&amp;", "<", ">", "\"", "'", "]]>", "<script>x</script>",
      "<img src=x onerror=alert(1)>"};

  /** Definitions that go before the diagram: sprites, macros, libraries, settings. */
  static final String[] PREAMBLES = {"sprite $a <svg viewBox=\"0 0 10 10\"><rect width=\"10\" height=\"10\" fill=\"red\"/><circle r=\"3\"/></svg>",
      "sprite $a <svg width=\"20\" height=\"20\"><path d=\"M0 0L10 10L20 0Z\"/></svg>",
      "sprite $a <svg width=\"20\" height=\"20\"><g><g><g><g><g><g><g><g><g><g><g><g><g></g></g></g></g></g></g></g></g></g></g></g></g></g></svg>",
      "sprite $a <svg viewBox=\"0 0 5 5\"><path d=\"" + "M0 0L1 1".repeat(3000) + "\"/></svg>",
      "!include <archimate/Archimate>", "!procedure $p($a)\nstate $a\n!endprocedure", "!function $f($a, $b=2)\n!return $a + $b\n!endfunction",
      "!$n = %strlen(\"abc\")", "!$s = \"x\"", "!if (%strlen(\"x\") == 1)\n!$q = 1\n!else\n!$q = 2\n!endif", "!define Z x x", 
      "skinparam wrapWidth 5", "skinparam wrapWidth 1", "skinparam wrapWidth 99999999", "skinparam wrapWidth 4294967296", "skinparam wrapWidth -5", "skinparam wrapWidth 1e308",
      "skinparam maxMessageSize 1", "skinparam defaultFontSize 0", "skinparam defaultFontSize 99999", "skinparam defaultFontSize 0.0001", "skinparam dpi 9999999",
      "skinparam dpi 0", "skinparam dpi 1", "skinparam roundCorner 99999", "skinparam padding 99999", "skinparam nodesep 99999", "skinparam ranksep 99999",
      "skinparam linetype ortho", "skinparam shadowing true", "skinparam handwritten true", "skinparam monochrome true", "skinparam backgroundColor #zzz",
      "scale 2", "scale 1000", "scale 1000000000", "scale 0.000000001", "scale 200 width", "scale 50 height", "scale max 100x100", "scale 99999 width",
      "left to right direction", "top to bottom direction", "hide empty description", "hide footbox", "title T", "title <$a> <&star>", "header h", "footer f",
      "legend\nL\nend legend", "caption c", "mainframe m", "!theme plain", "!theme spacelab", "<style>\nstateDiagram {\n state { BackgroundColor red }\n}\n</style>",
      "skinparam state {\n BackgroundColor red\n BorderColor #zzz\n}", "skinparam activity {\n BackgroundColor red\n}", "skinparam ArrowFontSize 0",
      "skinparam ArrowFontSize 99999"};

  /** Definitions that the library refuses (an error or a warning for the whole diagram). */
  static final String[] BAD_PREAMBLES = {"sprite $a <svg viewBox=\"0 0 99999999 1\"><rect/></svg>",
      "sprite $a [100000x100000/16]\nFF\nend sprite", "sprite $a [0x0/16]\nend sprite", "sprite $a [2x2/16]\nF0\n0F\nend sprite", "!include <archimate/Nope>",
      "!include <material/ic_add>", "!include <C4/C4>", "!define F(a) a a", "!theme nope", "!include a.iuml"};

  /** Multi-line note bodies. */
  static final String[] NOTE_BODIES = {"a\nb\nc", "|= a |= b |\n| c | d |", "|= a |= b |\n| <b>c | <&star> |\n| d | ‮ |", "| a | b |\n| c |",
      "|\n|||\n| | |", "<#red>| x |\n|<#blue,#green> y |", "|=|=|\n|<size:99>x|", "| a ".repeat(300) + "|", ("| a | b |\n").repeat(300),
      "* a\n** b\n*** c\n# d\n## e\n----\n====\n....", "<code>\nx\n</code>", "<code>\n<b>x", "\\n\\n\\n", "<img:data:image/png;base64,AAAA>",
      "<$a> <&star> text", "word ".repeat(400), "x".repeat(4000), ("line\n").repeat(300), "\n\n\n", " \n \n ", "‮\nabc\n⁦x⁩"};

  private static String name(Random r, int k) {
    return switch (r.nextInt(r.nextInt(12) == 0 ? 8 : 3)) {
      case 0, 1, 2 -> "S" + r.nextInt(k);
      case 3 -> "Long" + "x".repeat(1 + r.nextInt(200)) + r.nextInt(k);
      case 4 -> "Été" + r.nextInt(k);
      case 5 -> "N B" + r.nextInt(k);
      case 6 -> "م" + r.nextInt(k);
      default -> "a." + "b.".repeat(r.nextInt(8)) + "c" + r.nextInt(k);
    };
  }

  private static String flat(Random r, int k) {
    String n = name(r, k);
    return n.contains(".") ? "S" + r.nextInt(k) : n;
  }

  private static String text(Random r) {
    return r.nextInt(5) == 0 ? pick(r, TEXTS) + pick(r, TEXTS) : pick(r, TEXTS);
  }

  private static void preamble(Random r, StringBuilder sb) {
    int n = r.nextInt(4);
    for (int i = 0; i < n; i++) {
      sb.append(pick(r, r.nextInt(25) == 0 ? BAD_PREAMBLES : PREAMBLES)).append('\n');
    }
    if (r.nextInt(3) == 0) {
      sb.append("sprite $a <svg viewBox=\"0 0 10 10\"><rect width=\"10\" height=\"10\" fill=\"red\"/></svg>\n");
    }
  }

  private static final String[] STATE_ARROWS = {"-->", "-->", "-->", "->", "-up->", "-down->", "-left->", "-right->", "-[#red,dashed]->",
      "-[hidden]->", "-[bold]->", "--->", "---->", "-up-->", "<-", "<--", "..>"};

  /** A generated state diagram that mostly parses: nested composites, regions, notes, labels from {@link #TEXTS}. */
  static String generateState(Random r) {
    StringBuilder sb = new StringBuilder("@startuml\n");
    preamble(r, sb);
    int k = 2 + r.nextInt(r.nextInt(6) == 0 ? 120 : 10);
    int maxDepth = r.nextInt(10) == 0 ? 60 : 1 + r.nextInt(6);
    int n = 1 + r.nextInt(r.nextInt(6) == 0 ? 300 : 30);
    int depth = 0;
    for (int i = 0; i < n; i++) {
      int c = r.nextInt(100);
      if (c < 1) {
        sb.append(pick(r, STATE)).append('\n');
      } else if (c < 16) {
        sb.append("state ").append(name(r, k)).append(r.nextInt(4) == 0 ? " <<" + pick(r, new String[] {"fork", "join", "choice", "end", "start",
            "entryPoint", "exitPoint", "history", "c1"}) + ">>" : "").append(r.nextInt(5) == 0 ? " #" + pick(r, new String[] {"red", "pink;line:blue",
            "palegreen;text:white", "zzz", "aaa;line.dashed;line.bold"}) : "").append('\n');
      } else if (c < 22 && depth < maxDepth) {
        sb.append("state ").append(name(r, k)).append(" {\n");
        depth++;
      } else if (c < 30 && depth > 0) {
        sb.append("}\n");
        depth--;
      } else if (c < 34 && depth > 0) {
        sb.append(r.nextBoolean() ? "--" : "||").append('\n');
      } else if (c < 62) {
        String a = r.nextInt(8) == 0 ? "[*]" : flat(r, k);
        String b = r.nextInt(8) == 0 ? "[*]" : flat(r, k);
        sb.append(a).append(' ').append(pick(r, STATE_ARROWS)).append(' ').append(b);
        if (r.nextInt(2) == 0) {
          sb.append(" : ").append(text(r));
        }
        sb.append('\n');
      } else if (c < 72) {
        sb.append(flat(r, k)).append(" : ").append(text(r)).append('\n');
      } else if (c < 80) {
        String pos = pick(r, new String[] {"left", "right", "top", "bottom"});
        if (r.nextBoolean()) {
          sb.append("note ").append(pos).append(" of ").append(flat(r, k)).append(" : ").append(text(r)).append('\n');
        } else {
          sb.append("note ").append(pos).append(" of ").append(flat(r, k)).append('\n').append(pick(r, NOTE_BODIES))
              .append("\nend note\n");
        }
      } else if (c < 83) {
        sb.append(r.nextBoolean() ? "note on link : " + text(r) : "note on link\n" + pick(r, NOTE_BODIES) + "\nend note").append('\n');
      } else if (c < 86) {
        int nn = i;
        sb.append("note as N").append(nn).append('\n').append(pick(r, NOTE_BODIES)).append("\nend note\nN").append(nn)
            .append(" --> ").append(name(r, k)).append('\n');
      } else if (c < 92) {
        sb.append(pick(r, r.nextInt(25) == 0 ? BAD_PREAMBLES : PREAMBLES)).append('\n');
      } else if (c < 99) {
        sb.append("state \"").append(text(r).replace("\"", "'")).append("\" as ").append(name(r, k)).append('\n');
      } else {
        sb.append(FuzzInputs.statement(r)).append('\n');
      }
    }
    if (r.nextInt(6) != 0) {
      sb.append("}\n".repeat(depth));
    }
    if (r.nextInt(5) != 0) {
      sb.append("@enduml\n");
    }
    return sb.toString();
  }

  private static final String[] LEGACY_ARROWS = {"-->", "-->", "-->", "->", "-up->", "-down->", "-left->", "-right->", "-[#red]->",
      "-[hidden]->", "-[bold,#blue]->", "--->", "---->"};

  /** A generated legacy activity diagram that mostly parses: if/else chains, partitions, bars, notes, labels. */
  static String generateLegacy(Random r) {
    StringBuilder sb = new StringBuilder("@startuml\n");
    preamble(r, sb);
    int k = 2 + r.nextInt(r.nextInt(6) == 0 ? 120 : 10);
    int maxDepth = r.nextInt(10) == 0 ? 60 : 1 + r.nextInt(6);
    int n = 1 + r.nextInt(r.nextInt(6) == 0 ? 300 : 30);
    // each open construct is 'i' (if) or 'p' (partition)
    StringBuilder open = new StringBuilder();
    sb.append("(*) --> \"").append(r.nextInt(5) == 0 ? text(r) : "A").append("\"\n");
    for (int i = 0; i < n; i++) {
      int c = r.nextInt(100);
      String act = "\"" + (r.nextInt(3) == 0 ? text(r).replace("\"", "'") : "A" + r.nextInt(k)) + "\"";
      if (c < 1) {
        sb.append(pick(r, LEGACY)).append('\n');
      } else if (c < 30) {
        sb.append(pick(r, LEGACY_ARROWS)).append(r.nextInt(4) == 0 ? "[" + text(r).replace("]", ")") + "]" : "").append(' ').append(act).append('\n');
      } else if (c < 40) {
        sb.append('"').append("A").append(r.nextInt(k)).append("\" ").append(pick(r, LEGACY_ARROWS)).append(' ').append(act).append('\n');
      } else if (c < 50 && open.length() < maxDepth) {
        sb.append("if \"").append(r.nextInt(3) == 0 ? text(r).replace("\"", "'") : "cond" + r.nextInt(k)).append("\" then\n");
        sb.append("-->[").append(r.nextBoolean() ? "yes" : text(r).replace("]", ")")).append("] ").append(act).append('\n');
        open.append('i');
      } else if (c < 56 && open.length() > 0 && open.charAt(open.length() - 1) == 'i') {
        sb.append("else\n-->[no] ").append(act).append('\n');
        open.setCharAt(open.length() - 1, 'e');
      } else if (c < 64 && open.length() > 0 && open.charAt(open.length() - 1) != 'p') {
        sb.append("endif\n");
        open.setLength(open.length() - 1);
      } else if (c < 70 && open.length() < maxDepth) {
        sb.append("partition ").append(r.nextInt(3) == 0 ? "\"" + text(r).replace("\"", "'") + "\"" : "P" + r.nextInt(k)).append(" {\n");
        open.append('p');
      } else if (c < 76 && open.length() > 0 && open.charAt(open.length() - 1) == 'p') {
        sb.append("}\n");
        open.setLength(open.length() - 1);
      } else if (c < 82) {
        int bar = r.nextInt(4);
        sb.append("--> ===B").append(bar).append("===\n===B").append(bar).append("=== --> ").append(act).append('\n');
      } else if (c < 88) {
        String pos = pick(r, new String[] {"left", "right", "top", "bottom"});
        sb.append(r.nextBoolean() ? "note " + pos + ": " + text(r) : "note " + pos + "\n" + pick(r, NOTE_BODIES) + "\nend note").append('\n');
      } else if (c < 92) {
        sb.append(pick(r, r.nextInt(25) == 0 ? BAD_PREAMBLES : PREAMBLES)).append('\n');
      } else if (c < 99) {
        sb.append("note right of \"A").append(r.nextInt(k)).append("\" : ").append(text(r).replace("\"", "'")).append('\n');
      } else {
        sb.append(FuzzInputs.statement(r)).append('\n');
      }
    }
    if (r.nextInt(6) != 0) {
      for (int i = open.length() - 1; i >= 0; i--) {
        sb.append(open.charAt(i) != 'p' ? "endif\n" : "}\n");
      }
      sb.append("--> (*)\n");
    }
    if (r.nextInt(5) != 0) {
      sb.append("@enduml\n");
    }
    return sb.toString();
  }

  /** A generated diagram that mixes the feature pool into a state or legacy body. */
  static String generateFeatures(Random r) {
    return r.nextBoolean() ? generateState(r) : generateLegacy(r);
  }
}
