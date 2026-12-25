package java.rmi.dgc;

import java.rmi.server.UID;
import java.util.Arrays;

public final class VMID implements java.io.Serializable {
  private static final long serialVersionUID = -538642295484486218L;
  private static final byte[] HOST = new byte[8];
  static { new java.security.SecureRandom().nextBytes(HOST); }
  private final byte[] addr = HOST;
  private final UID uid = new UID();
  @Override public int hashCode() { return uid.hashCode(); }
  @Override public boolean equals(Object obj) { return obj instanceof VMID && uid.equals(((VMID) obj).uid) && Arrays.equals(addr, ((VMID) obj).addr); }
}
