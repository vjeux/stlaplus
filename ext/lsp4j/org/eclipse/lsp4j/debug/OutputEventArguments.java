package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class OutputEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String category;
  private String output;
  private OutputEventArgumentsGroup group;
  private Integer variablesReference;
  private Source source;
  private Integer line;
  private Integer column;
  private Object data;
  public String getCategory() { return category; }
  public void setCategory(String v) { category = v; }
  public String getOutput() { return output; }
  public void setOutput(String v) { if (v == null) throw missing("output"); output = v; }
  public OutputEventArgumentsGroup getGroup() { return group; }
  public void setGroup(OutputEventArgumentsGroup v) { group = v; }
  public Integer getVariablesReference() { return variablesReference; }
  public void setVariablesReference(Integer v) { variablesReference = v; }
  public Source getSource() { return source; }
  public void setSource(Source v) { source = v; }
  public Integer getLine() { return line; }
  public void setLine(Integer v) { line = v; }
  public Integer getColumn() { return column; }
  public void setColumn(Integer v) { column = v; }
  public Object getData() { return data; }
  public void setData(Object v) { data = v; }
  protected Object[] fields() { return new Object[] {"category", category, "output", output, "group", group, "variablesReference", variablesReference, "source", source, "line", line, "column", column, "data", data}; }
  public void read(com.google.gson.JsonObject o) {
    category = In.string(o.get("category"));
    output = In.string(o.get("output"));
    group = In.constant(o.get("group"), OutputEventArgumentsGroup.values());
    variablesReference = In.integer(o.get("variablesReference"), null);
    source = In.data(o.get("source"), Source::new);
    line = In.integer(o.get("line"), null);
    column = In.integer(o.get("column"), null);
    data = In.any(o.get("data"));
  }
}
