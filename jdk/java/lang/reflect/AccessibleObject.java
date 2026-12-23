package java.lang.reflect;

public class AccessibleObject {
  protected AccessibleObject() {}
  public void setAccessible(boolean b) {}
  public static void setAccessible(AccessibleObject[] l, boolean b) {}
  public final boolean canAccess(Object o) { return true; }
}
