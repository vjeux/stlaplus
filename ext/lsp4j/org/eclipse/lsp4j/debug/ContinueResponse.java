package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ContinueResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Boolean allThreadsContinued;
  public Boolean getAllThreadsContinued() { return allThreadsContinued; }
  public void setAllThreadsContinued(Boolean v) { allThreadsContinued = v; }
  protected Object[] fields() { return new Object[] {"allThreadsContinued", allThreadsContinued}; }
  public void read(com.google.gson.JsonObject o) {
    allThreadsContinued = In.bool(o.get("allThreadsContinued"), null);
  }
}
