package javax.xml.validation;

import java.net.URL;

public abstract class SchemaFactory {
  public static SchemaFactory newInstance(String language) { return new SchemaFactory() {}; }
  public Schema newSchema(URL u) throws org.xml.sax.SAXException { return new Schema(u); }
}
