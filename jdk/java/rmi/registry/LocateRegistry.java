package java.rmi.registry;

import java.io.*;
import java.rmi.*;
import java.rmi.server.*;
import java.util.*;

public final class LocateRegistry {
  private LocateRegistry() {}
  public static Registry getRegistry() throws RemoteException { return getRegistry(null, Registry.REGISTRY_PORT); }
  public static Registry getRegistry(int port) throws RemoteException { return getRegistry(null, port); }
  public static Registry getRegistry(String host) throws RemoteException { return getRegistry(host, Registry.REGISTRY_PORT); }
  public static Registry getRegistry(String host, int port) throws RemoteException { return new Far(Jrmp.registry(host, port <= 0 ? Registry.REGISTRY_PORT : port)); }
  public static Registry createRegistry(int port) throws RemoteException { Near r = new Near(); Jrmp.export(r, new ObjID(ObjID.REGISTRY_ID), port, r::call); return r; }

  // The methods have the numbers 0 bind, 1 list, 2 lookup, 3 rebind, 4 unbind.

  /** The registry of this process. */
  private static final class Near implements Registry {
    private final Map<String, Remote> names = new Hashtable<>();
    public Remote lookup(String n) throws NotBoundException { synchronized (names) { Remote r = names.get(n); if (r == null) throw new NotBoundException(n); return r; } }
    public void bind(String n, Remote r) throws AlreadyBoundException { synchronized (names) { if (names.containsKey(n)) throw new AlreadyBoundException(n); names.put(n, r); } }
    public void rebind(String n, Remote r) { names.put(n, r); }
    public void unbind(String n) throws NotBoundException { synchronized (names) { if (names.remove(n) == null) throw new NotBoundException(n); } }
    public String[] list() { synchronized (names) { return names.keySet().toArray(new String[0]); } }

    Jrmp.Send call(int op, ObjectInput i) throws Exception {
      if (i.readLong() != Jrmp.registryHash()) throw new SkeletonMismatchException("interface hash mismatch");
      switch (op) {
        case 0: bind((String) i.readObject(), (Remote) i.readObject()); return o -> { };
        case 1: { String[] l = list(); return o -> o.writeObject(l); }
        case 2: { Remote r = lookup((String) i.readObject()); return o -> o.writeObject(r); }
        case 3: rebind((String) i.readObject(), (Remote) i.readObject()); return o -> { };
        case 4: unbind((String) i.readObject()); return o -> { };
        default: throw new UnmarshalException("invalid method number");
      }
    }
  }

  /** The registry of another process. */
  private static final class Far implements Registry {
    private final Jrmp.Ref ref;
    Far(Jrmp.Ref r) { ref = r; }
    private Object call(int op, Jrmp.Send s, Jrmp.Receive r) throws RemoteException, NotBoundException, AlreadyBoundException {
      try { return Jrmp.call(ref, op, Jrmp.registryHash(), s, r); }
      catch (RuntimeException | RemoteException | NotBoundException | AlreadyBoundException e) { throw e; }
      catch (Exception e) { throw new UnexpectedException("undeclared checked exception", e); }
    }
    public Remote lookup(String n) throws RemoteException, NotBoundException { try { return (Remote) call(2, o -> o.writeObject(n), i -> i.readObject()); } catch (AlreadyBoundException e) { throw new UnexpectedException("undeclared checked exception", e); } }
    public void bind(String n, Remote r) throws RemoteException, AlreadyBoundException { try { call(0, o -> { o.writeObject(n); o.writeObject(r); }, i -> null); } catch (NotBoundException e) { throw new UnexpectedException("undeclared checked exception", e); } }
    public void rebind(String n, Remote r) throws RemoteException { try { call(3, o -> { o.writeObject(n); o.writeObject(r); }, i -> null); } catch (NotBoundException | AlreadyBoundException e) { throw new UnexpectedException("undeclared checked exception", e); } }
    public void unbind(String n) throws RemoteException, NotBoundException { try { call(4, o -> o.writeObject(n), i -> null); } catch (AlreadyBoundException e) { throw new UnexpectedException("undeclared checked exception", e); } }
    public String[] list() throws RemoteException { try { return (String[]) call(1, o -> { }, i -> i.readObject()); } catch (NotBoundException | AlreadyBoundException e) { throw new UnexpectedException("undeclared checked exception", e); } }
  }
}
