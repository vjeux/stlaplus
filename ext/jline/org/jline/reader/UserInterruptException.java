package org.jline.reader;

/** Ctrl-C. */
public class UserInterruptException extends RuntimeException {
  private final String partial;
  public UserInterruptException(String p) { partial = p; }
  public String getPartialLine() { return partial; }
}
