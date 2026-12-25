package java.util;

public class Date implements java.io.Serializable, Cloneable, Comparable<Date> {
  private long time;
  public Date() { this(System.currentTimeMillis()); }
  public Date(long t) { time = t; }
  public long getTime() { return time; }
  public void setTime(long t) { time = t; }
  public boolean before(Date when) { return time < when.time; }
  public boolean after(Date when) { return time > when.time; }
  public int compareTo(Date anotherDate) { return Long.compare(time, anotherDate.time); }
  public boolean equals(Object obj) { return obj instanceof Date && time == ((Date) obj).time; }
  public int hashCode() { return Long.hashCode(time); }
  public Object clone() { try { return super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); } }
  public String toString() { TimeZone z = TimeZone.getDefault(); DateText t = new DateText(time, z); return t.format("EEE MMM dd HH:mm:ss zzz ", z, Locale.US) + t.year; }
  public java.time.Instant toInstant() { return java.time.Instant.ofEpochMilli(time); }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { s.defaultWriteObject(); s.writeLong(time); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { s.defaultReadObject(); time = s.readLong(); }
}
