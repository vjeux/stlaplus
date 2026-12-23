package javax.xml.parsers;

public class DocumentBuilderFactory {
  public static DocumentBuilderFactory newInstance() { return new DocumentBuilderFactory(); }
  public void setNamespaceAware(boolean b) {}
  public DocumentBuilder newDocumentBuilder() throws ParserConfigurationException { return new DocumentBuilder(); }
}
