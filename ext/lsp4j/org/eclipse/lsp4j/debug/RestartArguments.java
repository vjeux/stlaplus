package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;
import org.eclipse.lsp4j.jsonrpc.messages.Either;

public class RestartArguments extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Either<LaunchRequestArguments, AttachRequestArguments> arguments;
  public Either<LaunchRequestArguments, AttachRequestArguments> getArguments() { return arguments; }
  public void setArguments(Either<LaunchRequestArguments, AttachRequestArguments> v) { arguments = v; }
  public void setArguments(LaunchRequestArguments v) { arguments = v == null ? null : Either.forLeft(v); }
  public void setArguments(AttachRequestArguments v) { arguments = v == null ? null : Either.forRight(v); }
  protected Object[] fields() { return new Object[] {"arguments", arguments}; }
  public void read(com.google.gson.JsonObject o) {
    arguments = In.launchOrAttach(o.get("arguments"));
  }
}
