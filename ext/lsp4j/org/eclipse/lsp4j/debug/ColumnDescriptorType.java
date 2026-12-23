package org.eclipse.lsp4j.debug;

public enum ColumnDescriptorType implements org.eclipse.lsp4j.jsonrpc.json.Named {
  STRING("string"), NUMBER("number"), BOOLEAN("boolean"), UNIX_TIMESTAMP_UTC("unixTimestampUTC");

  private final String json;
  ColumnDescriptorType(String s) { json = s; }
  public String json() { return json; }
}
