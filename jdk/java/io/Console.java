package java.io;

import java.nio.charset.*;

/** The terminal. What someone types has the same encoding as the output. */
public class Console implements Flushable {
  public static final Console ONE = new Console();
  private final Charset charset;
  private final BufferedReader in;
  private final PrintWriter out;
  private Console() {
    Charset c = Charset.early(System.first("stdout.encoding"));
    charset = c == null ? StandardCharsets.UTF_8 : c;
    in = new BufferedReader(new InputStreamReader(new FileInputStream(FileDescriptor.in), charset));
    out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(FileDescriptor.out), charset), true);
  }
  public Charset charset() { return charset; }
  public String readLine() { return readLine(""); }
  public String readLine(String fmt, Object... args) { if (!fmt.isEmpty()) out.printf(fmt, args); out.flush(); try { return in.readLine(); } catch (IOException e) { throw new IOError(e); } }
  public Console printf(String f, Object... args) { return format(f, args); }
  public Console format(String fmt, Object... args) { out.format(fmt, args).flush(); return this; }
  public PrintWriter writer() { return out; }
  public Reader reader() { return in; }
  public void flush() { out.flush(); }
}
