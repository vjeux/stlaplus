package org.apache.commons.io;

/** The parts of a file's name. Both slashes separate, on every system. */
public final class FilenameUtils {
  private FilenameUtils() { }
  private static int slash(String s) { return Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\')); }
  private static String checked(String s) { if (s.indexOf(0) >= 0) throw new IllegalArgumentException("Null character present in file/path name. There are no known legitimate use cases for such data, but several injection attacks may use it"); return s; }
  private static int point(String s) {
    if (java.io.File.separatorChar == '\\' && s.indexOf(':', colon(s)) >= 0) throw new IllegalArgumentException("NTFS ADS separator (':') in file name is forbidden.");
    int i = s.lastIndexOf('.'); return slash(s) > i ? -1 : i;
  }
  /** Where a colon would be one of NTFS's streams: not in `C:` at the beginning. */
  private static int colon(String s) { int i = slash(s); return i < 0 ? s.length() == 1 ? 0 : s.length() > 1 && s.charAt(1) == ':' ? 2 : 0 : i + 1; }
  public static String getName(String s) { return s == null ? null : checked(s).substring(slash(s) + 1); }
  public static String getBaseName(String s) { return removeExtension(getName(s)); }
  public static String getExtension(String s) { if (s == null) return null; int i = point(s); return i < 0 ? "" : s.substring(i + 1); }
  public static String removeExtension(String s) { if (s == null) return null; int i = point(checked(s)); return i < 0 ? s : s.substring(0, i); }
}
