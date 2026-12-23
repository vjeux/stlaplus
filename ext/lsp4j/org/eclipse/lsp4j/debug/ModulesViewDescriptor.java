package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ModulesViewDescriptor extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private ColumnDescriptor[] columns;
  public ColumnDescriptor[] getColumns() { return columns; }
  public void setColumns(ColumnDescriptor[] v) { if (v == null) throw missing("columns"); columns = v; }
  protected Object[] fields() { return new Object[] {"columns", columns}; }
  public void read(com.google.gson.JsonObject o) {
    columns = In.array(o.get("columns"), e -> In.data(e, ColumnDescriptor::new), ColumnDescriptor[]::new);
  }
}
