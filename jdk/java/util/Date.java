package java.util;

public class Date implements java.io.Serializable, Cloneable, Comparable<Date> {
  private long time;
  public Date() { this(System.currentTimeMillis()); }
  public Date(long t) { time = t; }
  public long getTime() { return time; }
  public void setTime(long t) { time = t; }
  public boolean before(Date d) { return time < d.time; }
  public boolean after(Date d) { return time > d.time; }
  public int compareTo(Date d) { return Long.compare(time, d.time); }
  public boolean equals(Object o) { return o instanceof Date && time == ((Date) o).time; }
  public int hashCode() { return Long.hashCode(time); }
  public Object clone() { return new Date(time); }
  public String toString() { TimeZone z = TimeZone.getDefault(); DateText t = new DateText(time, z); return t.format("EEE MMM dd HH:mm:ss zzz ", z, Locale.US) + t.year; }
  public java.time.Instant toInstant() { return java.time.Instant.ofEpochMilli(time); }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { o.defaultWriteObject(); o.writeLong(time); }
  private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException { i.defaultReadObject(); time = i.readLong(); }
}
