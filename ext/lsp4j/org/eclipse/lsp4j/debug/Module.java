package org.eclipse.lsp4j.debug;

import org.eclipse.lsp4j.jsonrpc.json.*;
import org.eclipse.lsp4j.jsonrpc.messages.Either;

public class Module extends org.eclipse.lsp4j.jsonrpc.json.Data {
  private Either<Integer, String> id;
  private String name;
  private String path;
  private Boolean isOptimized;
  private Boolean isUserCode;
  private String version;
  private String symbolStatus;
  private String symbolFilePath;
  private String dateTimeStamp;
  private String addressRange;
  public Either<Integer, String> getId() { return id; }
  public void setId(Either<Integer, String> v) { if (v == null) throw missing("id"); id = v; }
  public void setId(Integer v) { if (v == null) throw missing("id"); id = Either.forLeft(v); }
  public void setId(String v) { if (v == null) throw missing("id"); id = Either.forRight(v); }
  public String getName() { return name; }
  public void setName(String v) { if (v == null) throw missing("name"); name = v; }
  public String getPath() { return path; }
  public void setPath(String v) { path = v; }
  public Boolean getIsOptimized() { return isOptimized; }
  public void setIsOptimized(Boolean v) { isOptimized = v; }
  public Boolean getIsUserCode() { return isUserCode; }
  public void setIsUserCode(Boolean v) { isUserCode = v; }
  public String getVersion() { return version; }
  public void setVersion(String v) { version = v; }
  public String getSymbolStatus() { return symbolStatus; }
  public void setSymbolStatus(String v) { symbolStatus = v; }
  public String getSymbolFilePath() { return symbolFilePath; }
  public void setSymbolFilePath(String v) { symbolFilePath = v; }
  public String getDateTimeStamp() { return dateTimeStamp; }
  public void setDateTimeStamp(String v) { dateTimeStamp = v; }
  public String getAddressRange() { return addressRange; }
  public void setAddressRange(String v) { addressRange = v; }
  protected Object[] fields() { return new Object[] {"id", id, "name", name, "path", path, "isOptimized", isOptimized, "isUserCode", isUserCode, "version", version, "symbolStatus", symbolStatus, "symbolFilePath", symbolFilePath, "dateTimeStamp", dateTimeStamp, "addressRange", addressRange}; }
  public void read(com.google.gson.JsonObject o) {
    id = In.integerOrString(o.get("id"));
    name = In.string(o.get("name"));
    path = In.string(o.get("path"));
    isOptimized = In.bool(o.get("isOptimized"), null);
    isUserCode = In.bool(o.get("isUserCode"), null);
    version = In.string(o.get("version"));
    symbolStatus = In.string(o.get("symbolStatus"));
    symbolFilePath = In.string(o.get("symbolFilePath"));
    dateTimeStamp = In.string(o.get("dateTimeStamp"));
    addressRange = In.string(o.get("addressRange"));
  }
}
