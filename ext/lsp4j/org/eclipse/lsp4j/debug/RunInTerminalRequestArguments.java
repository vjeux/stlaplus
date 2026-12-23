package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class RunInTerminalRequestArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private RunInTerminalRequestArgumentsKind kind;
  private String title;
  private String cwd;
  private String[] args;
  private java.util.Map<String, String> env;
  private Boolean argsCanBeInterpretedByShell;
  public RunInTerminalRequestArgumentsKind getKind() { return kind; }
  public void setKind(RunInTerminalRequestArgumentsKind v) { kind = v; }
  public String getTitle() { return title; }
  public void setTitle(String v) { title = v; }
  public String getCwd() { return cwd; }
  public void setCwd(String v) { if (v == null) throw missing("cwd"); cwd = v; }
  public String[] getArgs() { return args; }
  public void setArgs(String[] v) { if (v == null) throw missing("args"); args = v; }
  public java.util.Map<String, String> getEnv() { return env; }
  public void setEnv(java.util.Map<String, String> v) { env = v; }
  public Boolean getArgsCanBeInterpretedByShell() { return argsCanBeInterpretedByShell; }
  public void setArgsCanBeInterpretedByShell(Boolean v) { argsCanBeInterpretedByShell = v; }
  protected Object[] fields() { return new Object[] {"kind", kind, "title", title, "cwd", cwd, "args", args, "env", env, "argsCanBeInterpretedByShell", argsCanBeInterpretedByShell}; }
  public void read(com.google.gson.JsonObject o) {
    kind = In.constant(o.get("kind"), RunInTerminalRequestArgumentsKind.values());
    title = In.string(o.get("title"));
    cwd = In.string(o.get("cwd"));
    args = In.array(o.get("args"), e -> In.string(e), String[]::new);
    env = In.map(o.get("env"));
    argsCanBeInterpretedByShell = In.bool(o.get("argsCanBeInterpretedByShell"), null);
  }
}
