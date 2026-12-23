package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class Thread extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int id;
  private String name;
  public int getId() { return id; }
  public void setId(int v) { id = v; }
  public String getName() { return name; }
  public void setName(String v) { if (v == null) throw missing("name"); name = v; }
  protected Object[] fields() { return new Object[] {"id", id, "name", name}; }
  public void read(com.google.gson.JsonObject o) {
    id = In.integer(o.get("id"), 0);
    name = In.string(o.get("name"));
  }
}
