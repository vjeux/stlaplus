package com.fasterxml.jackson.databind;

import com.fasterxml.jackson.core.JsonProcessingException;

/** Knows more classes than the mapper does. */
public abstract class Module {
  /** An object of the class `c`, or null if there is nothing. */
  public abstract Object read(JsonNode n, Class<?> c) throws JsonProcessingException;
  public abstract JsonNode write(Object v);
}
