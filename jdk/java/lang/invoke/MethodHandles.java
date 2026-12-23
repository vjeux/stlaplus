package java.lang.invoke;

import java.lang.reflect.Method;

public class MethodHandles {
  public static Lookup publicLookup() { return new Lookup(); }
  public static Lookup lookup() { return new Lookup(); }
  public static final class Lookup { public MethodHandle unreflect(Method m) throws IllegalAccessException { return new MethodHandle(m, false); } }
}
