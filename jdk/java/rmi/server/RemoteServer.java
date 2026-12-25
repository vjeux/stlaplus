package java.rmi.server;

public abstract class RemoteServer extends RemoteObject {
  private static final long serialVersionUID = -4100238210092549637L;
  protected RemoteServer() {}
  protected RemoteServer(RemoteRef ref) { super(ref); }
  /** The address of the caller, in a method that somebody calls from elsewhere. */
  public static String getClientHost() throws ServerNotActiveException {
    String h = Jrmp.CLIENT.get();
    if (h == null) throw new ServerNotActiveException("not in a remote call");
    return h;
  }
}
