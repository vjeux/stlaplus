package org.junit;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class Ignore_Values implements Ignore {
  private final String value;
  public String value() { return value; }
  Ignore_Values(String value) { this.value = value; }
  public Class<? extends Annotation> annotationType() { return Ignore.class; }
}
