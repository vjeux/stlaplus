package java.lang;

import java.security.Permission;

/** Asked before the program ends or gets another one of these. There is no policy: the plain one allows everything, like Java for classes of its library only. */
public class SecurityManager {
  public SecurityManager() {}
  protected Class<?>[] getClassContext() { return new Class<?>[0]; }
  public Object getSecurityContext() { return null; }
  public void checkPermission(Permission perm) {}
  public void checkPermission(Permission perm, Object context) {}
  public void checkExit(int status) { checkPermission(new RuntimePermission("exitVM." + status)); }
  public ThreadGroup getThreadGroup() { return Thread.currentThread().getThreadGroup(); }
}
