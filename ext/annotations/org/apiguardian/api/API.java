package org.apiguardian.api;

public @interface API {
  Status status();
  String since() default "";
  String[] consumers() default {};
  enum Status { INTERNAL, DEPRECATED, EXPERIMENTAL, MAINTAINED, STABLE }
}
