package org.w3c.dom;

public interface CharacterData extends Node {
  String getData();
  void setData(String s);
  int getLength();
}
