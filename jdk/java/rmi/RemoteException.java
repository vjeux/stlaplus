package java.rmi;

public class RemoteException extends java.io.IOException {
  public RemoteException() {}
  public RemoteException(String m) { super(m); }
  public RemoteException(String m, Throwable t) { super(m, t); }
}
