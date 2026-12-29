package java.util;

/** Only the time itself, not its parts. */
public abstract class Calendar implements java.io.Serializable, Cloneable, Comparable<Calendar> {
  private long time = System.currentTimeMillis();
  protected Calendar() { }
  public static Calendar getInstance() { return new GregorianCalendar(); }
  public final Date getTime() { return new Date(time); }
  public final void setTime(Date date) { time = date.getTime(); }
  public long getTimeInMillis() { return time; }
  public void setTimeInMillis(long ms) { time = ms; }
  @Override public int compareTo(Calendar o) { return Long.compare(time, o.time); }
}
