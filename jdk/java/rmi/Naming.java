package java.rmi;

import java.net.*;
import java.rmi.registry.*;

/** Names of remote objects as `//host:port/name`. */
public final class Naming {
  private Naming() {}
  private static final class Name { String host, name; int port; }
  private static Name parse(String s) throws MalformedURLException {
    URI u;
    try { u = new URI(s); } catch (URISyntaxException e) { MalformedURLException x = new MalformedURLException("invalid URL String: " + s); x.initCause(e); throw x; }
    if (u.getFragment() != null) throw new MalformedURLException("invalid character, '#', in URL name: " + s);
    if (u.getQuery() != null) throw new MalformedURLException("invalid character, '?', in URL name: " + s);
    if (u.getScheme() != null && !u.getScheme().equals("rmi")) throw new MalformedURLException("invalid URL scheme: " + s);
    Name n = new Name();
    n.name = u.getPath() == null ? null : u.getPath().startsWith("/") ? u.getPath().substring(1) : u.getPath();
    if (n.name != null && n.name.isEmpty()) n.name = null;
    n.host = u.getHost() == null ? "" : u.getHost();
    n.port = u.getPort() < 0 ? Registry.REGISTRY_PORT : u.getPort();
    return n;
  }
  public static Remote lookup(String name) throws NotBoundException, MalformedURLException, RemoteException { Name n = parse(name); Registry r = LocateRegistry.getRegistry(n.host, n.port); return n.name == null ? r : r.lookup(n.name); }
  public static void bind(String name, Remote obj) throws AlreadyBoundException, MalformedURLException, RemoteException { Name n = parse(name); if (obj == null) throw new NullPointerException("cannot bind to null"); LocateRegistry.getRegistry(n.host, n.port).bind(n.name, obj); }
  public static void rebind(String name, Remote obj) throws MalformedURLException, RemoteException { Name n = parse(name); if (obj == null) throw new NullPointerException("cannot bind to null"); LocateRegistry.getRegistry(n.host, n.port).rebind(n.name, obj); }
  public static void unbind(String name) throws RemoteException, NotBoundException, MalformedURLException { Name n = parse(name); LocateRegistry.getRegistry(n.host, n.port).unbind(n.name); }
  public static String[] list(String name) throws RemoteException, MalformedURLException {
    Name n = parse(name);
    String[] l = LocateRegistry.getRegistry(n.host, n.port).list();
    for (int i = 0; i < l.length; i++) l[i] = "//" + n.host + ":" + n.port + "/" + l[i];
    return l;
  }
}
