package org.junit.runner;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class RunWith_Values implements RunWith {
  private final Class<? extends Runner> value;
  public Class<? extends Runner> value() { return value; }
  RunWith_Values(Class<? extends Runner> value) { this.value = value; }
  public Class<? extends Annotation> annotationType() { return RunWith.class; }
}
