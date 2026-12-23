package org.w3c.dom;

public interface NamedNodeMap {
  Node getNamedItem(String n);
  Node item(int i);
  int getLength();
}
