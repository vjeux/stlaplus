package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class StartDebuggingRequestArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private java.util.Map<String, ?> configuration;
  private StartDebuggingRequestArgumentsType request;
  public java.util.Map<String, ?> getConfiguration() { return configuration; }
  public void setConfiguration(java.util.Map<String, ?> v) { if (v == null) throw missing("configuration"); configuration = v; }
  public StartDebuggingRequestArgumentsType getRequest() { return request; }
  public void setRequest(StartDebuggingRequestArgumentsType v) { if (v == null) throw missing("request"); request = v; }
  protected Object[] fields() { return new Object[] {"configuration", configuration, "request", request}; }
  public void read(com.google.gson.JsonObject o) {
    configuration = In.map(o.get("configuration"));
    request = In.constant(o.get("request"), StartDebuggingRequestArgumentsType.values());
  }
}
