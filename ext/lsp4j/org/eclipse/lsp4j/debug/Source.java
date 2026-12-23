package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;

public class Source extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private String name;
  private String path;
  private Integer sourceReference;
  private SourcePresentationHint presentationHint;
  private String origin;
  private Source[] sources;
  private Object adapterData;
  private Checksum[] checksums;
  public String getName() { return name; }
  public void setName(String v) { name = v; }
  public String getPath() { return path; }
  public void setPath(String v) { path = v; }
  public Integer getSourceReference() { return sourceReference; }
  public void setSourceReference(Integer v) { sourceReference = v; }
  public SourcePresentationHint getPresentationHint() { return presentationHint; }
  public void setPresentationHint(SourcePresentationHint v) { presentationHint = v; }
  public String getOrigin() { return origin; }
  public void setOrigin(String v) { origin = v; }
  public Source[] getSources() { return sources; }
  public void setSources(Source[] v) { sources = v; }
  public Object getAdapterData() { return adapterData; }
  public void setAdapterData(Object v) { adapterData = v; }
  public Checksum[] getChecksums() { return checksums; }
  public void setChecksums(Checksum[] v) { checksums = v; }
  protected Object[] fields() { return new Object[] {"name", name, "path", path, "sourceReference", sourceReference, "presentationHint", presentationHint, "origin", origin, "sources", sources, "adapterData", adapterData, "checksums", checksums}; }
  public void read(com.google.gson.JsonObject o) {
    name = In.string(o.get("name"));
    path = In.string(o.get("path"));
    sourceReference = In.integer(o.get("sourceReference"), null);
    presentationHint = In.constant(o.get("presentationHint"), SourcePresentationHint.values());
    origin = In.string(o.get("origin"));
    sources = In.array(o.get("sources"), e -> In.data(e, Source::new), Source[]::new);
    adapterData = In.any(o.get("adapterData"));
    checksums = In.array(o.get("checksums"), e -> In.data(e, Checksum::new), Checksum[]::new);
  }
}
