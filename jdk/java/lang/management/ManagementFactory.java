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
      public List<String> getInputArguments() { return Collections.unmodifiableList(Sys.all('g')); }
    };
  }
  /** The names for the collector that the command line asks for. Without one these are the names of the one that TLC wants: this collector stops all threads and is made for throughput, too. */
  public static List<GarbageCollectorMXBean> getGarbageCollectorMXBeans() {
    List<String> c = Sys.all('c');
    String[] l;
    switch (c.isEmpty() ? "" : c.get(0)) {
      case "G1": l = new String[] {"G1 Young Generation", "G1 Concurrent GC", "G1 Old Generation"}; break;
      case "Serial": l = new String[] {"Copy", "MarkSweepCompact"}; break;
      case "Z": l = Sys.all('g').contains("-XX:+ZGenerational") ? new String[] {"ZGC Minor Cycles", "ZGC Minor Pauses", "ZGC Major Cycles", "ZGC Major Pauses"} : new String[] {"ZGC Cycles", "ZGC Pauses"}; break;
      case "Shenandoah": l = new String[] {"Shenandoah Pauses", "Shenandoah Cycles"}; break;
      case "Epsilon": l = new String[] {"Epsilon Heap"}; break;
      default: l = new String[] {"PS MarkSweep", "PS Scavenge"};
    }
    List<GarbageCollectorMXBean> r = new ArrayList<>();
    for (String s : l) r.add(() -> s);
    return r;
  }
}
