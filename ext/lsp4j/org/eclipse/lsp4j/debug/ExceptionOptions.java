package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ExceptionOptions extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private ExceptionPathSegment[] path;
  private ExceptionBreakMode breakMode;
  public ExceptionPathSegment[] getPath() { return path; }
  public void setPath(ExceptionPathSegment[] v) { path = v; }
  public ExceptionBreakMode getBreakMode() { return breakMode; }
  public void setBreakMode(ExceptionBreakMode v) { if (v == null) throw missing("breakMode"); breakMode = v; }
  protected Object[] fields() { return new Object[] {"path", path, "breakMode", breakMode}; }
  public void read(com.google.gson.JsonObject o) {
    path = In.array(o.get("path"), e -> In.data(e, ExceptionPathSegment::new), ExceptionPathSegment[]::new);
    breakMode = In.constant(o.get("breakMode"), ExceptionBreakMode.values());
  }
}
