package org.w3c.dom;

public interface Attr extends Node {
  String getName();
  String getValue();
  void setValue(String s);
  Element getOwnerElement();
}
