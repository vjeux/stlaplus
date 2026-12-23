package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class StackFrameFormat extends ValueFormat {
  private Boolean parameters;
  private Boolean parameterTypes;
  private Boolean parameterNames;
  private Boolean parameterValues;
  private Boolean line;
  private Boolean module;
  private Boolean includeAll;
  public Boolean getParameters() { return parameters; }
  public void setParameters(Boolean v) { parameters = v; }
  public Boolean getParameterTypes() { return parameterTypes; }
  public void setParameterTypes(Boolean v) { parameterTypes = v; }
  public Boolean getParameterNames() { return parameterNames; }
  public void setParameterNames(Boolean v) { parameterNames = v; }
  public Boolean getParameterValues() { return parameterValues; }
  public void setParameterValues(Boolean v) { parameterValues = v; }
  public Boolean getLine() { return line; }
  public void setLine(Boolean v) { line = v; }
  public Boolean getModule() { return module; }
  public void setModule(Boolean v) { module = v; }
  public Boolean getIncludeAll() { return includeAll; }
  public void setIncludeAll(Boolean v) { includeAll = v; }
  protected Object[] fields() { return join(new Object[] {"parameters", parameters, "parameterTypes", parameterTypes, "parameterNames", parameterNames, "parameterValues", parameterValues, "line", line, "module", module, "includeAll", includeAll}, super.fields()); }
  public void read(com.google.gson.JsonObject o) {
    super.read(o);
    parameters = In.bool(o.get("parameters"), null);
    parameterTypes = In.bool(o.get("parameterTypes"), null);
    parameterNames = In.bool(o.get("parameterNames"), null);
    parameterValues = In.bool(o.get("parameterValues"), null);
    line = In.bool(o.get("line"), null);
    module = In.bool(o.get("module"), null);
    includeAll = In.bool(o.get("includeAll"), null);
  }
}
