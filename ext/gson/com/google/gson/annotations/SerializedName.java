package com.google.gson.annotations;

import java.lang.annotation.*;

/** The name of a field in JSON. */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.METHOD})
public @interface SerializedName {
  String value();
  String[] alternate() default {};
}
