package com.fasterxml.jackson.databind;

import com.fasterxml.jackson.core.JsonProcessingException;

/** Writes with spaces and new lines. */
public final class ObjectWriter {
  private final ObjectMapper mapper;
  ObjectWriter(ObjectMapper m) { mapper = m; }
  public String writeValueAsString(Object v) throws JsonProcessingException { return mapper.write(v, true); }
}
