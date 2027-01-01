package java.util.zip;

import java.io.*;
import java.nio.file.Files;
import java.util.*;

/** Reads a zip file. Its table of contents is read at once, and each entry when somebody asks for it. */
public class ZipFile implements Closeable {
  private final String name;
  private final RandomAccessFile file;
  /** The table of contents as it stands in the file; where each entry begins in it; and the entries by the hashes of their names: the last one with a hash, and for each one the one before. */
  private final byte[] b;
  private final int[] begin, last, before;
  /** Where the zip file begins in the file: something may stand in front of it. */
  private final long front;
  private boolean closed;
  public ZipFile(String name) throws IOException { this(new File(name)); }
  public ZipFile(File file) throws IOException {
    name = file.getPath();
    long size = Files.size(file.toPath());
    this.file = new RandomAccessFile(file, "r");
    boolean good = false;
    try {
      // The end of the table: 22 bytes, and a comment of at most 65535 behind them. Most files have none.
      byte[] e = part(Math.max(0, size - 22), (int) Math.min(size, 22));
      if (e.length == 22 && number(e, 0, 4) != 0x06054b50) e = part(Math.max(0, size - 65557), (int) Math.min(size, 65557));
      int end = e.length - 22;
      while (end >= 0 && number(e, end, 4) != 0x06054b50) end--;
      if (end < 0) throw new ZipException("zip END header not found");
      long to = size - e.length + end, at = to - number(e, end + 12, 4);
      front = at - number(e, end + 16, 4);
      if (at < 0 || front < 0) throw new ZipException("invalid END header (bad central directory " + (at < 0 ? "size)" : "offset)"));
      if (to - at > Integer.MAX_VALUE - 16) throw new ZipException("invalid END header (central directory size too large)");
      b = part(at, (int) (to - at));
      begin = new int[(int) number(e, end + 10, 2)];
      int n = 16;
      while (n < begin.length) n <<= 1;
      last = new int[n];
      before = new int[begin.length];
      for (int i = 0, p = 0; i < begin.length; i++) {
        if (p + 46 > b.length || number(b, p, 4) != 0x02014b50) throw new ZipException("invalid CEN header (bad signature)");
        int l = length(p);
        if (p + 46 + l > b.length) throw new ZipException("invalid CEN header (bad header size)");
        int h = hash(b, p + 46, l) & n - 1;
        begin[i] = p;
        before[i] = last[h];
        last[h] = i + 1;
        p += 46 + l + (int) number(b, p + 30, 2) + (int) number(b, p + 32, 2);
      }
      good = true;
    } finally { if (!good) this.file.close(); }
  }
  private static long number(byte[] b, int at, int n) { long v = 0; for (int i = n - 1; i >= 0; i--) v = v << 8 | b[at + i] & 0xff; return v; }
  private synchronized byte[] part(long at, int n) throws IOException { byte[] r = new byte[n]; if (n > 0) { file.seek(at); file.readFully(r); } return r; }
  private int length(int p) { return b[p + 28] & 0xff | (b[p + 29] & 0xff) << 8; }
  /** From the length of a name, the ten bytes in front of the last six (`.class`), and four in the middle: an archive can have thousands of names, and each start of a program would read them all. */
  private static int hash(byte[] b, int at, int l) {
    int h = l, to = at + Math.max(l - 6, 0);
    for (int k = Math.max(at, to - 10); k < to; k++) h = 31 * h + b[k];
    for (int k = at + l / 2, e = Math.min(k + 4, at + l); k < e; k++) h = 31 * h + b[k];
    return h ^ h >>> 15;
  }
  private void open() { if (closed) throw new IllegalStateException("zip file closed"); }
  private ZipEntry entry(int i) {
    int p = begin[i];
    ZipEntry e = new ZipEntry(new String(b, p + 46, length(p), java.nio.charset.StandardCharsets.UTF_8));
    e.method = (int) number(b, p + 10, 2);
    e.crc = number(b, p + 16, 4);
    e.packed = number(b, p + 20, 4);
    e.size = number(b, p + 24, 4);
    e.at = number(b, p + 42, 4);
    return e;
  }
  /** The number of the last entry with this name, or -1. */
  private int find(String name) {
    byte[] s = name.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    for (int i = last[hash(s, 0, s.length) & last.length - 1]; i > 0; i = before[i - 1]) {
      int p = begin[i - 1], k = 0;
      if (length(p) != s.length) continue;
      while (k < s.length && b[p + 46 + k] == s[k]) k++;
      if (k == s.length) return i - 1;
    }
    return -1;
  }
  public String getName() { return name; }
  public int size() { open(); return names().size(); }
  /** The entries in their order. Of several with the same name, the last one counts, in the place of the first. */
  private Map<String, ZipEntry> names() { Map<String, ZipEntry> m = new LinkedHashMap<>(); for (int i = 0; i < begin.length; i++) { ZipEntry e = entry(i); m.put(e.getName(), e); } return m; }
  public Enumeration<? extends ZipEntry> entries() { open(); return Collections.enumeration(names().values()); }
  public ZipEntry getEntry(String name) { open(); int i = find(name); if (i < 0 && !name.endsWith("/")) i = find(name + "/"); return i < 0 ? null : entry(i); }
  /** META-INF/MANIFEST.MF, or null. Upper and lower case do not matter. */
  public byte[] manifest() throws IOException {
    String s = "META-INF/MANIFEST.MF";
    int m = find(s);
    if (m < 0) for (int i = 0; i < begin.length; i++) if (length(begin[i]) == s.length()) {
      int k = 0;
      for (int p = begin[i] + 46; k < s.length(); k++, p++) { int c = b[p] >= 'a' && b[p] <= 'z' ? b[p] - 32 : b[p]; if (c != s.charAt(k)) break; }
      if (k == s.length()) m = i;
    }
    return m < 0 ? null : getInputStream(entry(m)).readAllBytes();
  }
  public InputStream getInputStream(ZipEntry entry) throws IOException {
    open();
    byte[] h = part(front + entry.at, 30), p = part(front + entry.at + 30 + number(h, 26, 2) + number(h, 28, 2), (int) entry.packed);
    if (entry.method == ZipEntry.STORED) return new Part(p, false);
    // Small ones are unpacked at once.
    byte[] r = entry.size <= 1 << 20 && entry.size <= 1032L * p.length ? GZIPInputStream.whole(p, (int) entry.size) : null;
    return r != null ? new Part(r, true) : new GZIPInputStream(new ByteArrayInputStream(p), true);
  }
  /** What an entry holds. As in Java, one that was packed can't be read any more after `close`, and one that was only stored has ended then. */
  private static final class Part extends InputStream {
    private final byte[] b;
    private final boolean packed;
    private int at;
    private boolean closed;
    Part(byte[] b, boolean packed) { this.b = b; this.packed = packed; }
    private void open() throws IOException { if (closed && packed) throw new IOException("Stream closed"); }
    @Override public synchronized int read() throws IOException { open(); return at < b.length ? b[at++] & 0xff : -1; }
    @Override public synchronized int read(byte[] r, int off, int n) throws IOException {
      open();
      Objects.checkFromIndexSize(off, n, r.length);
      if (packed && n == 0) return 0;
      if (at == b.length) return -1;
      n = Math.min(n, b.length - at);
      System.arraycopy(b, at, r, off, n);
      at += n;
      return n;
    }
    /** Nobody else has the bytes, so they need no copy. */
    @Override public synchronized byte[] readAllBytes() throws IOException { open(); byte[] r = at == 0 ? b : Arrays.copyOfRange(b, at, b.length); at = b.length; return r; }
    @Override public synchronized int available() { return b.length - at; }
    @Override public synchronized void close() { closed = true; at = b.length; }
  }
  @Override public synchronized void close() throws IOException { closed = true; file.close(); }
}
