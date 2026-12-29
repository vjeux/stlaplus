package stla.grpc;

/** How a call ends other than well: gRPC's number for it, and a text or null. */
public final class Failure extends Exception {
  public static final int UNKNOWN = 2, INVALID_ARGUMENT = 3, NOT_FOUND = 5, RESOURCE_EXHAUSTED = 8, FAILED_PRECONDITION = 9, UNIMPLEMENTED = 12, INTERNAL = 13;
  public final int code; public final String text;
  public Failure(int code, String text) { super(text); this.code = code; this.text = text; }
}
