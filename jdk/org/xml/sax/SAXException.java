package org.xml.sax;

public class SAXException extends Exception {
  private final Exception cause;
  public SAXException(String m) { super(m); cause = null; }
  public SAXException(Exception e) { cause = e; }
  public SAXException(String m, Exception e) { super(m); cause = e; }
  public String getMessage() { String m = super.getMessage(); return m == null && cause != null ? cause.getMessage() : m; }
  public Throwable getCause() { return cause; }
}
