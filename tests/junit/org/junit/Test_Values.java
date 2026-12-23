package org.junit;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class Test_Values implements Test {
  private final Class<? extends Throwable> expected;
  public Class<? extends Throwable> expected() { return expected; }
  private final long timeout;
  public long timeout() { return timeout; }
  Test_Values(Class<? extends Throwable> expected, long timeout) { this.expected = expected; this.timeout = timeout; }
  public Class<? extends Annotation> annotationType() { return Test.class; }
}
