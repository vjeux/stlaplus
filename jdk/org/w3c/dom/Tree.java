package org.w3c.dom;

import java.util.*;

/** The nodes of a document. Siblings are linked, so inserting and walking are quick. */
public abstract class Tree implements Node {
  final Doc doc;
  Tree parent, first, last, prev, next;
  Tree(Doc d) { doc = d; }
  public static Document document() { return new Doc(); }

  public String getNodeValue() { return null; }
  public void setNodeValue(String s) {}
  public Node getParentNode() { return parent; }
  public Node getFirstChild() { return first; }
  public Node getLastChild() { return last; }
  public Node getPreviousSibling() { return prev; }
  public Node getNextSibling() { return next; }
  public NamedNodeMap getAttributes() { return null; }
  public Document getOwnerDocument() { return doc; }
  public boolean hasChildNodes() { return first != null; }
  public boolean hasAttributes() { return false; }
  public NodeList getChildNodes() {
    return new NodeList() {
      public int getLength() { int n = 0; for (Tree t = first; t != null; t = t.next) n++; return n; }
      public Node item(int i) { Tree t = first; while (t != null && i-- > 0) t = t.next; return i < -1 ? null : t; }
    };
  }
  public Node appendChild(Node n) { return insertBefore(n, null); }
  public Node insertBefore(Node node, Node ref) {
    Tree n = (Tree) node, r = (Tree) ref;
    if (r != null && r.parent != this) throw new DOMException(DOMException.NOT_FOUND_ERR, "NOT_FOUND_ERR: An attempt is made to reference a node in a context where it does not exist.");
    for (Tree t = this; t != null; t = t.parent) if (t == n) throw new DOMException(DOMException.HIERARCHY_REQUEST_ERR, "HIERARCHY_REQUEST_ERR: An attempt was made to insert a node where it is not permitted. ");
    if (this instanceof Doc && n instanceof Elem && ((Doc) this).getDocumentElement() != null && ((Doc) this).getDocumentElement() != n) throw new DOMException(DOMException.HIERARCHY_REQUEST_ERR, "HIERARCHY_REQUEST_ERR: An attempt was made to insert a node where it is not permitted. ");
    if (r == n) return n;
    if (n.parent != null) n.parent.removeChild(n);
    n.parent = this;
    n.next = r;
    n.prev = r == null ? last : r.prev;
    if (n.prev == null) first = n; else n.prev.next = n;
    if (r == null) last = n; else r.prev = n;
    return n;
  }
  public Node replaceChild(Node n, Node old) { insertBefore(n, old); return removeChild(old); }
  public Node removeChild(Node old) {
    Tree o = (Tree) old;
    if (o == null || o.parent != this) throw new DOMException(DOMException.NOT_FOUND_ERR, "NOT_FOUND_ERR: An attempt is made to reference a node in a context where it does not exist.");
    if (o.prev == null) first = o.next; else o.prev.next = o.next;
    if (o.next == null) last = o.prev; else o.next.prev = o.prev;
    o.parent = o.prev = o.next = null;
    return o;
  }
  public String getTextContent() { StringBuilder b = new StringBuilder(); for (Tree t = first; t != null; t = t.next) if (!(t instanceof Comment)) b.append(t.getTextContent()); return b.toString(); }
  public void setTextContent(String s) { while (first != null) removeChild(first); if (s != null && !s.isEmpty()) appendChild(doc.createTextNode(s)); }
  static void named(Tree t, String n, List<Node> out) { for (Tree c = t.first; c != null; c = c.next) if (c instanceof Elem) { if (n.equals("*") || n.equals(c.getNodeName())) out.add(c); named(c, n, out); } }
  static NodeList list(List<? extends Node> l) { return new NodeList() { public int getLength() { return l.size(); } public Node item(int i) { return i >= 0 && i < l.size() ? l.get(i) : null; } }; }
  public NodeList getElementsByTagName(String n) { List<Node> l = new ArrayList<>(); named(this, n, l); return list(l); }

  static final class Doc extends Tree implements Document {
    Doc() { super(null); }
    public String getNodeName() { return "#document"; }
    public short getNodeType() { return DOCUMENT_NODE; }
    public Element getDocumentElement() { for (Tree t = first; t != null; t = t.next) if (t instanceof Elem) return (Element) t; return null; }
    public Element createElement(String n) {
      boolean ok = !n.isEmpty();
      for (int i = 0; i < n.length(); i++) { char c = n.charAt(i); ok &= Character.isLetter(c) || c == '_' || c == ':' || i > 0 && (Character.isDigit(c) || c == '-' || c == '.'); }
      if (!ok) throw new DOMException(DOMException.INVALID_CHARACTER_ERR, "INVALID_CHARACTER_ERR: An invalid or illegal XML character is specified. ");
      return new Elem(this, n);
    }
    public Text createTextNode(String s) { return new Chars(this, s); }
    public Comment createComment(String s) { return new Note(this, s); }
    public CDATASection createCDATASection(String s) { return new Section(this, s); }
    public String getTextContent() { return null; }
  }
  static final class Elem extends Tree implements Element, NamedNodeMap {
    private final String name;
    private final TreeMap<String, At> attrs = new TreeMap<>();
    Elem(Doc d, String n) { super(d); name = n; }
    public String getNodeName() { return name; }
    public String getTagName() { return name; }
    public short getNodeType() { return ELEMENT_NODE; }
    public boolean hasAttributes() { return !attrs.isEmpty(); }
    public boolean hasAttribute(String n) { return attrs.containsKey(n); }
    public String getAttribute(String n) { At a = attrs.get(n); return a == null ? "" : a.value; }
    public Attr getAttributeNode(String n) { return attrs.get(n); }
    public void setAttribute(String n, String v) { At a = attrs.get(n); if (a == null) attrs.put(n, a = new At(this, n)); a.value = v == null ? "" : v; }
    public void removeAttribute(String n) { attrs.remove(n); }
    public NamedNodeMap getAttributes() { return this; }
    public Node getNamedItem(String n) { return attrs.get(n); }
    public Node item(int i) { for (At a : attrs.values()) if (i-- == 0) return a; return null; }
    public int getLength() { return attrs.size(); }
  }
  static final class At extends Tree implements Attr {
    private final Elem owner;
    private final String name;
    String value = "";
    At(Elem o, String n) { super(o.doc); owner = o; name = n; }
    public String getNodeName() { return name; }
    public String getName() { return name; }
    public short getNodeType() { return ATTRIBUTE_NODE; }
    public String getNodeValue() { return value; }
    public String getValue() { return value; }
    public void setValue(String s) { value = s; }
    public void setNodeValue(String s) { value = s; }
    public Element getOwnerElement() { return owner; }
    public String getTextContent() { return value; }
  }
  static class Chars extends Tree implements Text {
    private String s;
    Chars(Doc d, String s) { super(d); this.s = s; }
    public String getNodeName() { return "#text"; }
    public short getNodeType() { return TEXT_NODE; }
    public String getNodeValue() { return s; }
    public void setNodeValue(String v) { s = v; }
    public String getData() { return s; }
    public void setData(String v) { s = v; }
    public int getLength() { return s.length(); }
    public String getTextContent() { return s; }
    public void setTextContent(String v) { s = v; }
    public Node insertBefore(Node n, Node r) { throw new DOMException(DOMException.HIERARCHY_REQUEST_ERR, "HIERARCHY_REQUEST_ERR: An attempt was made to insert a node where it is not permitted. "); }
  }
  static final class Section extends Chars implements CDATASection {
    Section(Doc d, String s) { super(d, s); }
    public String getNodeName() { return "#cdata-section"; }
    public short getNodeType() { return CDATA_SECTION_NODE; }
  }
  static final class Note extends Chars implements Comment {
    Note(Doc d, String s) { super(d, s); }
    public String getNodeName() { return "#comment"; }
    public short getNodeType() { return COMMENT_NODE; }
  }
}
