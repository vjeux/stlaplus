package java.util.zip;

public class ZipEntry {
  public static final int STORED = 0, DEFLATED = 8;
  private final String name;
  long at, packed, size, crc = -1;
  int method;
  public ZipEntry(String name) { this.name = java.util.Objects.requireNonNull(name, "name"); }
  public String getName() { return name; }
  public boolean isDirectory() { return name.endsWith("/"); }
  public long getSize() { return size; }
  public long getCompressedSize() { return packed; }
  public int getMethod() { return method; }
  public long getCrc() { return crc; }
  @Override public String toString() { return name; }
}
