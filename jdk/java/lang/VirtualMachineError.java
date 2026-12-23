package java.lang;

public abstract class VirtualMachineError extends Error {
  public VirtualMachineError() {}
  public VirtualMachineError(String m) { super(m); }
  public VirtualMachineError(String m, Throwable t) { super(m, t); }
  public VirtualMachineError(Throwable t) { super(t); }
}
