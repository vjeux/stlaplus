package java.rmi.dgc;

/** For how long a process holds references. */
public final class Lease implements java.io.Serializable {
  private static final long serialVersionUID = -5713411624328831948L;
  private final VMID vmid;
  private final long value;
  public Lease(VMID id, long duration) { vmid = id; value = duration; }
  public VMID getVMID() { return vmid; }
  public long getValue() { return value; }
}
