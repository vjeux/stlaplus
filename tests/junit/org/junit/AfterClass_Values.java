package org.junit;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class AfterClass_Values implements AfterClass {
  AfterClass_Values() { }
  public Class<? extends Annotation> annotationType() { return AfterClass.class; }
}
