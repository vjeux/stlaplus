package org.eclipse.lsp4j.jsonrpc;

import java.util.concurrent.Future;

/** Connects a local service with a remote one. */
public interface Launcher<T> {
  Future<Void> startListening();
  T getRemoteProxy();
}
