package org.jline.terminal;

public final class TerminalBuilder {
  public static TerminalBuilder builder() { return new TerminalBuilder(); }
  public Terminal build() throws java.io.IOException { boolean tty = System.console() != null; return () -> tty; }
}
