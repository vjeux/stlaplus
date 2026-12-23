package org.junit.runner;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE}) public @interface RunWith {
  Class<? extends Runner> value();
}
