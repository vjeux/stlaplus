package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ReadMemoryResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String address;
  private Integer unreadableBytes;
  private String data;
  public String getAddress() { return address; }
  public void setAddress(String v) { if (v == null) throw missing("address"); address = v; }
  public Integer getUnreadableBytes() { return unreadableBytes; }
  public void setUnreadableBytes(Integer v) { unreadableBytes = v; }
  public String getData() { return data; }
  public void setData(String v) { data = v; }
  protected Object[] fields() { return new Object[] {"address", address, "unreadableBytes", unreadableBytes, "data", data}; }
  public void read(com.google.gson.JsonObject o) {
    address = In.string(o.get("address"));
    unreadableBytes = In.integer(o.get("unreadableBytes"), null);
    data = In.string(o.get("data"));
  }
}
