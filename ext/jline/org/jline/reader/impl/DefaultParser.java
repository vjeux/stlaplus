package org.jline.reader.impl;

/** Lines are taken as they are, without looking for quotes or escapes. */
public class DefaultParser implements org.jline.reader.Parser {
  private char[] escapes = {92};
  public void setEscapeChars(char[] c) { escapes = c; }
  public char[] getEscapeChars() { return escapes; }
}
