package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ExceptionPathSegment extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Boolean negate;
  private String[] names;
  public Boolean getNegate() { return negate; }
  public void setNegate(Boolean v) { negate = v; }
  public String[] getNames() { return names; }
  public void setNames(String[] v) { if (v == null) throw missing("names"); names = v; }
  protected Object[] fields() { return new Object[] {"negate", negate, "names", names}; }
  public void read(com.google.gson.JsonObject o) {
    negate = In.bool(o.get("negate"), null);
    names = In.array(o.get("names"), e -> In.string(e), String[]::new);
  }
}
