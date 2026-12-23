package javax.xml.validation;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.w3c.dom.*;
import org.xml.sax.*;

/**
 * The part of XML Schema that sany.xsd uses: elements with a simple type, or with sequences, choices and groups of
 * elements; strings, integers and enumerations; minOccurs 0 or 1, maxOccurs 1 or unbounded.
 */
public class Schema {
  private final Map<String, Element> elements = new HashMap<>(), groups = new HashMap<>();
  private final Map<Element, Decl> decls = new IdentityHashMap<>();

  Schema(URL u) throws SAXException {
    String text;
    try (InputStream in = u.openStream()) { text = new String(in.readAllBytes(), StandardCharsets.UTF_8); } catch (IOException e) { throw new SAXException(e); }
    Element root = new Reader(text).read();
    for (Element e : kids(root)) {
      if (local(e).equals("element")) elements.put(e.getAttribute("name"), e);
      else if (local(e).equals("group")) groups.put(e.getAttribute("name"), e);
    }
  }
  public Validator newValidator() { return new Validator(this); }

  private static String local(Element e) { String n = e.getTagName(); return n.substring(n.indexOf(':') + 1); }
  private static List<Element> kids(Element e) { List<Element> l = new ArrayList<>(); for (Node c = e.getFirstChild(); c != null; c = c.getNextSibling()) if (c instanceof Element && !local((Element) c).equals("annotation")) l.add((Element) c); return l; }

  // ---------------------------------------------------------------- declarations

  private static final class Decl {
    String name;
    boolean integer, simple, any;
    List<String> values; // an enumeration
    // The content: which elements can come first, and after each one.
    final List<Element> items = new ArrayList<>();
    final List<Set<Integer>> follow = new ArrayList<>();
    Set<Integer> first = Set.of(), last = Set.of();
    boolean empty = true;
  }
  private static final class Part { boolean empty; Set<Integer> first = new TreeSet<>(), last = new TreeSet<>(); }

  private Decl decl(Element e) throws SAXException {
    if (e.hasAttribute("ref")) { Element g = elements.get(e.getAttribute("ref")); if (g == null) throw new SAXException("src-resolve: Cannot resolve the name '" + e.getAttribute("ref") + "' to a(n) 'element declaration' component."); return decl(g); }
    Decl d = decls.get(e);
    if (d != null) return d;
    decls.put(e, d = new Decl());
    d.name = e.getAttribute("name");
    if (e.hasAttribute("type")) { d.simple = true; d.integer = e.getAttribute("type").endsWith(":integer"); return d; }
    d.any = kids(e).isEmpty();
    for (Element t : kids(e)) {
      if (local(t).equals("simpleType")) {
        d.simple = true;
        Element r = kids(t).get(0);
        d.integer = r.getAttribute("base").endsWith(":integer");
        d.values = new ArrayList<>();
        for (Element v : kids(r)) d.values.add(v.getAttribute("value"));
      } else if (local(t).equals("complexType")) {
        for (Element m : kids(t)) { Part p = part(m, d); d.first = p.first; d.last = p.last; d.empty = p.empty; }
      }
    }
    return d;
  }

  private Part part(Element m, Decl d) throws SAXException {
    Part r = new Part();
    switch (local(m)) {
      case "element": {
        int i = d.items.size();
        d.items.add(m);
        d.follow.add(new TreeSet<>());
        r.first.add(i);
        r.last.add(i);
        break;
      }
      case "group": {
        Element g = groups.get(m.getAttribute("ref"));
        if (g == null) throw new SAXException("src-resolve: Cannot resolve the name '" + m.getAttribute("ref") + "' to a(n) 'group' component.");
        r = part(kids(g).get(0), d);
        break;
      }
      case "choice": for (Element k : kids(m)) { Part p = part(k, d); r.empty |= p.empty; r.first.addAll(p.first); r.last.addAll(p.last); } break;
      case "sequence":
        r.empty = true;
        for (Element k : kids(m)) {
          Part p = part(k, d);
          for (int i : r.last) d.follow.get(i).addAll(p.first);
          if (r.empty) r.first.addAll(p.first);
          if (!p.empty) r.last.clear();
          r.last.addAll(p.last);
          r.empty &= p.empty;
        }
        break;
      default: throw new SAXException("unknown part of a schema: " + m.getTagName());
    }
    if ("0".equals(m.getAttribute("minOccurs"))) r.empty = true;
    if ("unbounded".equals(m.getAttribute("maxOccurs"))) for (int i : r.last) d.follow.get(i).addAll(r.first);
    return r;
  }

  // ---------------------------------------------------------------- checking

  void root(Element e) throws SAXException {
    Element d = elements.get(e.getTagName());
    if (d == null) throw bad("cvc-elt.1.a: Cannot find the declaration of element '" + e.getTagName() + "'.");
    check(e, decl(d));
  }
  private static SAXParseException bad(String m) { return new SAXParseException(m, -1, -1); }

  private static String expected(Decl d, Set<Integer> next) {
    LinkedHashSet<String> l = new LinkedHashSet<>();
    for (int i : next) { Element m = d.items.get(i); l.add(m.hasAttribute("ref") ? m.getAttribute("ref") : m.getAttribute("name")); }
    return "'{" + String.join(", ", l) + "}'";
  }

  private void check(Element e, Decl d) throws SAXException {
    if (d.any) return;
    if (d.simple) { simple(e, d); return; }
    if (d.items.isEmpty()) { if (extra(e) || !e.getTextContent().isEmpty()) throw bad("cvc-complex-type.2.1: Element '" + e.getTagName() + "' must have no character or element information item [children], because the type's content type is empty."); return; }
    Set<Integer> next = d.first;
    boolean done = d.empty;
    for (Node c = e.getFirstChild(); c != null; c = c.getNextSibling()) {
      if (c instanceof Text && !c.getNodeValue().isBlank()) throw bad("cvc-complex-type.2.3: Element '" + e.getTagName() + "' cannot have character [children], because the type's content type is element-only.");
      if (!(c instanceof Element)) continue;
      String n = ((Element) c).getTagName();
      int at = -1;
      for (int i : next) { Element m = d.items.get(i); if (n.equals(m.hasAttribute("ref") ? m.getAttribute("ref") : m.getAttribute("name"))) { at = i; break; } }
      if (at < 0) throw bad(next.isEmpty() ? "cvc-complex-type.2.4.d: Invalid content was found starting with element '" + n + "'. No child element is expected at this point." : "cvc-complex-type.2.4.a: Invalid content was found starting with element '" + n + "'. One of " + expected(d, next) + " is expected.");
      check((Element) c, decl(d.items.get(at)));
      next = d.follow.get(at);
      done = d.last.contains(at);
    }
    if (!done) throw bad("cvc-complex-type.2.4.b: The content of element '" + e.getTagName() + "' is not complete. One of " + expected(d, next) + " is expected.");
    if (e.hasAttributes()) throw bad("cvc-complex-type.3.2.2: Attribute '" + e.getAttributes().item(0).getNodeName() + "' is not allowed to appear in element '" + e.getTagName() + "'.");
  }

  /** Whether there are elements where none may be. They are checked nevertheless if the schema knows them. */
  private boolean extra(Element e) throws SAXException {
    boolean any = false;
    for (Node c = e.getFirstChild(); c != null; c = c.getNextSibling()) if (c instanceof Element) { any = true; Element g = elements.get(((Element) c).getTagName()); if (g != null) check((Element) c, decl(g)); }
    return any;
  }

  private void simple(Element e, Decl d) throws SAXException {
    if (extra(e)) throw bad("cvc-type.3.1.2: Element '" + e.getTagName() + "' is a simple type, so it must have no element information item [children].");
    String v = e.getTextContent();
    if (d.integer) {
      v = v.trim();
      int i = v.startsWith("-") || v.startsWith("+") ? 1 : 0;
      boolean ok = i < v.length();
      for (; i < v.length(); i++) ok &= v.charAt(i) >= '0' && v.charAt(i) <= '9';
      if (!ok) throw bad("cvc-datatype-valid.1.2.1: '" + v + "' is not a valid value for 'integer'.");
      if (d.values != null) { v = new java.math.BigInteger(v.startsWith("+") ? v.substring(1) : v).toString(); }
    }
    if (d.values != null && !d.values.contains(v)) throw bad("cvc-enumeration-valid: Value '" + v + "' is not facet-valid with respect to enumeration '[" + String.join(", ", d.values) + "]'. It must be a value from the enumeration.");
  }

  // ---------------------------------------------------------------- reading the schema file

  private static final class Reader {
    private final String s;
    private final Document d = Tree.document();
    private int at;
    Reader(String s) { this.s = s; }
    private SAXException bad(String m) { return new SAXException(m + " at " + at); }
    private void skip() throws SAXException {
      while (at < s.length()) {
        if (Character.isWhitespace(s.charAt(at))) at++;
        else if (s.startsWith("<!--", at)) at = s.indexOf("-->", at) + 3;
        else if (s.startsWith("<?", at)) at = s.indexOf("?>", at) + 2;
        else if (s.startsWith("<!", at)) at = s.indexOf('>', at) + 1;
        else return;
      }
    }
    Element read() throws SAXException { skip(); return element(); }
    private String name() { int from = at; while (at < s.length() && " \t\r\n=/><".indexOf(s.charAt(at)) < 0) at++; return s.substring(from, at); }
    private String text(String t) throws SAXException {
      if (t.indexOf('&') < 0) return t;
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < t.length(); i++) {
        if (t.charAt(i) != '&') { b.append(t.charAt(i)); continue; }
        int e = t.indexOf(';', i);
        String n = t.substring(i + 1, e);
        if (n.startsWith("#x")) b.appendCodePoint(Integer.parseInt(n.substring(2), 16));
        else if (n.startsWith("#")) b.appendCodePoint(Integer.parseInt(n.substring(1)));
        else b.append(n.equals("lt") ? '<' : n.equals("gt") ? '>' : n.equals("amp") ? '&' : n.equals("quot") ? '"' : '\'');
        i = e;
      }
      return b.toString();
    }
    private Element element() throws SAXException {
      if (at >= s.length() || s.charAt(at) != '<') throw bad("an element is missing");
      at++;
      Element e = d.createElement(name());
      while (true) {
        while (Character.isWhitespace(s.charAt(at))) at++;
        if (s.charAt(at) == '>') { at++; break; }
        if (s.startsWith("/>", at)) { at += 2; return e; }
        String n = name();
        while (s.charAt(at) != '"' && s.charAt(at) != '\'') at++;
        int end = s.indexOf(s.charAt(at), at + 1);
        e.setAttribute(n, text(s.substring(at + 1, end)));
        at = end + 1;
      }
      while (true) {
        int from = at;
        at = s.indexOf('<', at);
        if (at < 0) throw bad("an element does not end");
        if (at > from) e.appendChild(d.createTextNode(text(s.substring(from, at))));
        if (s.startsWith("</", at)) { at = s.indexOf('>', at) + 1; return e; }
        if (s.startsWith("<!--", at)) { at = s.indexOf("-->", at) + 3; continue; }
        e.appendChild(element());
      }
    }
  }
}
