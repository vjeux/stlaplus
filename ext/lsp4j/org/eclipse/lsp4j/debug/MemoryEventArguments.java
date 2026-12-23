package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class MemoryEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String memoryReference;
  private int offset;
  private int count;
  public String getMemoryReference() { return memoryReference; }
  public void setMemoryReference(String v) { if (v == null) throw missing("memoryReference"); memoryReference = v; }
  public int getOffset() { return offset; }
  public void setOffset(int v) { offset = v; }
  public int getCount() { return count; }
  public void setCount(int v) { count = v; }
  protected Object[] fields() { return new Object[] {"memoryReference", memoryReference, "offset", offset, "count", count}; }
  public void read(com.google.gson.JsonObject o) {
    memoryReference = In.string(o.get("memoryReference"));
    offset = In.integer(o.get("offset"), 0);
    count = In.integer(o.get("count"), 0);
  }
}
