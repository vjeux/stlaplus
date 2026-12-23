package org.w3c.dom;

public interface Node {
  short ELEMENT_NODE = 1, ATTRIBUTE_NODE = 2, TEXT_NODE = 3, CDATA_SECTION_NODE = 4, ENTITY_REFERENCE_NODE = 5, ENTITY_NODE = 6, PROCESSING_INSTRUCTION_NODE = 7, COMMENT_NODE = 8, DOCUMENT_NODE = 9, DOCUMENT_TYPE_NODE = 10, DOCUMENT_FRAGMENT_NODE = 11, NOTATION_NODE = 12;
  String getNodeName();
  String getNodeValue() throws DOMException;
  void setNodeValue(String s) throws DOMException;
  short getNodeType();
  Node getParentNode();
  NodeList getChildNodes();
  Node getFirstChild();
  Node getLastChild();
  Node getPreviousSibling();
  Node getNextSibling();
  NamedNodeMap getAttributes();
  Document getOwnerDocument();
  Node insertBefore(Node n, Node ref) throws DOMException;
  Node replaceChild(Node n, Node old) throws DOMException;
  Node removeChild(Node old) throws DOMException;
  Node appendChild(Node n) throws DOMException;
  boolean hasChildNodes();
  boolean hasAttributes();
  String getTextContent() throws DOMException;
  void setTextContent(String s) throws DOMException;
}
