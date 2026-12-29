package ch.qos.logback.core.spi;

import ch.qos.logback.core.Context;

public class ContextAwareBase {
  protected Context context;
  public void setContext(Context c) { context = c; }
  /** Logback keeps what happens inside of it in a list that nobody reads here. */
  public void addInfo(String s) { }
}
