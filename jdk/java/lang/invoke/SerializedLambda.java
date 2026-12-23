package java.lang.invoke;

/** Classes with serializable lambdas have a method that takes one. */
public final class SerializedLambda implements java.io.Serializable {
  private SerializedLambda() {}
  public String getCapturingClass() { return null; }
  public String getFunctionalInterfaceClass() { return null; }
  public String getFunctionalInterfaceMethodName() { return null; }
  public String getFunctionalInterfaceMethodSignature() { return null; }
  public String getImplClass() { return null; }
  public String getImplMethodName() { return null; }
  public String getImplMethodSignature() { return null; }
  public int getImplMethodKind() { return 0; }
  public String getInstantiatedMethodType() { return null; }
  public int getCapturedArgCount() { return 0; }
  public Object getCapturedArg(int i) { return null; }
}
