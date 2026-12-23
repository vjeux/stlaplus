package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class WriteMemoryResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Integer offset;
  private Integer bytesWritten;
  public Integer getOffset() { return offset; }
  public void setOffset(Integer v) { offset = v; }
  public Integer getBytesWritten() { return bytesWritten; }
  public void setBytesWritten(Integer v) { bytesWritten = v; }
  protected Object[] fields() { return new Object[] {"offset", offset, "bytesWritten", bytesWritten}; }
  public void read(com.google.gson.JsonObject o) {
    offset = In.integer(o.get("offset"), null);
    bytesWritten = In.integer(o.get("bytesWritten"), null);
  }
}
