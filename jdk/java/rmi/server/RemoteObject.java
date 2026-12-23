package java.rmi.server;

import java.io.*;
import java.rmi.*;

public abstract class RemoteObject implements Remote, Serializable {
  private static final long serialVersionUID = -3215090123894869218L;
  protected transient RemoteRef ref;
  protected RemoteObject() {}
  protected RemoteObject(RemoteRef r) { ref = r; }
  public RemoteRef getRef() { return ref; }
  public static Remote toStub(Remote r) throws NoSuchObjectException {
    if (java.lang.reflect.Proxy.isProxyClass(r.getClass())) return r;
    Remote s = Jrmp.stub(r);
    if (s == null) throw new NoSuchObjectException("object not exported");
    return s;
  }
  @Override public int hashCode() { return ref == null ? super.hashCode() : ref.remoteHashCode(); }
  @Override public boolean equals(Object o) { return !(o instanceof RemoteObject) ? o != null && o.equals(this) : ref == null ? o == this : ref.remoteEquals(((RemoteObject) o).ref); }
  @Override public String toString() { String n = getClass().getName(); n = n.substring(n.lastIndexOf('.') + 1); return ref == null ? n : n + "[" + ref.remoteToString() + "]"; }

  private void writeObject(ObjectOutputStream o) throws IOException {
    if (ref == null) throw new MarshalException("Invalid remote object");
    o.writeUTF(ref.getRefClass(o));
    ref.writeExternal(o);
  }
  private void readObject(ObjectInputStream i) throws IOException, ClassNotFoundException { ref = Jrmp.Ref.read(i.readUTF(), i); }
}
