package java.rmi.server;

import java.io.*;

/** A number that no other process and no later one of this host has. */
public final class UID implements Serializable {
  private static final long serialVersionUID = 1086053664494604050L;
  private static int process;
  private static long lastTime;
  private static short lastCount;
  private final int unique;
  private final long time;
  private final short count;

  public UID() {
    synchronized (UID.class) {
      if (lastTime == 0) { process = new java.security.SecureRandom().nextInt(); lastTime = System.currentTimeMillis(); lastCount = Short.MIN_VALUE; }
      else if (lastCount == Short.MAX_VALUE) { lastTime = Math.max(lastTime + 1, System.currentTimeMillis()); lastCount = Short.MIN_VALUE; }
      unique = process;
      time = lastTime;
      count = lastCount++;
    }
  }
  /** One that everybody knows. */
  public UID(short n) { this(0, 0, n); }
  private UID(int unique, long time, short count) { this.unique = unique; this.time = time; this.count = count; }
  public void write(DataOutput out) throws IOException { out.writeInt(unique); out.writeLong(time); out.writeShort(count); }
  public static UID read(DataInput in) throws IOException { int u = in.readInt(); long t = in.readLong(); return new UID(u, t, in.readShort()); }
  @Override public int hashCode() { return (int) time + count; }
  @Override public boolean equals(Object obj) { return obj instanceof UID && unique == ((UID) obj).unique && time == ((UID) obj).time && count == ((UID) obj).count; }
  @Override public String toString() { return Integer.toString(unique, 16) + ':' + Long.toString(time, 16) + ':' + Integer.toString(count, 16); }
}
