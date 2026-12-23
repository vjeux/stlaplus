package javax.xml.validation;

import java.io.IOException;
import javax.xml.transform.Source;
import javax.xml.transform.dom.DOMSource;
import org.w3c.dom.*;
import org.xml.sax.SAXException;

public class Validator {
  private final Schema s;
  Validator(Schema s) { this.s = s; }
  public void validate(Source d) throws SAXException, IOException { Node n = ((DOMSource) d).getNode(); s.root(n instanceof Document ? ((Document) n).getDocumentElement() : (Element) n); }
}
