package java.rmi;

public class ConnectException extends RemoteException {
  public ConnectException(String m) { super(m); }
  public ConnectException(String m, Throwable t) { super(m, t); }
}
