import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Arrays;
import tlc2.TLCGlobals;
import tlc2.tool.AbstractChecker;
import tlc2.tool.liveness.ILiveCheck;
/**
 * Graphs LIBRARY ARGUMENTS OF TLC: like InJava, and at the end it prints the size and a checksum of each of TLC's files with behavior graphs. They must be the same with the compiler and without, byte by byte: then every node, every
 * edge and their order are the same. With the compiler this needs `-Dstla.compile.prove=true`, else TLC's own graph stays empty if there is no counterexample. `-Dtlc2.tool.ModelChecker.vetoCleanup=true` keeps the files.
 */
public class Graphs {
  public static void main(String[] a) throws Throwable {
    System.load(a[0]); System.setProperty("tlc2.tool.ModelChecker.vetoCleanup", "true");
    Runtime.getRuntime().addShutdownHook(new Thread(() -> {
      try {
        Field f = AbstractChecker.class.getDeclaredField("liveCheck"); f.setAccessible(true); if (TLCGlobals.mainChecker == null) return;
        ILiveCheck c = (ILiveCheck) f.get(TLCGlobals.mainChecker); if (c.getNumChecker() == 0) return; c.flushWritesToDiskFiles();
        File[] l = new File(c.getMetaDir()).listFiles((d, n) -> n.startsWith("nodes_") || n.startsWith("ptrs_")); Arrays.sort(l);
        for (File x : l) { byte[] b = Files.readAllBytes(x.toPath()); StringBuilder s = new StringBuilder(); for (byte y : MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x", y)); System.out.println("GRAPH " + x.getName() + ": " + b.length + " bytes, " + s.substring(0, 16)); }
      } catch (Throwable e) { System.out.println("GRAPH can't be read: " + e); }
      System.out.flush();
    }));
    tlc2.TLC.main(Arrays.copyOfRange(a, 1, a.length));
  }
}
