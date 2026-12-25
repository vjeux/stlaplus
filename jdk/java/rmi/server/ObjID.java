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
  public void write(ObjectOutput out) throws IOException { out.writeLong(objNum); space.write(out); }
  public static ObjID read(ObjectInput in) throws IOException { long n = in.readLong(); return new ObjID(n, UID.read(in)); }
  @Override public int hashCode() { return (int) objNum; }
  @Override public boolean equals(Object obj) { return obj instanceof ObjID && objNum == ((ObjID) obj).objNum && space.equals(((ObjID) obj).space); }
  @Override public String toString() { return "[" + (space.equals(SPACE) ? "" : space + ", ") + objNum + "]"; }
}
