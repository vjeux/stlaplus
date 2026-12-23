package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class LoadedSourcesResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Source[] sources;
  public Source[] getSources() { return sources; }
  public void setSources(Source[] v) { if (v == null) throw missing("sources"); sources = v; }
  protected Object[] fields() { return new Object[] {"sources", sources}; }
  public void read(com.google.gson.JsonObject o) {
    sources = In.array(o.get("sources"), e -> In.data(e, Source::new), Source[]::new);
  }
}
