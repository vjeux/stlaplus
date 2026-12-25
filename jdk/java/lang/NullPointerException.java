package java.lang;

public class NullPointerException extends RuntimeException {
  // What the program wanted to do with the null, and where it came from: the number of a text, or the text. They do not travel with the exception.
  private transient int site;
  private transient String found;
  public NullPointerException() {}
  public NullPointerException(String s) { super(s); }
  NullPointerException(int site, String found) { this.site = site; this.found = found; }
  @Fx("gc") private static native String text(int site);
  @Override public String getMessage() { String m = super.getMessage(); return m != null ? m : site != 0 ? text(site) : found; }
}
