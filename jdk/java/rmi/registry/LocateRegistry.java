package java.rmi.registry;

import java.rmi.*;

public final class LocateRegistry {
  public static Registry createRegistry(int port) throws RemoteException { throw new RemoteException("remote calls are not available yet"); }
  public static Registry getRegistry(int port) throws RemoteException { throw new RemoteException("remote calls are not available yet"); }
  public static Registry getRegistry(String host, int port) throws RemoteException { return getRegistry(port); }
}
