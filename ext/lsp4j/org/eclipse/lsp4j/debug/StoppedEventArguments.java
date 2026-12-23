package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class StoppedEventArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String reason;
  private String description;
  private Integer threadId;
  private Boolean preserveFocusHint;
  private String text;
  private Boolean allThreadsStopped;
  private Integer[] hitBreakpointIds;
  public String getReason() { return reason; }
  public void setReason(String v) { if (v == null) throw missing("reason"); reason = v; }
  public String getDescription() { return description; }
  public void setDescription(String v) { description = v; }
  public Integer getThreadId() { return threadId; }
  public void setThreadId(Integer v) { threadId = v; }
  public Boolean getPreserveFocusHint() { return preserveFocusHint; }
  public void setPreserveFocusHint(Boolean v) { preserveFocusHint = v; }
  public String getText() { return text; }
  public void setText(String v) { text = v; }
  public Boolean getAllThreadsStopped() { return allThreadsStopped; }
  public void setAllThreadsStopped(Boolean v) { allThreadsStopped = v; }
  public Integer[] getHitBreakpointIds() { return hitBreakpointIds; }
  public void setHitBreakpointIds(Integer[] v) { hitBreakpointIds = v; }
  protected Object[] fields() { return new Object[] {"reason", reason, "description", description, "threadId", threadId, "preserveFocusHint", preserveFocusHint, "text", text, "allThreadsStopped", allThreadsStopped, "hitBreakpointIds", hitBreakpointIds}; }
  public void read(com.google.gson.JsonObject o) {
    reason = In.string(o.get("reason"));
    description = In.string(o.get("description"));
    threadId = In.integer(o.get("threadId"), null);
    preserveFocusHint = In.bool(o.get("preserveFocusHint"), null);
    text = In.string(o.get("text"));
    allThreadsStopped = In.bool(o.get("allThreadsStopped"), null);
    hitBreakpointIds = In.array(o.get("hitBreakpointIds"), e -> In.integer(e, null), Integer[]::new);
  }
}
