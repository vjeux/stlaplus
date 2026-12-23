package java.security;

public class ProtectionDomain {
  private final CodeSource source;
  public ProtectionDomain(CodeSource s) { source = s; }
  public final CodeSource getCodeSource() { return source; }
}
