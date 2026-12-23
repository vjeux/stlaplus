package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class SourceResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String content;
  private String mimeType;
  public String getContent() { return content; }
  public void setContent(String v) { if (v == null) throw missing("content"); content = v; }
  public String getMimeType() { return mimeType; }
  public void setMimeType(String v) { mimeType = v; }
  protected Object[] fields() { return new Object[] {"content", content, "mimeType", mimeType}; }
  public void read(com.google.gson.JsonObject o) {
    content = In.string(o.get("content"));
    mimeType = In.string(o.get("mimeType"));
  }
}
