package java.security;

/** A permission with a name, which may end in `.*`. */
public abstract class BasicPermission extends Permission implements java.io.Serializable {
  private static final long serialVersionUID = 6279438298436773498L;
  public BasicPermission(String name) { super(name); if (name.isEmpty()) throw new IllegalArgumentException("name can't be empty"); }
  public BasicPermission(String name, String actions) { this(name); }
  @Override public boolean implies(Permission p) {
    if (p == null || p.getClass() != getClass()) return false;
    String a = getName(), b = p.getName();
    return a.equals(b) || a.equals("*") || a.endsWith(".*") && b.length() >= a.length() && b.startsWith(a.substring(0, a.length() - 1));
  }
  @Override public boolean equals(Object obj) { return obj == this || obj != null && obj.getClass() == getClass() && getName().equals(((Permission) obj).getName()); }
  @Override public int hashCode() { return getName().hashCode(); }
  @Override public String getActions() { return ""; }
}
