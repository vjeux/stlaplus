package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class WriteMemoryArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String memoryReference;
  private Integer offset;
  private Boolean allowPartial;
  private String data;
  public String getMemoryReference() { return memoryReference; }
  public void setMemoryReference(String v) { if (v == null) throw missing("memoryReference"); memoryReference = v; }
  public Integer getOffset() { return offset; }
  public void setOffset(Integer v) { offset = v; }
  public Boolean getAllowPartial() { return allowPartial; }
  public void setAllowPartial(Boolean v) { allowPartial = v; }
  public String getData() { return data; }
  public void setData(String v) { if (v == null) throw missing("data"); data = v; }
  protected Object[] fields() { return new Object[] {"memoryReference", memoryReference, "offset", offset, "allowPartial", allowPartial, "data", data}; }
  public void read(com.google.gson.JsonObject o) {
    memoryReference = In.string(o.get("memoryReference"));
    offset = In.integer(o.get("offset"), null);
    allowPartial = In.bool(o.get("allowPartial"), null);
    data = In.string(o.get("data"));
  }
}
