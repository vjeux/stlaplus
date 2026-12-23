package org.w3c.dom;

public interface Document extends Node {
  Element getDocumentElement();
  Element createElement(String n) throws DOMException;
  Text createTextNode(String s);
  Comment createComment(String s);
  CDATASection createCDATASection(String s) throws DOMException;
  NodeList getElementsByTagName(String n);
}
