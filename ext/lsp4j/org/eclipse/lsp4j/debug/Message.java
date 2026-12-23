package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class Message extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private int id;
  private String format;
  private java.util.Map<String, String> variables;
  private Boolean sendTelemetry;
  private Boolean showUser;
  private String url;
  private String urlLabel;
  public int getId() { return id; }
  public void setId(int v) { id = v; }
  public String getFormat() { return format; }
  public void setFormat(String v) { if (v == null) throw missing("format"); format = v; }
  public java.util.Map<String, String> getVariables() { return variables; }
  public void setVariables(java.util.Map<String, String> v) { variables = v; }
  public Boolean getSendTelemetry() { return sendTelemetry; }
  public void setSendTelemetry(Boolean v) { sendTelemetry = v; }
  public Boolean getShowUser() { return showUser; }
  public void setShowUser(Boolean v) { showUser = v; }
  public String getUrl() { return url; }
  public void setUrl(String v) { url = v; }
  public String getUrlLabel() { return urlLabel; }
  public void setUrlLabel(String v) { urlLabel = v; }
  protected Object[] fields() { return new Object[] {"id", id, "format", format, "variables", variables, "sendTelemetry", sendTelemetry, "showUser", showUser, "url", url, "urlLabel", urlLabel}; }
  public void read(com.google.gson.JsonObject o) {
    id = In.integer(o.get("id"), 0);
    format = In.string(o.get("format"));
    variables = In.map(o.get("variables"));
    sendTelemetry = In.bool(o.get("sendTelemetry"), null);
    showUser = In.bool(o.get("showUser"), null);
    url = In.string(o.get("url"));
    urlLabel = In.string(o.get("urlLabel"));
  }
}
