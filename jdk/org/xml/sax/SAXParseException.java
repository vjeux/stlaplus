package org.xml.sax;

public class SAXParseException extends SAXException {
  private final int line, column;
  public SAXParseException(String m, int line, int column) { super(m); this.line = line; this.column = column; }
  public int getLineNumber() { return line; }
  public int getColumnNumber() { return column; }
  public String toString() { return getClass().getName() + (line == -1 ? "" : "; lineNumber: " + line) + (column == -1 ? "" : "; columnNumber: " + column) + "; " + getLocalizedMessage(); }
}
