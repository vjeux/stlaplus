package org.w3c.dom;

public interface Element extends Node {
  String getTagName();
  String getAttribute(String n);
  void setAttribute(String n, String v) throws DOMException;
  void removeAttribute(String n);
  Attr getAttributeNode(String n);
  boolean hasAttribute(String n);
  NodeList getElementsByTagName(String n);
}
