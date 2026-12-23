package java.rmi;

public class AccessException extends RemoteException {
  public AccessException(String m) { super(m); }
  public AccessException(String m, Throwable t) { super(m, t); }
}
