package javax.xml.transform;

public class TransformerFactory {
  public static TransformerFactory newInstance() { return new TransformerFactory(); }
  public Transformer newTransformer() throws TransformerConfigurationException { return new Transformer(); }
}
