package java.rmi;

public class ServerException extends RemoteException {
  public ServerException(String m) { super(m); }
  public ServerException(String m, Throwable t) { super(m, t); }
}
