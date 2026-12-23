package org.junit;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class Rule_Values implements Rule {
  Rule_Values() { }
  public Class<? extends Annotation> annotationType() { return Rule.class; }
}
