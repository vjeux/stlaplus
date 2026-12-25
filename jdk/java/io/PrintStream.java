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
  public PrintStream(OutputStream out, boolean flush, String encoding) throws UnsupportedEncodingException { this(out, flush); in(Charset.named(encoding)); }
  public PrintStream(OutputStream out, boolean flush, Charset charset) { this(out, flush); in(charset); }
  public PrintStream(String fileName) throws FileNotFoundException { this(new BufferedOutputStream(new FileOutputStream(fileName))); }
  public PrintStream(String fileName, String csn) throws FileNotFoundException, UnsupportedEncodingException { this(fileName); in(Charset.named(csn)); }
  public PrintStream(File file) throws FileNotFoundException { this(new BufferedOutputStream(new FileOutputStream(file))); }
  public PrintStream(File file, String csn) throws FileNotFoundException, UnsupportedEncodingException { this(file); in(Charset.named(csn)); }

  private void failed(IOException e) { if (e instanceof InterruptedIOException) Thread.currentThread().interrupt(); else trouble = true; }
  private void open() throws IOException { if (out == null) throw new IOException("Stream closed"); }
  public void flush() { synchronized (this) { try { open(); out.flush(); } catch (IOException e) { failed(e); } } }
  public void close() { synchronized (this) { if (closing) return; closing = true; try { textOut.close(); out.close(); } catch (IOException e) { trouble = true; } out = null; } }
  public boolean checkError() { if (out != null) flush(); return trouble; }
  protected void setError() { trouble = true; }
  protected void clearError() { trouble = false; }
  public void write(int b) { try { synchronized (this) { open(); out.write(b); if (b == '\n' && autoFlush) out.flush(); } } catch (IOException e) { failed(e); } }
  public void write(byte[] buf, int off, int n) { try { synchronized (this) { open(); out.write(buf, off, n); if (autoFlush) out.flush(); } } catch (IOException e) { failed(e); } }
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
  public void print(char[] s) { text(s); }
  public void print(String s) { text(String.valueOf(s)); }
  public void print(Object obj) { text(String.valueOf(obj)); }
  public void println() { line(""); }
  // One write for the whole line, unless a subclass wants to see its parts.
  private boolean plain() { return getClass() == PrintStream.class; }
  public void println(boolean v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(char v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(int v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(long v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(float v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(double v) { if (plain()) line(String.valueOf(v)); else synchronized (this) { print(v); line(""); } }
  public void println(char[] x) { if (plain()) line(x); else synchronized (this) { print(x); line(""); } }
  public void println(String x) { if (plain()) line(String.valueOf(x)); else synchronized (this) { print(x); line(""); } }
  public void println(Object x) { String s = String.valueOf(x); if (plain()) line(s); else synchronized (this) { print(s); line(""); } }
  public PrintStream printf(String f, Object... args) { return format(f, args); }
  public PrintStream printf(Locale l, String f, Object... args) { return format(l, f, args); }
  public PrintStream format(String format, Object... args) { synchronized (this) { if (out == null) trouble = true; else new java.util.Formatter(this).format(format, args); } return this; }
  public PrintStream format(Locale l, String format, Object... args) { synchronized (this) { if (out == null) trouble = true; else new java.util.Formatter(this, l).format(format, args); } return this; }
  public PrintStream append(CharSequence s) { print(String.valueOf(s)); return this; }
  public PrintStream append(CharSequence s, int a, int b) { return append((s == null ? "null" : s).subSequence(a, b)); }
  public PrintStream append(char c) { print(c); return this; }
}
