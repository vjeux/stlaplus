package javax.xml.parsers;

import java.io.*;
import org.w3c.dom.*;
import org.xml.sax.*;

public class DocumentBuilder {
  public Document newDocument() { return Tree.document(); }
  public Document parse(InputSource s) throws SAXException, IOException {
    if (s.getCharacterStream() == null && s.getByteStream() == null) return parse(new File(s.getSystemId()));
    if (s.getCharacterStream() == null) return parse(s.getByteStream());
    StringBuilder b = new StringBuilder();
    char[] c = new char[8192];
    for (int n; (n = s.getCharacterStream().read(c)) > 0; ) b.append(c, 0, n);
    return new Parser(b.toString()).document();
  }
  public Document parse(InputStream in) throws SAXException, IOException { return new Parser(new String(in.readAllBytes(), "UTF-8")).document(); }
  public Document parse(File f) throws SAXException, IOException { try (InputStream in = new FileInputStream(f)) { return parse(in); } }
}
