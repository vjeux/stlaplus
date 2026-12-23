package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class VariablesResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Variable[] variables;
  public Variable[] getVariables() { return variables; }
  public void setVariables(Variable[] v) { if (v == null) throw missing("variables"); variables = v; }
  protected Object[] fields() { return new Object[] {"variables", variables}; }
  public void read(com.google.gson.JsonObject o) {
    variables = In.array(o.get("variables"), e -> In.data(e, Variable::new), Variable[]::new);
  }
}
