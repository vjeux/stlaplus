package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ColumnDescriptor extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String attributeName;
  private String label;
  private String format;
  private ColumnDescriptorType type;
  private Integer width;
  public String getAttributeName() { return attributeName; }
  public void setAttributeName(String v) { if (v == null) throw missing("attributeName"); attributeName = v; }
  public String getLabel() { return label; }
  public void setLabel(String v) { if (v == null) throw missing("label"); label = v; }
  public String getFormat() { return format; }
  public void setFormat(String v) { format = v; }
  public ColumnDescriptorType getType() { return type; }
  public void setType(ColumnDescriptorType v) { type = v; }
  public Integer getWidth() { return width; }
  public void setWidth(Integer v) { width = v; }
  protected Object[] fields() { return new Object[] {"attributeName", attributeName, "label", label, "format", format, "type", type, "width", width}; }
  public void read(com.google.gson.JsonObject o) {
    attributeName = In.string(o.get("attributeName"));
    label = In.string(o.get("label"));
    format = In.string(o.get("format"));
    type = In.constant(o.get("type"), ColumnDescriptorType.values());
    width = In.integer(o.get("width"), null);
  }
}
