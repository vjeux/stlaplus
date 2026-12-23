package java.security;

public class CodeSource {
  private final java.net.URL url;
  public CodeSource(java.net.URL u) { url = u; }
  public final java.net.URL getLocation() { return url; }
}
