package java.io;

import java.nio.charset.Charset;
import java.util.Locale;

public class PrintStream extends FilterOutputStream implements Appendable, Closeable {
  private final boolean autoFlush;
  private boolean trouble, closing;
  private Charset charset = Charset.defaultCharset();

  public PrintStream(OutputStream out) { this(out, false); }
  public PrintStream(OutputStream out, boolean flush) { super(java.util.Objects.requireNonNull(out, "Null output stream")); autoFlush = flush; }
  public PrintStream(OutputStream out, boolean flush, String enc) throws UnsupportedEncodingException { this(out, flush); charset = Charset.named(enc); }
  public PrintStream(OutputStream out, boolean flush, Charset c) { this(out, flush); charset = c; }
  public PrintStream(String name) throws FileNotFoundException { this(new BufferedOutputStream(new FileOutputStream(name))); }
  public PrintStream(String name, String enc) throws FileNotFoundException, UnsupportedEncodingException { this(name); charset = Charset.named(enc); }
  public PrintStream(File f) throws FileNotFoundException { this(new BufferedOutputStream(new FileOutputStream(f))); }
  public PrintStream(File f, String enc) throws FileNotFoundException, UnsupportedEncodingException { this(f); charset = Charset.named(enc); }

  private void failed(IOException e) { if (e instanceof InterruptedIOException) Thread.currentThread().interrupt(); else trouble = true; }
  private void open() throws IOException { if (out == null) throw new IOException("Stream closed"); }
  public void flush() { synchronized (this) { try { open(); out.flush(); } catch (IOException e) { failed(e); } } }
  public void close() { synchronized (this) { if (closing) return; closing = true; try { out.flush(); out.close(); } catch (IOException e) { failed(e); } out = null; } }
  public boolean checkError() { if (out != null) flush(); return trouble; }
  protected void setError() { trouble = true; }
  protected void clearError() { trouble = false; }
  public void write(int b) { try { synchronized (this) { open(); out.write(b); if (b == '\n' && autoFlush) out.flush(); } } catch (IOException e) { failed(e); } }
  public void write(byte[] b, int off, int n) { try { synchronized (this) { open(); out.write(b, off, n); if (autoFlush) out.flush(); } } catch (IOException e) { failed(e); } }
  public void write(byte[] b) throws IOException { write(b, 0, b.length); }

  /** Subclasses see the text in `write`, in pieces of at most 8192 bytes. */
  private void text(String s) {
    try {
      synchronized (this) {
        open();
        byte[] b = s.getBytes(charset);
        for (int i = 0; i < b.length; i += 8192) write(b, i, Math.min(8192, b.length - i));
        if (autoFlush && s.indexOf('\n') >= 0) out.flush();
      }
    } catch (IOException e) { failed(e); }
  }
  public void print(boolean v) { text(String.valueOf(v)); }
  public void print(char v) { text(String.valueOf(v)); }
  public void print(int v) { text(String.valueOf(v)); }
  public void print(long v) { text(String.valueOf(v)); }
  public void print(float v) { text(String.valueOf(v)); }
  public void print(double v) { text(String.valueOf(v)); }
  public void print(char[] v) { text(new String(v)); }
  public void print(String v) { text(String.valueOf(v)); }
  public void print(Object v) { text(String.valueOf(v)); }
  public void println() { text("\n"); }
  // One write for the whole line, unless a subclass wants to see its parts.
  private boolean plain() { return getClass() == PrintStream.class; }
  public void println(boolean v) { if (plain()) text(v + "\n"); else synchronized (this) { print(v); text("\n"); } }
  public void println(char v) { if (plain()) text(v + "\n"); else synchronized (this) { print(v); text("\n"); } }
  public void println(int v) { if (plain()) text(v + "\n"); else synchronized (this) { print(v); text("\n"); } }
  public void println(long v) { if (plain()) text(v + "\n"); else synchronized (this) { print(v); text("\n"); } }
  public void println(float v) { if (plain()) text(v + "\n"); else synchronized (this) { print(v); text("\n"); } }
  public void println(double v) { if (plain()) text(v + "\n"); else synchronized (this) { print(v); text("\n"); } }
  public void println(char[] v) { if (plain()) text(new String(v) + "\n"); else synchronized (this) { print(v); text("\n"); } }
  public void println(String v) { if (plain()) text(v + "\n"); else synchronized (this) { print(v); text("\n"); } }
  public void println(Object v) { String s = String.valueOf(v); if (plain()) text(s + "\n"); else synchronized (this) { print(s); text("\n"); } }
  public PrintStream printf(String f, Object... a) { return format(f, a); }
  public PrintStream printf(Locale l, String f, Object... a) { return format(f, a); }
  public PrintStream format(String f, Object... a) { synchronized (this) { if (out == null) trouble = true; else new java.util.Formatter(this).format(f, a); } return this; }
  public PrintStream format(Locale l, String f, Object... a) { return format(f, a); }
  public PrintStream append(CharSequence s) { print(String.valueOf(s)); return this; }
  public PrintStream append(CharSequence s, int a, int b) { return append((s == null ? "null" : s).subSequence(a, b)); }
  public PrintStream append(char c) { print(c); return this; }
}
