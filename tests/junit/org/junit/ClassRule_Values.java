package org.junit;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class ClassRule_Values implements ClassRule {
  ClassRule_Values() { }
  public Class<? extends Annotation> annotationType() { return ClassRule.class; }
}
