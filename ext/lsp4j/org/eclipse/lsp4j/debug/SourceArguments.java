package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class SourceArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Source source;
  private int sourceReference;
  public Source getSource() { return source; }
  public void setSource(Source v) { source = v; }
  public int getSourceReference() { return sourceReference; }
  public void setSourceReference(int v) { sourceReference = v; }
  protected Object[] fields() { return new Object[] {"source", source, "sourceReference", sourceReference}; }
  public void read(com.google.gson.JsonObject o) {
    source = In.data(o.get("source"), Source::new);
    sourceReference = In.integer(o.get("sourceReference"), 0);
  }
}
