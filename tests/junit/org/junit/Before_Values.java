package org.junit;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class Before_Values implements Before {
  Before_Values() { }
  public Class<? extends Annotation> annotationType() { return Before.class; }
}
