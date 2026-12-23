package java.lang.reflect;

public class Modifier {
  public static final int PUBLIC = 1, PRIVATE = 2, PROTECTED = 4, STATIC = 8, FINAL = 16, SYNCHRONIZED = 32, VOLATILE = 64, TRANSIENT = 128, NATIVE = 256, INTERFACE = 512, ABSTRACT = 1024;
  public static boolean isPublic(int m) { return (m & PUBLIC) != 0; }
  public static boolean isPrivate(int m) { return (m & PRIVATE) != 0; }
  public static boolean isProtected(int m) { return (m & PROTECTED) != 0; }
  public static boolean isStatic(int m) { return (m & STATIC) != 0; }
  public static boolean isFinal(int m) { return (m & FINAL) != 0; }
  public static boolean isAbstract(int m) { return (m & ABSTRACT) != 0; }
  public static boolean isInterface(int m) { return (m & INTERFACE) != 0; }
  public static String toString(int m) {
    StringBuilder b = new StringBuilder();
    String[] n = {"public", "protected", "private", "abstract", "static", "final", "transient", "volatile", "synchronized", "native", "interface"};
    int[] k = {1, 4, 2, 1024, 8, 16, 128, 64, 32, 256, 512};
    for (int i = 0; i < k.length; i++) if ((m & k[i]) != 0) b.append(b.length() > 0 ? " " : "").append(n[i]);
    return b.toString();
  }
  public static boolean isTransient(int m) { return (m & TRANSIENT) != 0; }
  public static boolean isVolatile(int m) { return (m & VOLATILE) != 0; }
  public static boolean isSynchronized(int m) { return (m & SYNCHRONIZED) != 0; }
  public static boolean isNative(int m) { return (m & NATIVE) != 0; }
}
