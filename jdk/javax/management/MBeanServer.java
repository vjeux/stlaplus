package javax.management;

import java.util.HashMap;
import java.util.Map;

/** Remembers what is registered. Nobody can connect to it: that needs a Java virtual machine. */
public class MBeanServer {
  private final Map<ObjectName, Object> all = new HashMap<>();
  public synchronized ObjectInstance registerMBean(Object o, ObjectName n) throws InstanceAlreadyExistsException, MBeanRegistrationException, NotCompliantMBeanException { if (all.putIfAbsent(n, o) != null) throw new InstanceAlreadyExistsException(n.toString()); return new ObjectInstance(n); }
  public synchronized void unregisterMBean(ObjectName n) throws InstanceNotFoundException, MBeanRegistrationException { if (all.remove(n) == null) throw new InstanceNotFoundException(n.toString()); }
  public synchronized boolean isRegistered(ObjectName n) { return all.containsKey(n); }
  /** Facts about the machine and the heap that Java publishes here. */
  public Object getAttribute(ObjectName n, String a) throws MBeanException, AttributeNotFoundException, InstanceNotFoundException, ReflectionException {
    if (n.toString().equals("java.lang:type=OperatingSystem") && (a.equals("TotalPhysicalMemorySize") || a.equals("TotalMemorySize"))) return Sys.memory(3);
    throw new AttributeNotFoundException(a);
  }
}
