package org.eclipse.lsp4j.jsonrpc.services;

import java.lang.annotation.Annotation;

/** The annotation as an object, for programs that look it up. */
final class JsonRequest_Values implements JsonRequest {
  private final String value;
  private final boolean segment;
  JsonRequest_Values(String value, boolean segment) { this.value = value; this.segment = segment; }
  public String value() { return value; }
  public boolean useSegment() { return segment; }
  public Class<? extends Annotation> annotationType() { return JsonRequest.class; }
}
