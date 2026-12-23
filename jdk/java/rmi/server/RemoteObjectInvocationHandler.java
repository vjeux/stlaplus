package java.rmi.server;

import java.lang.reflect.*;
import java.rmi.*;

/** Behind the objects that stand for remote ones: sends each call over the network. */
public class RemoteObjectInvocationHandler extends RemoteObject implements InvocationHandler {
  private static final long serialVersionUID = 2L;
  public RemoteObjectInvocationHandler(RemoteRef r) { super(java.util.Objects.requireNonNull(r)); }

  @Override public Object invoke(Object proxy, Method m, Object[] args) throws Throwable {
    if (m.getDeclaringClass() == Object.class) switch (m.getName()) {
      case "hashCode": return hashCode();
      case "equals": return proxy == args[0] || args[0] != null && Proxy.isProxyClass(args[0].getClass()) && equals(Proxy.getInvocationHandler(args[0]));
      default: {
        Class<?>[] l = proxy.getClass().getInterfaces();
        String n = l.length > 1 && l[0] == Remote.class ? l[1].getName() : l[0].getName();
        return "Proxy[" + n.substring(n.lastIndexOf('.') + 1) + "," + this + "]";
      }
    }
    try { return ref.invoke((Remote) proxy, m, args, Jrmp.hash(m)); }
    catch (RuntimeException e) { throw e; }
    catch (Exception e) {
      for (Class<?> t : m.getExceptionTypes()) if (t.isInstance(e)) throw e;
      throw new UnexpectedException("unexpected exception", e);
    }
  }
}
