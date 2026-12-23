package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class LoadedSourceEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private LoadedSourceEventArgumentsReason reason;
  private Source source;
  public LoadedSourceEventArgumentsReason getReason() { return reason; }
  public void setReason(LoadedSourceEventArgumentsReason v) { if (v == null) throw missing("reason"); reason = v; }
  public Source getSource() { return source; }
  public void setSource(Source v) { if (v == null) throw missing("source"); source = v; }
  protected Object[] fields() { return new Object[] {"reason", reason, "source", source}; }
  public void read(com.google.gson.JsonObject o) {
    reason = In.constant(o.get("reason"), LoadedSourceEventArgumentsReason.values());
    source = In.data(o.get("source"), Source::new);
  }
}
