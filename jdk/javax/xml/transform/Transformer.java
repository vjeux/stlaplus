package javax.xml.transform;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.*;

/** Writes a document as text, in the layout that Java's own transformer has. */
public class Transformer {
  private final Properties p = new Properties();
  private Writer w;
  private boolean indent;
  private int amount;

  public void setOutputProperty(String n, String v) { p.setProperty(n, v); }
  public String getOutputProperty(String n) { return p.getProperty(n); }

  public void transform(Source s, Result r) throws TransformerException {
    StreamResult o = (StreamResult) r;
    w = o.getWriter() != null ? o.getWriter() : new BufferedWriter(new OutputStreamWriter(o.getOutputStream(), StandardCharsets.UTF_8));
    indent = "yes".equals(p.getProperty(OutputKeys.INDENT));
    amount = Integer.parseInt(p.getProperty("{http://xml.apache.org/xslt}indent-amount", "4"));
    try {
      if (!"yes".equals(p.getProperty(OutputKeys.OMIT_XML_DECLARATION))) { w.write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>"); if (indent) w.write(System.lineSeparator()); }
      Node n = ((DOMSource) s).getNode();
      if (n instanceof Document) n = ((Document) n).getDocumentElement();
      if (n != null) { element(n, 0); if (indent) w.write(System.lineSeparator()); }
      w.flush();
    } catch (IOException e) { throw new TransformerException(e); }
  }

  private void line(int depth) throws IOException { if (!indent) return; w.write(System.lineSeparator()); for (int i = depth * amount; i > 0; i--) w.write(' '); }

  private void element(Node e, int depth) throws IOException {
    w.write('<');
    w.write(e.getNodeName());
    NamedNodeMap a = e.getAttributes();
    for (int i = 0; i < a.getLength(); i++) { w.write(' '); w.write(a.item(i).getNodeName()); w.write("=\""); chars(a.item(i).getNodeValue(), true); w.write('"'); }
    boolean mixed = false, any = false;
    for (Node c = e.getFirstChild(); c != null; c = c.getNextSibling()) { mixed |= c instanceof Element; any |= c instanceof Element || !c.getNodeValue().isEmpty(); }
    if (!any) { w.write("/>"); return; }
    w.write('>');
    for (Node c = e.getFirstChild(); c != null; ) {
      if (c instanceof Element) { line(depth + 1); element(c, depth + 1); c = c.getNextSibling(); continue; }
      if (c instanceof CDATASection) { String s = c.getNodeValue(); if (!s.isEmpty()) { w.write("<![CDATA["); w.write(s.replace("]]>", "]]]]><![CDATA[>").replace("\n", System.lineSeparator())); w.write("]]>"); } c = c.getNextSibling(); continue; }
      if (c instanceof Comment) { if (mixed) line(depth + 1); w.write("<!--" + c.getNodeValue() + "-->"); c = c.getNextSibling(); continue; }
      StringBuilder b = new StringBuilder();
      for (; c instanceof Text && !(c instanceof CDATASection); c = c.getNextSibling()) b.append(c.getNodeValue());
      if (b.length() == 0) continue;
      if (mixed) line(depth + 1);
      chars(b.toString(), false);
    }
    if (mixed) line(depth);
    w.write("</");
    w.write(e.getNodeName());
    w.write('>');
  }

  private void chars(String s, boolean attribute) throws IOException {
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '<') w.write("&lt;");
      else if (c == '>') w.write("&gt;");
      else if (c == '&') w.write("&amp;");
      else if (c == '"' && attribute) w.write("&quot;");
      else if (c == '\r' || (c == '\n' || c == '\t') && attribute || c >= 0x7f && c < 0xa0) w.write("&#" + (int) c + ";");
      else if (c == '\n') w.write(System.lineSeparator());
      else if (Character.isHighSurrogate(c) && i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) w.write("&#" + Character.toCodePoint(c, s.charAt(++i)) + ";");
      else w.write(c);
    }
  }
}
