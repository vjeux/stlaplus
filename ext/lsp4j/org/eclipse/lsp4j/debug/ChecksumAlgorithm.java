package org.eclipse.lsp4j.debug;

public enum ChecksumAlgorithm implements org.eclipse.lsp4j.jsonrpc.json.Named {
  MD5("MD5"), SHA1("SHA1"), SHA256("SHA256"), TIMESTAMP("timestamp");

  private final String json;
  ChecksumAlgorithm(String s) { json = s; }
  public String json() { return json; }
}
