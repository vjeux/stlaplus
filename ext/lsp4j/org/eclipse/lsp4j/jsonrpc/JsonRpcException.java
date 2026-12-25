package org.eclipse.lsp4j.jsonrpc;

/** The streams to the other side do not work any more. */
public class JsonRpcException extends RuntimeException { public JsonRpcException(Throwable cause) { super(cause); } }
