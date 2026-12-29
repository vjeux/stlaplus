package tojava;

/** `VarHandle.releaseFence`, in `runtime/natives.blood`. */
public final class Fence {
  @interface Fx { String value(); }
  private Fence() { }
  @Fx("") private static native void fence();
  public static void release() { fence(); }
}
