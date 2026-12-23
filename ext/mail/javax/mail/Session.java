package javax.mail;

import java.util.Properties;

public final class Session {
  private static Session one;
  private final Properties p;
  private Session(Properties p) { this.p = p; }
  public static synchronized Session getDefaultInstance(Properties p) { if (one == null) one = new Session(p); return one; }
  public String getProperty(String n) { return p.getProperty(n); }
}
