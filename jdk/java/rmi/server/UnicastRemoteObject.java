package java.rmi.server;

import java.rmi.*;

/** An object that other processes can call. */
public class UnicastRemoteObject extends RemoteServer {
  private static final long serialVersionUID = 4974527148936298033L;
  private int port;
  protected UnicastRemoteObject() throws RemoteException { this(0); }
  protected UnicastRemoteObject(int port) throws RemoteException { this.port = port; exportObject(this, port); }
  public static Remote exportObject(Remote r, int port) throws RemoteException { return Jrmp.export(r, port); }
  public static boolean unexportObject(Remote r, boolean force) throws NoSuchObjectException { return Jrmp.unexport(r, force); }
}
