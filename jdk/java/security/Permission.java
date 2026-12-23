package java.security;

public abstract class Permission implements java.io.Serializable {
  private static final long serialVersionUID = -5636570222231596674L;
  private String name;
  public Permission(String name) { this.name = name; }
  public abstract boolean implies(Permission p);
  @Override public abstract boolean equals(Object o);
  @Override public abstract int hashCode();
  public final String getName() { return name; }
  public abstract String getActions();
  @Override public String toString() { String a = getActions(); return "(\"" + getClass().getName() + "\" \"" + name + "\"" + (a == null || a.isEmpty() ? "" : " \"" + a + "\"") + ")"; }
}
