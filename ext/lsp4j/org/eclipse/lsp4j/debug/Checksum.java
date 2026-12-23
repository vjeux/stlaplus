package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class Checksum extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private ChecksumAlgorithm algorithm;
  private String checksum;
  public ChecksumAlgorithm getAlgorithm() { return algorithm; }
  public void setAlgorithm(ChecksumAlgorithm v) { if (v == null) throw missing("algorithm"); algorithm = v; }
  public String getChecksum() { return checksum; }
  public void setChecksum(String v) { if (v == null) throw missing("checksum"); checksum = v; }
  protected Object[] fields() { return new Object[] {"algorithm", algorithm, "checksum", checksum}; }
  public void read(com.google.gson.JsonObject o) {
    algorithm = In.constant(o.get("algorithm"), ChecksumAlgorithm.values());
    checksum = In.string(o.get("checksum"));
  }
}
