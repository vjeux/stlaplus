package java.lang.reflect;

import java.io.Raw;
import java.util.*;

/** The class of an object that sends all calls to a handler is made at run time, see java.lang.UserClass. */
public class Proxy implements java.io.Serializable {
  private static final long serialVersionUID = -2222568056686623797L;
  private static final Map<List<Class<?>>, Class<?>> KNOWN = new HashMap<>();
  protected InvocationHandler h;
  protected Proxy(InvocationHandler h) { this.h = Objects.requireNonNull(h); }
  public static Class<?> getProxyClass(ClassLoader loader, Class<?>... interfaces) {
    for (Class<?> i : interfaces) if (!i.isInterface()) throw new IllegalArgumentException(i.getName() + " is not an interface");
    synchronized (KNOWN) {
      List<Class<?>> k = Arrays.asList(interfaces.clone());
      Class<?> c = KNOWN.get(k);
      if (c == null) KNOWN.put(k, c = Reflection.proxy(loader, interfaces.clone()));
      return c;
    }
  }
  public static Object newProxyInstance(ClassLoader loader, Class<?>[] interfaces, InvocationHandler h) {
    Objects.requireNonNull(h);
    Proxy p = (Proxy) Raw.allocate(getProxyClass(loader, interfaces));
    p.h = h;
    return p;
  }
  public static boolean isProxyClass(Class<?> cl) { return Proxy.class.isAssignableFrom(cl) && cl != Proxy.class; }
  public static InvocationHandler getInvocationHandler(Object proxy) {
    if (!(proxy instanceof Proxy)) throw new IllegalArgumentException("not a proxy instance");
    return ((Proxy) proxy).h;
  }
}
