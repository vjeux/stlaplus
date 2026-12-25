package java.rmi.server;

import java.lang.reflect.*;
import java.rmi.*;

/** Behind the objects that stand for remote ones: sends each call over the network. */
public class RemoteObjectInvocationHandler extends RemoteObject implements InvocationHandler {
  private static final long serialVersionUID = 2L;
  public RemoteObjectInvocationHandler(RemoteRef ref) { super(java.util.Objects.requireNonNull(ref)); }

  @Override public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
    if (method.getDeclaringClass() == Object.class) switch (method.getName()) {
      case "hashCode": return hashCode();
      case "equals": return proxy == args[0] || args[0] != null && Proxy.isProxyClass(args[0].getClass()) && equals(Proxy.getInvocationHandler(args[0]));
      default: {
        Class<?>[] l = proxy.getClass().getInterfaces();
        String n = l.length > 1 && l[0] == Remote.class ? l[1].getName() : l[0].getName();
        return "Proxy[" + n.substring(n.lastIndexOf('.') + 1) + "," + this + "]";
      }
    }
    try { return ref.invoke((Remote) proxy, method, args, Jrmp.hash(method)); }
    catch (RuntimeException e) { throw e; }
    catch (Exception e) {
      for (Class<?> t : method.getExceptionTypes()) if (t.isInstance(e)) throw e;
      throw new UnexpectedException("unexpected exception", e);
    }
  }
}
