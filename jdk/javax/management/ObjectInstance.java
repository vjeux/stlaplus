package javax.management;

public class ObjectInstance {
  private final ObjectName name;
  public ObjectInstance(ObjectName n) { name = n; }
  public ObjectName getObjectName() { return name; }
}
