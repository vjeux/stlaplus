package org.apache.commons.io.build;

import java.io.Writer;

public abstract class AbstractOriginSupplier<T, B extends AbstractOriginSupplier<T, B>> {
  protected Writer writer;
  @SuppressWarnings("unchecked") public B setWriter(Writer w) { writer = w; return (B) this; }
  public abstract T get() throws java.io.IOException;
}
