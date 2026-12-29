package tojava;

/** `VarHandle.releaseFence`. The port has a native method for it. */
public final class Fence { private Fence() { } public static void release() { java.lang.invoke.VarHandle.releaseFence(); } }
