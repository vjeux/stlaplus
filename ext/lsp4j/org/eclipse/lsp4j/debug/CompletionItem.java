package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class CompletionItem extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String label;
  private String text;
  private String sortText;
  private String detail;
  private CompletionItemType type;
  private Integer start;
  private Integer length;
  private Integer selectionStart;
  private Integer selectionLength;
  public String getLabel() { return label; }
  public void setLabel(String v) { if (v == null) throw missing("label"); label = v; }
  public String getText() { return text; }
  public void setText(String v) { text = v; }
  public String getSortText() { return sortText; }
  public void setSortText(String v) { sortText = v; }
  public String getDetail() { return detail; }
  public void setDetail(String v) { detail = v; }
  public CompletionItemType getType() { return type; }
  public void setType(CompletionItemType v) { type = v; }
  public Integer getStart() { return start; }
  public void setStart(Integer v) { start = v; }
  public Integer getLength() { return length; }
  public void setLength(Integer v) { length = v; }
  public Integer getSelectionStart() { return selectionStart; }
  public void setSelectionStart(Integer v) { selectionStart = v; }
  public Integer getSelectionLength() { return selectionLength; }
  public void setSelectionLength(Integer v) { selectionLength = v; }
  protected Object[] fields() { return new Object[] {"label", label, "text", text, "sortText", sortText, "detail", detail, "type", type, "start", start, "length", length, "selectionStart", selectionStart, "selectionLength", selectionLength}; }
  public void read(com.google.gson.JsonObject o) {
    label = In.string(o.get("label"));
    text = In.string(o.get("text"));
    sortText = In.string(o.get("sortText"));
    detail = In.string(o.get("detail"));
    type = In.constant(o.get("type"), CompletionItemType.values());
    start = In.integer(o.get("start"), null);
    length = In.integer(o.get("length"), null);
    selectionStart = In.integer(o.get("selectionStart"), null);
    selectionLength = In.integer(o.get("selectionLength"), null);
  }
}
