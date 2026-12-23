package org.w3c.dom;

public class DOMException extends RuntimeException {
  public static final short HIERARCHY_REQUEST_ERR = 3, INVALID_CHARACTER_ERR = 5, NOT_FOUND_ERR = 8;
  public short code;
  public DOMException(short c, String m) { super(m); code = c; }
}
