package org.w3c.dom;

import org.xml.sax.SAXException;

/** Reads XML, without DTDs and without looking at namespaces. */
public final class Parser {
  private final String s;
  private final Document d = Tree.document();
  private int at;
  public Parser(String s) { this.s = s; }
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
  public Element read() throws SAXException { skip(); Element e = element(); d.appendChild(e); return e; }
  public Document document() throws SAXException { read(); return d; }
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
      if (s.startsWith("<![CDATA[", at)) { int end = s.indexOf("]]>", at); e.appendChild(d.createTextNode(s.substring(at + 9, end))); at = end + 3; continue; }
      if (s.startsWith("<?", at)) { at = s.indexOf("?>", at) + 2; continue; }
      e.appendChild(element());
    }
  }
}
