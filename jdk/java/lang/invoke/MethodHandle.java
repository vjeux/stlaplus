package java.lang.invoke;

import java.lang.reflect.*;

/** A method to call. The translator turns `invoke` and `invokeExact` into `invokeWithArguments`. */
public final class MethodHandle {
  private final Method m;
  private final boolean spread;
  MethodHandle(Method m, boolean spread) { this.m = m; this.spread = spread; }
  public MethodHandle asSpreader(Class<?> array, int n) { return new MethodHandle(m, true); }
  public MethodHandle asFixedArity() { return this; }
  public Object invokeWithArguments(Object... a) throws Throwable {
    if (spread) a = a[0] == null ? new Object[0] : (Object[]) a[0];
    if (Modifier.isStatic(m.getModifiers())) return Reflection.invokeDirect(m.number(), null, a);
    return Reflection.invokeDirect(m.number(), a[0], java.util.Arrays.copyOfRange(a, 1, a.length));
  }
}
