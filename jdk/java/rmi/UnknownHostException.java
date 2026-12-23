package java.rmi;

public class UnknownHostException extends RemoteException {
  public UnknownHostException(String m) { super(m); }
  public UnknownHostException(String m, Throwable t) { super(m, t); }
}
