package org.junit;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class BeforeClass_Values implements BeforeClass {
  BeforeClass_Values() { }
  public Class<? extends Annotation> annotationType() { return BeforeClass.class; }
}
