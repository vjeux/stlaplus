package java.rmi.server;

import java.io.*;
import java.rmi.*;

public abstract class RemoteObject implements Remote, Serializable {
  private static final long serialVersionUID = -3215090123894869218L;
  protected transient RemoteRef ref;
  protected RemoteObject() {}
  protected RemoteObject(RemoteRef newref) { ref = newref; }
  public RemoteRef getRef() { return ref; }
  public static Remote toStub(Remote obj) throws NoSuchObjectException {
    if (java.lang.reflect.Proxy.isProxyClass(obj.getClass())) return obj;
    Remote s = Jrmp.stub(obj);
    if (s == null) throw new NoSuchObjectException("object not exported");
    return s;
  }
  @Override public int hashCode() { return ref == null ? super.hashCode() : ref.remoteHashCode(); }
  @Override public boolean equals(Object obj) { return !(obj instanceof RemoteObject) ? obj != null && obj.equals(this) : ref == null ? obj == this : ref.remoteEquals(((RemoteObject) obj).ref); }
  @Override public String toString() { String n = getClass().getName(); n = n.substring(n.lastIndexOf('.') + 1); return ref == null ? n : n + "[" + ref.remoteToString() + "]"; }

  private void writeObject(ObjectOutputStream out) throws IOException {
    if (ref == null) throw new MarshalException("Invalid remote object");
    out.writeUTF(ref.getRefClass(out));
    ref.writeExternal(out);
  }
  private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException { ref = Jrmp.Ref.read(in.readUTF(), in); }
}
