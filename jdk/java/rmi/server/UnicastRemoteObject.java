package java.rmi.server;

import java.rmi.*;

public class UnicastRemoteObject extends RemoteServer {
  protected UnicastRemoteObject() throws RemoteException {}
  protected UnicastRemoteObject(int port) throws RemoteException {}
  public static Remote exportObject(Remote r, int port) throws RemoteException { return r; }
  public static boolean unexportObject(Remote r, boolean force) throws NoSuchObjectException { return true; }
}
