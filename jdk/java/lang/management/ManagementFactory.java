package java.lang.management;

import java.util.*;
import javax.management.MBeanServer;

public class ManagementFactory {
  private static final MBeanServer SERVER = new MBeanServer();
  public static MBeanServer getPlatformMBeanServer() { return SERVER; }
  public static RuntimeMXBean getRuntimeMXBean() {
    long start = System.currentTimeMillis();
    return new RuntimeMXBean() {
      public String getName() { return Sys.getpid() + "@localhost"; }
      public long getStartTime() { return start; }
      public long getUptime() { return System.currentTimeMillis() - start; }
      public List<String> getInputArguments() { List<String> l = new ArrayList<>(); for (int i = 0; Sys.option(i) != null; i++) l.add("-D" + Sys.option(i)); return l; }
    };
  }
  /** The collector stops all threads and is made for throughput, like the one Java calls PS. */
  public static List<GarbageCollectorMXBean> getGarbageCollectorMXBeans() { return Arrays.asList(() -> "PS MarkSweep", () -> "PS Scavenge"); }
}
