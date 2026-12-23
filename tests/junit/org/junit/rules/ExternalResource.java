package org.junit.rules;

/** Something that a test needs, made before it and removed after it. */
public abstract class ExternalResource {
  protected void before() throws Throwable {}
  protected void after() {}
  public final void open() throws Throwable { before(); }
  public final void close() { after(); }
}
