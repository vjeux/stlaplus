package javax.xml.transform.dom;

import org.w3c.dom.Node;

public class DOMSource implements javax.xml.transform.Source {
  private final Node n;
  public DOMSource(Node n) { this.n = n; }
  public Node getNode() { return n; }
}
