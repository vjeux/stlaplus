package java.rmi.server;

import java.io.*;

/** The number of a remote object in its process. */
public final class ObjID implements Serializable {
  private static final long serialVersionUID = -6386392263968365220L;
  public static final int REGISTRY_ID = 0, ACTIVATOR_ID = 1, DGC_ID = 2;
  private static final UID SPACE = new UID();
  private static final java.util.Random NUMBERS = new java.security.SecureRandom();
  private final long objNum;
  private final UID space;

  public ObjID() { this(NUMBERS.nextLong(), SPACE); }
  /** One that everybody knows. */
  public ObjID(int n) { this(n, new UID((short) 0)); }
  private ObjID(long n, UID space) { objNum = n; this.space = space; }
  public void write(ObjectOutput o) throws IOException { o.writeLong(objNum); space.write(o); }
  public static ObjID read(ObjectInput i) throws IOException { long n = i.readLong(); return new ObjID(n, UID.read(i)); }
  @Override public int hashCode() { return (int) objNum; }
  @Override public boolean equals(Object o) { return o instanceof ObjID && objNum == ((ObjID) o).objNum && space.equals(((ObjID) o).space); }
  @Override public String toString() { return "[" + (space.equals(SPACE) ? "" : space + ", ") + objNum + "]"; }
}
