package java.lang.reflect;

public class AccessibleObject {
  protected AccessibleObject() {}
  public void setAccessible(boolean b) {}
  public static void setAccessible(AccessibleObject[] array, boolean b) {}
  public final boolean canAccess(Object obj) { return true; }
}
