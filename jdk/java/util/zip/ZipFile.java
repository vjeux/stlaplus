package java.util.zip;

import java.io.*;
import java.nio.file.Files;
import java.util.*;

/** Reads zip files of moderate size. */
public class ZipFile implements Closeable {
  private final String name;
  private final byte[] b;
  private long front;
  private final Map<String, ZipEntry> entries = new LinkedHashMap<>();
  public ZipFile(String name) throws IOException { this(new File(name)); }
  public ZipFile(File file) throws IOException {
    name = file.getPath();
    b = Files.readAllBytes(file.toPath());
    int end = b.length - 22;
    while (end >= 0 && number(end, 4) != 0x06054b50) end--;
    if (end < 0) throw new ZipException("zip END header not found");
    // Something may stand in front of the file: all places count from where it begins.
    long at = end - number(end + 12, 4);
    front = at - number(end + 16, 4);
    if (at < 0 || front < 0) throw new ZipException("invalid END header (bad central directory " + (at < 0 ? "size)" : "offset)"));
    for (long n = number(end + 10, 2); n > 0; n--) {
      int p = (int) at, l = (int) number(p + 28, 2);
      if (number(p, 4) != 0x02014b50) throw new ZipException("invalid CEN header (bad signature)");
      ZipEntry e = new ZipEntry(new String(b, p + 46, l, java.nio.charset.StandardCharsets.UTF_8));
      e.method = (int) number(p + 10, 2);
      e.packed = number(p + 20, 4);
      e.size = number(p + 24, 4);
      e.at = number(p + 42, 4);
      entries.put(e.getName(), e);
      at += 46 + l + number(p + 30, 2) + number(p + 32, 2);
    }
  }
  private long number(int at, int n) { long v = 0; for (int i = n - 1; i >= 0; i--) v = v << 8 | b[at + i] & 0xff; return v; }
  public String getName() { return name; }
  public int size() { return entries.size(); }
  public Enumeration<? extends ZipEntry> entries() { return Collections.enumeration(entries.values()); }
  public ZipEntry getEntry(String name) { return entries.get(name); }
  /** META-INF/MANIFEST.MF, or null. Upper and lower case do not matter. */
  public byte[] manifest() throws IOException {
    ZipEntry e = getEntry("META-INF/MANIFEST.MF");
    if (e == null) for (String s : entries.keySet()) if (s.equalsIgnoreCase("META-INF/MANIFEST.MF")) e = getEntry(s);
    return e == null ? null : getInputStream(e).readAllBytes();
  }
  public InputStream getInputStream(ZipEntry entry) throws IOException {
    int p = (int) (front + entry.at);
    ByteArrayInputStream in = new ByteArrayInputStream(b, p + 30 + (int) number(p + 26, 2) + (int) number(p + 28, 2), (int) entry.packed);
    return entry.method == ZipEntry.STORED ? in : new GZIPInputStream(in, true);
  }
  @Override public void close() {}
}
