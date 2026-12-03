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
package org.hl7.fhir.uml.graph.object;

import java.util.ArrayList;
import java.util.List;
import org.hl7.fhir.uml.graph.clazz.ClassDiagram;
import org.hl7.fhir.uml.graph.clazz.Directive;
import org.hl7.fhir.uml.graph.clazz.Entity;
import org.hl7.fhir.uml.graph.clazz.EntityKind;
import org.hl7.fhir.uml.graph.clazz.Member;
import org.hl7.fhir.uml.graph.clazz.Relation;

/**
 * Turns a parsed object diagram into the class model the scene already lays out and draws (decision 1010): objects
 * and maps become {@code OBJECT} and {@code MAP} entities, an object row a field row, a map row a field whose text is
 * the key and whose raw text is the value, and every link, package, note and statement carries over unchanged.
 */
public final class ObjectAdapter {

  private ObjectAdapter() {
  }

  /** The class-model view of {@code d}. */
  public static ClassDiagram toClassModel(ObjectDiagram d) {
    List<Entity> entities = new ArrayList<>();
    for (ObjectNode n : d.nodes()) {
      entities.add(new Entity(n.id(), n.display(), kind(n.kind()), "", n.stereotypes(), n.colour(), n.link(),
          members(n), n.group(), n.implicit(), n.hasBody(), kindWord(n.kind()), n.source()));
    }
    List<Relation> relations = new ArrayList<>();
    for (ObjectRelation r : d.relations()) {
      Relation rel = r.relation();
      if (r.inBody()) {
        // the oracle draws "key *-> t" with a filled diamond at the target and no arrow, typed dependency;
        // generated marks it for the scene (OBJ-03 a, c, i)
        rel = new Relation(rel.left(), rel.right(), Relation.End.NONE, Relation.End.COMPOSITION, rel.dotted(),
            rel.length(), rel.direction(), rel.hidden(), rel.norank(), rel.style(), rel.leftLabel(),
            rel.rightLabel(), rel.leftQualifier(), rel.rightQualifier(), rel.label(), rel.labelArrow(), true,
            rel.source());
      }
      relations.add(rel);
    }
    List<Directive> directives = new ArrayList<>();
    for (org.hl7.fhir.uml.graph.Directive dv : d.directives()) {
      directives.add(new Directive(dv.keyword(), dv.lines(), dv.source()));
    }
    return new ClassDiagram(entities, d.groups(), relations, d.notes(), List.of(), d.visibility(), d.together(),
        directives, d.leftToRight(), d.separator(), d.pragmas(), true);
  }

  private static EntityKind kind(ObjectNode.Kind k) {
    return switch (k) {
      case OBJECT -> EntityKind.OBJECT;
      case MAP -> EntityKind.MAP;
      case CLASS -> EntityKind.CLASS;
      case DIAMOND -> EntityKind.DIAMOND;
      case CIRCLE -> EntityKind.CIRCLE;
    };
  }

  private static String kindWord(ObjectNode.Kind k) {
    return switch (k) {
      case OBJECT -> "object";
      case MAP -> "map";
      case CLASS -> "class";
      case DIAMOND -> "diamond";
      case CIRCLE -> "circle";
    };
  }

  private static List<Member> members(ObjectNode n) {
    List<Member> out = new ArrayList<>();
    if (n.kind() == ObjectNode.Kind.MAP) {
      for (MapRow r : n.rows()) {
        // isStatic marks an anchored row ("key *-> target"): the box draws it without a value cell
        Member row = new Member(Member.Kind.FIELD, r.key(), r.anchored() ? "" : r.value(), Member.Visibility.NONE,
            r.anchored(), false, '\0', r.source());
        // a key written twice keeps its first place and takes the later value (corpus obs-neonat-ig composition)
        int same = -1;
        for (int i = 0; i < out.size() && !r.anchored(); i++) {
          if (!out.get(i).isStatic() && out.get(i).text().equals(r.key())) {
            same = i;
          }
        }
        if (same >= 0) {
          out.set(same, row);
        } else {
          out.add(row);
        }
      }
      return out;
    }
    for (ObjectField f : n.fields()) {
      Member.Kind k = switch (f.kind()) {
        case TEXT -> Member.Kind.FIELD;
        case SEPARATOR -> Member.Kind.SEPARATOR;
        case BLANK -> Member.Kind.BLANK;
      };
      out.add(new Member(k, f.text(), f.raw(), f.visibility(), false, false, f.separator(), f.source()));
    }
    return out;
  }
}
