package java.rmi;

public class UnmarshalException extends RemoteException {
  public UnmarshalException(String m) { super(m); }
  public UnmarshalException(String m, Throwable t) { super(m, t); }
}
