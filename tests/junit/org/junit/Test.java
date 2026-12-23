package org.junit;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME) @Target({ElementType.METHOD}) public @interface Test {
  Class<? extends Throwable> expected() default None.class;
  long timeout() default 0;
  /** Stands for "no exception". */
  class None extends Throwable { private None() {} }
}
