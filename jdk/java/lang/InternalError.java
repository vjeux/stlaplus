package java.lang;

public class InternalError extends VirtualMachineError {
  public InternalError() {}
  public InternalError(String m) { super(m); }
  public InternalError(String m, Throwable t) { super(m, t); }
  public InternalError(Throwable t) { super(t); }
}
