package org.jline.reader;

import org.jline.reader.impl.*;
import org.jline.terminal.Terminal;

public final class LineReaderBuilder {
  private Terminal terminal;
  private Parser parser;
  private History history;
  public static LineReaderBuilder builder() { return new LineReaderBuilder(); }
  public LineReaderBuilder terminal(Terminal t) { terminal = t; return this; }
  public LineReaderBuilder parser(Parser p) { parser = p; return this; }
  public LineReaderBuilder history(History h) { history = h; return this; }
  public LineReader build() { return new LineReaderImpl(terminal, history); }
}
