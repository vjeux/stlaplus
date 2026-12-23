package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class ThreadsResponse extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Thread[] threads;
  public Thread[] getThreads() { return threads; }
  public void setThreads(Thread[] v) { if (v == null) throw missing("threads"); threads = v; }
  protected Object[] fields() { return new Object[] {"threads", threads}; }
  public void read(com.google.gson.JsonObject o) {
    threads = In.array(o.get("threads"), e -> In.data(e, Thread::new), Thread[]::new);
  }
}
