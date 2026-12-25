package java.lang;

public final class StackTraceElement implements java.io.Serializable {
  private final String declaringClass, methodName, fileName, classLoaderName, moduleName, moduleVersion;
  private byte format;
  private final int lineNumber;

  public StackTraceElement(String declaringClass, String methodName, String fileName, int lineNumber) { this.declaringClass = declaringClass; this.methodName = methodName; this.fileName = fileName; this.lineNumber = lineNumber; classLoaderName = moduleName = moduleVersion = null; }
  public String getClassName() { return declaringClass; }
  public String getMethodName() { return methodName; }
  public String getFileName() { return fileName; }
  public int getLineNumber() { return lineNumber; }
  public String toString() { return declaringClass + "." + methodName + "(" + (lineNumber == -2 ? "Native Method" : fileName == null ? "Unknown Source" : lineNumber >= 0 ? fileName + ":" + lineNumber : fileName) + ")"; }
  public boolean isNativeMethod() { return lineNumber == -2; }
  @Override public boolean equals(Object obj) {
    if (!(obj instanceof StackTraceElement)) return false;
    StackTraceElement e = (StackTraceElement) obj;
    return lineNumber == e.lineNumber && java.util.Objects.equals(declaringClass, e.declaringClass) && java.util.Objects.equals(methodName, e.methodName) && java.util.Objects.equals(fileName, e.fileName);
  }
  @Override public int hashCode() { return 31 * (31 * (31 * declaringClass.hashCode() + methodName.hashCode()) + java.util.Objects.hashCode(fileName)) + lineNumber; }
}
