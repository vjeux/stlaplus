import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Makes the archive of a release for Windows: `java Archive.java stla.exe README.md LICENSE LICENSES stla-windows-x86_64.zip [SECONDS]`. LICENSES is a folder with the licenses of all parts. The same files and the same time (SECONDS since 1970) give the same bytes. Its folder is `stla`, as in the archives for the other systems. */
public class Archive {
  public static void main(String[] a) throws Exception {
    List<String> names = new ArrayList<>(List.of("stla.exe", "README.md", "LICENSE")); List<Path> files = new ArrayList<>(List.of(Path.of(a[0]), Path.of(a[1]), Path.of(a[2])));
    File[] more = new File(a[3]).listFiles(); Arrays.sort(more); for (File f : more) { names.add("licenses/" + f.getName()); files.add(f.toPath()); }
    Path to = Path.of(a[4]); long time = a.length > 5 ? Long.parseLong(a[5]) : System.currentTimeMillis() / 1000;
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(to)))) {
      z.setLevel(9);
      for (int i = 0; i < names.size(); i++) {
        byte[] b = Files.readAllBytes(files.get(i));
        if (i == 0 && !(b.length > 1000 && b[0] == 'M' && b[1] == 'Z')) throw new IOException(a[i] + " is no program for Windows");
        ZipEntry e = new ZipEntry("stla/" + names.get(i));
        e.setTime(time * 1000);
        z.putNextEntry(e);
        z.write(b);
        z.closeEntry();
      }
    }
    byte[] sum = java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(to));
    System.out.println(HexFormat.of().formatHex(sum) + "  " + to.getFileName());
  }
}
