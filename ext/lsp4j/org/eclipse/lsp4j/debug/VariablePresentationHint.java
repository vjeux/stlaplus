package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class VariablePresentationHint extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String kind;
  private String[] attributes;
  private String visibility;
  private Boolean lazy;
  public String getKind() { return kind; }
  public void setKind(String v) { kind = v; }
  public String[] getAttributes() { return attributes; }
  public void setAttributes(String[] v) { attributes = v; }
  public String getVisibility() { return visibility; }
  public void setVisibility(String v) { visibility = v; }
  public Boolean getLazy() { return lazy; }
  public void setLazy(Boolean v) { lazy = v; }
  protected Object[] fields() { return new Object[] {"kind", kind, "attributes", attributes, "visibility", visibility, "lazy", lazy}; }
  public void read(com.google.gson.JsonObject o) {
    kind = In.string(o.get("kind"));
    attributes = In.array(o.get("attributes"), e -> In.string(e), String[]::new);
    visibility = In.string(o.get("visibility"));
    lazy = In.bool(o.get("lazy"), null);
  }
}
