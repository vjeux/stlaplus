package java.rmi.server;

public abstract class RemoteObject implements java.rmi.Remote, java.io.Serializable {
  protected transient RemoteRef ref;
  protected RemoteObject() {}
  public RemoteRef getRef() { return ref; }
}
