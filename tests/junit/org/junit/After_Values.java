package org.junit;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class After_Values implements After {
  After_Values() { }
  public Class<? extends Annotation> annotationType() { return After.class; }
}
