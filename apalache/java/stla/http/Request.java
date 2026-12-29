package stla.http;

import java.io.*;
import java.util.*;

/** What a client asks. */
public final class Request {
  String method, target, version, path, query; final List<String[]> headers = new ArrayList<>(); InputStream body;
  /** All values of a header, in one row. */
  String all(String name) { StringBuilder s = null; for (String[] h : headers) if (h[0].equalsIgnoreCase(name)) { if (s == null) s = new StringBuilder(h[1]); else s.append(", ").append(h[1]); } return s == null ? null : s.toString(); }
  String header(String name) { for (String[] h : headers) if (h[0].equalsIgnoreCase(name)) return h[1]; return null; }
  boolean has(String name, String token) { String s = all(name); if (s != null) for (String x : s.split(",")) if (x.trim().equalsIgnoreCase(token)) return true; return false; }
  /** The text of the question; reads only as much as is asked for. */
  public InputStream getInputStream() { return body; }
}
