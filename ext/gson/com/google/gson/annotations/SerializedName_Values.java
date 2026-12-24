package com.google.gson.annotations;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class SerializedName_Values implements SerializedName {
  private final String value;
  private final String[] alternate;
  SerializedName_Values(String value, String[] alternate) { this.value = value; this.alternate = alternate; }
  public String value() { return value; }
  public String[] alternate() { return alternate; }
  public Class<? extends Annotation> annotationType() { return SerializedName.class; }
}
