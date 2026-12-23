package java.lang.management;

import java.util.List;

public interface RuntimeMXBean {
  String getName();
  long getStartTime();
  long getUptime();
  List<String> getInputArguments();
}
