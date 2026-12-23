package java.rmi;

public class NoSuchObjectException extends RemoteException {
  public NoSuchObjectException(String m) { super(m); }
  public NoSuchObjectException(String m, Throwable t) { super(m, t); }
}
