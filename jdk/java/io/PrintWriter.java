package java.io;

import java.util.Locale;

public class PrintWriter extends Writer {
  protected Writer out;
  private final boolean autoFlush;
  private boolean trouble;

  public PrintWriter(Writer out) { this(out, false); }
  public PrintWriter(Writer out, boolean flush) { super(out); this.out = out; autoFlush = flush; }
  public PrintWriter(OutputStream out) { this(out, false); }
  public PrintWriter(OutputStream out, boolean flush) { this(new BufferedWriter(new OutputStreamWriter(out)), flush); }
  public PrintWriter(String f) throws FileNotFoundException { this(new BufferedWriter(new OutputStreamWriter(new FileOutputStream(f))), false); }
  public PrintWriter(File f) throws FileNotFoundException { this(new BufferedWriter(new OutputStreamWriter(new FileOutputStream(f))), false); }
  public PrintWriter(String f, String cs) throws FileNotFoundException, UnsupportedEncodingException { this(new BufferedWriter(new OutputStreamWriter(new FileOutputStream(f), cs)), false); }
  public PrintWriter(File f, String cs) throws FileNotFoundException, UnsupportedEncodingException { this(new BufferedWriter(new OutputStreamWriter(new FileOutputStream(f), cs)), false); }

  private void open() throws IOException { if (out == null) throw new IOException("Stream closed"); }
  public void flush() { synchronized (lock) { try { open(); out.flush(); } catch (IOException e) { trouble = true; } } }
  public void close() { synchronized (lock) { if (out == null) return; try { out.close(); } catch (IOException e) { trouble = true; } out = null; } }
  public boolean checkError() { if (out != null) flush(); return trouble; }
  public void write(int c) { synchronized (lock) { try { open(); out.write(c); } catch (IOException e) { trouble = true; } } }
  public void write(char[] c, int off, int n) { synchronized (lock) { try { open(); out.write(c, off, n); } catch (IOException e) { trouble = true; } } }
  public void write(char[] c) { write(c, 0, c.length); }
  public void write(String s, int off, int n) { synchronized (lock) { try { open(); out.write(s, off, n); } catch (IOException e) { trouble = true; } } }
  public void write(String s) { write(s, 0, s.length()); }
  public void print(boolean v) { write(String.valueOf(v)); }
  public void print(char v) { write(v); }
  public void print(int v) { write(String.valueOf(v)); }
  public void print(long v) { write(String.valueOf(v)); }
  public void print(float v) { write(String.valueOf(v)); }
  public void print(double v) { write(String.valueOf(v)); }
  public void print(char[] v) { write(v); }
  public void print(String v) { write(String.valueOf(v)); }
  public void print(Object v) { write(String.valueOf(v)); }
  public void println() { synchronized (lock) { write(System.lineSeparator()); if (autoFlush) flush(); } }
  public void println(boolean v) { synchronized (lock) { print(v); println(); } }
  public void println(char v) { synchronized (lock) { print(v); println(); } }
  public void println(int v) { synchronized (lock) { print(v); println(); } }
  public void println(long v) { synchronized (lock) { print(v); println(); } }
  public void println(float v) { synchronized (lock) { print(v); println(); } }
  public void println(double v) { synchronized (lock) { print(v); println(); } }
  public void println(char[] v) { synchronized (lock) { print(v); println(); } }
  public void println(String v) { synchronized (lock) { print(v); println(); } }
  public void println(Object v) { String s = String.valueOf(v); synchronized (lock) { print(s); println(); } }
  public PrintWriter printf(String f, Object... a) { return format(f, a); }
  public PrintWriter printf(Locale l, String f, Object... a) { return format(l, f, a); }
  public PrintWriter format(String f, Object... a) { synchronized (lock) { try { open(); new java.util.Formatter(this).format(f, a); if (autoFlush) out.flush(); } catch (IOException e) { trouble = true; } } return this; }
  public PrintWriter format(Locale l, String f, Object... a) { synchronized (lock) { try { open(); new java.util.Formatter(this, l).format(f, a); if (autoFlush) out.flush(); } catch (IOException e) { trouble = true; } } return this; }
  public PrintWriter append(CharSequence s) { write(String.valueOf(s)); return this; }
  public PrintWriter append(CharSequence s, int a, int b) { return append((s == null ? "null" : s).subSequence(a, b)); }
  public PrintWriter append(char c) { write(c); return this; }
}
