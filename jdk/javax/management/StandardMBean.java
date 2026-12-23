package javax.management;

public class StandardMBean implements DynamicMBean {
  private final Class<?> type;
  protected StandardMBean(Class<?> c) throws NotCompliantMBeanException { type = c; }
  protected StandardMBean(Class<?> c, boolean mx) throws NotCompliantMBeanException { type = c; }
  public final Class<?> getMBeanInterface() { return type; }
}
