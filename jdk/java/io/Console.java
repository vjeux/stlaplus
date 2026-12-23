package java.io;

public class Console {
  public static final Console ONE = new Console();
  private final BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
  private Console() {}
  public String readLine() { try { return in.readLine(); } catch (IOException e) { throw new IOError(e); } }
  public String readLine(String f, Object... a) { System.out.printf(f, a); System.out.flush(); return readLine(); }
  public Console printf(String f, Object... a) { System.out.printf(f, a); return this; }
  public PrintWriter writer() { return new PrintWriter(System.out, true); }
  public Reader reader() { return in; }
  public void flush() { System.out.flush(); }
}
