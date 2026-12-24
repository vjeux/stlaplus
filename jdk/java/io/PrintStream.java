package java.io;

import java.nio.charset.Charset;
import java.util.Locale;

public class PrintStream extends FilterOutputStream implements Appendable, Closeable {
  private final boolean autoFlush;
  private boolean trouble, closing;
  private Charset charset;
  // Text takes the same way through two buffers as in Java, and then through `write` of this object.
  private OutputStreamWriter charOut;
  private BufferedWriter textOut;
  private void in(Charset c) { charset = c; charOut = new OutputStreamWriter(this, c); textOut = new BufferedWriter(charOut); }
  public Charset charset() { return charset; }

  public PrintStream(OutputStream out) { this(out, false); }
  public PrintStream(OutputStream out, boolean flush) { super(java.util.Objects.requireNonNull(out, "Null output stream")); autoFlush = flush; in(Charset.defaultCharset()); }
  public PrintStream(OutputStream out, boolean flush, String enc) throws UnsupportedEncodingException { this(out, flush); in(Charset.named(enc)); }
  public PrintStream(OutputStream out, boolean flush, Charset c) { this(out, flush); in(c); }
  public PrintStream(String name) throws FileNotFoundException { this(new BufferedOutputStream(new FileOutputStream(name))); }
  public PrintStream(String name, String enc) throws FileNotFoundException, UnsupportedEncodingException { this(name); in(Charset.named(enc)); }
  public PrintStream(File f) throws FileNotFoundException { this(new BufferedOutputStream(new FileOutputStream(f))); }
  public PrintStream(File f, String enc) throws FileNotFoundException, UnsupportedEncodingException { this(f); in(Charset.named(enc)); }

  private void failed(IOException e) { if (e instanceof InterruptedIOException) Thread.currentThread().interrupt(); else trouble = true; }
  private void open() throws IOException { if (out == null) throw new IOException("Stream closed"); }
  public void flush() { synchronized (this) { try { open(); out.flush(); } catch (IOException e) { failed(e); } } }
  public void close() { synchronized (this) { if (closing) return; closing = true; try { textOut.close(); out.close(); } catch (IOException e) { trouble = true; } out = null; } }
  public boolean checkError() { if (out != null) flush(); return trouble; }
  protected void setError() { trouble = true; }
  protected void clearError() { trouble = false; }
  public void write(int b) { try { synchronized (this) { open(); out.write(b); if (b == '\n' && autoFlush) out.flush(); } } catch (IOException e) { failed(e); } }
  public void write(byte[] b, int off, int n) { try { synchronized (this) { open(); out.write(b, off, n); if (autoFlush) out.flush(); } } catch (IOException e) { failed(e); } }
  public void write(byte[] buf) throws IOException { write(buf, 0, buf.length); }

  private void text(String s) { try { synchronized (this) { open(); textOut.write(s); textOut.flushBuffer(); charOut.flushBuffer(); if (autoFlush && s.indexOf('\n') >= 0) out.flush(); } } catch (IOException e) { failed(e); } }
  private void text(char[] s) { try { synchronized (this) { open(); textOut.write(s); textOut.flushBuffer(); charOut.flushBuffer(); if (autoFlush) for (char c : s) if (c == '\n') { out.flush(); break; } } } catch (IOException e) { failed(e); } }
  private void line(String s) { try { synchronized (this) { open(); textOut.write(s); textOut.newLine(); textOut.flushBuffer(); charOut.flushBuffer(); if (autoFlush) out.flush(); } } catch (IOException e) { failed(e); } }
  private void line(char[] s) { try { synchronized (this) { open(); textOut.write(s); textOut.newLine(); textOut.flushBuffer(); charOut.flushBuffer(); if (autoFlush) out.flush(); } } catch (IOException e) { failed(e); } }
  public void print(boolean v) { text(String.valueOf(v)); }
  public void print(char v) { text(String.valueOf(v)); }
  public void print(int v) { text(String.valueOf(v)); }
  public void print(long v) { text(String.valueOf(v)); }
  public void print(float v) { text(String.valueOf(v)); }
  public void print(double v) { text(String.valueOf(v)); }
  public void print(char[] v) { text(v); }
  public void print(String v) { text(String.valueOf(v)); }
  public void print(Object v) { text(String.valueOf(v)); }
  public void println() { line(""); }
  // One write for the whole line, unless a subclass wants to see its parts.
  private boolean plain() { return getClass() == PrintStream.class; }
  public void println(boolean v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(char v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(int v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(long v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(float v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(double v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(char[] v) { if (plain()) line(v); else synchronized (this) { print(v); line(""); } }
  public void println(String v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(Object v) { String s = String.valueOf(v); if (plain()) line(s); else synchronized (this) { print(s); line(""); } }
  public PrintStream printf(String f, Object... a) { return format(f, a); }
  public PrintStream printf(Locale l, String f, Object... a) { return format(l, f, a); }
  public PrintStream format(String f, Object... a) { synchronized (this) { if (out == null) trouble = true; else new java.util.Formatter(this).format(f, a); } return this; }
  public PrintStream format(Locale l, String f, Object... a) { synchronized (this) { if (out == null) trouble = true; else new java.util.Formatter(this, l).format(f, a); } return this; }
  public PrintStream append(CharSequence s) { print(String.valueOf(s)); return this; }
  public PrintStream append(CharSequence s, int a, int b) { return append((s == null ? "null" : s).subSequence(a, b)); }
  public PrintStream append(char c) { print(c); return this; }
}
