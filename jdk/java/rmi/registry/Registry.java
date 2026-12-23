package java.rmi.registry;

import java.rmi.*;

public interface Registry extends Remote {
  int REGISTRY_PORT = 1099;
  Remote lookup(String name) throws RemoteException, NotBoundException, AccessException;
  void bind(String name, Remote r) throws RemoteException, AlreadyBoundException, AccessException;
  void rebind(String name, Remote r) throws RemoteException, AccessException;
  void unbind(String name) throws RemoteException, NotBoundException, AccessException;
  String[] list() throws RemoteException, AccessException;
}
