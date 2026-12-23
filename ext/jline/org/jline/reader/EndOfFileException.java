package org.jline.reader;

/** The input ended, maybe in the middle of a line. */
public class EndOfFileException extends RuntimeException {
  private String partial;
  public EndOfFileException() {}
  public EndOfFileException partialLine(String s) { partial = s; return this; }
  public String getPartialLine() { return partial; }
}
