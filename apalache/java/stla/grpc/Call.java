package stla.grpc;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.zip.GZIPInputStream;

/** One call: the client's messages, and the answers. A method runs in a thread of its own. */
public final class Call {
  private final Connection connection; final int id; private final int most; private final String packing;
  /** What may still be sent on this stream; under the lock of the connection. */
  long window;
  /** Bytes that came and that the client has not been told about. */
  int behind;
  private final ArrayDeque<byte[]> messages = new ArrayDeque<>(); private byte[] part = new byte[0]; private int from, to; private boolean half, gone, headed, closed; private Failure bad;

  Call(Connection c, int id, int most, String packing) { connection = c; this.id = id; this.most = most; this.packing = packing; }

  synchronized boolean open() { return !half; }
  /** The connection's thread: more bytes. */
  synchronized void data(byte[] b, int at, int n) {
    if (bad != null || gone || closed) return;
    if (part.length - to < n) { byte[] x = to - from + n > part.length ? new byte[Math.max((int) Math.min(2L * part.length, Integer.MAX_VALUE - 16), to - from + n)] : part; System.arraycopy(part, from, x, 0, to - from); to -= from; from = 0; part = x; }
    System.arraycopy(b, at, part, to, n); to += n;
    try {
      while (to - from >= 5) {
        int flag = part[from] & 255; long k = (part[from + 1] & 255L) << 24 | (part[from + 2] & 255) << 16 | (part[from + 3] & 255) << 8 | part[from + 4] & 255;
        if ((flag & 254) != 0) throw new Failure(Failure.INTERNAL, "gRPC frame header malformed: reserved bits not zero");
        if (k > most) throw new Failure(Failure.RESOURCE_EXHAUSTED, "gRPC message exceeds maximum size " + most + ": " + k);
        if (to - from - 5 < k) break;
        byte[] m = java.util.Arrays.copyOfRange(part, from + 5, from + 5 + (int) k); from += 5 + (int) k; messages.add(flag == 0 ? m : unpacked(m));
      }
    } catch (Failure e) { bad = e; }
    if (from == to) { from = to = 0; if (part.length > 1 << 20) part = new byte[0]; }
    notifyAll();
  }
  private byte[] unpacked(byte[] m) throws Failure {
    if (packing == null || packing.equals("identity")) throw new Failure(Failure.INTERNAL, "Can't decode compressed gRPC message as compression not configured");
    try (GZIPInputStream g = new GZIPInputStream(new ByteArrayInputStream(m))) {
      ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[65536]; long all = 0; for (int n; (n = g.read(b)) > 0; ) { all += n; if (all > most) throw new Failure(Failure.RESOURCE_EXHAUSTED, "Decompressed gRPC message exceeds maximum size " + most); o.write(b, 0, n); } return o.toByteArray();
    } catch (IOException e) { throw new Failure(Failure.INTERNAL, null); }
  }
  /** The connection's thread: the client has said all. */
  synchronized void half() { if (to > from && bad == null) bad = new Failure(Failure.INTERNAL, "Encountered end-of-stream mid-frame"); half = true; notifyAll(); }
  /** The connection's thread: nobody listens any more. */
  synchronized void gone() { gone = true; half = true; messages.clear(); part = new byte[0]; from = to = 0; notifyAll(); }

  /** The next message of the client, or null after the last one. */
  public synchronized byte[] next() throws Failure, InterruptedException { while (true) { if (gone) throw new Failure(1, null); if (!messages.isEmpty()) return messages.poll(); if (bad != null) throw bad; if (half) return null; wait(); } }
  /** Until the client gives up. */
  public synchronized void idle() throws InterruptedException { while (!gone) wait(); }
  /** Says that an answer comes. */
  public void head() throws IOException { synchronized (this) { if (headed || closed) return; headed = true; } connection.headers(id, false, ":status", "200", "content-type", "application/grpc", "grpc-encoding", "identity", "grpc-accept-encoding", "gzip"); }
  public void send(byte[] m) throws IOException, InterruptedException { head(); byte[] h = {0, (byte) (m.length >> 24), (byte) (m.length >> 16), (byte) (m.length >> 8), (byte) m.length}; connection.data(this, h); connection.data(this, m); }
  /** The end: 0 stands for a good one. */
  public void close(int code, String text) throws IOException {
    boolean h, open; synchronized (this) { if (closed) return; closed = true; h = headed; open = !half; } String n = String.valueOf(code), t = text == null ? null : escaped(text);
    if (h) { if (t == null) connection.headers(id, true, "grpc-status", n); else connection.headers(id, true, "grpc-status", n, "grpc-message", t); }
    else if (t == null) connection.headers(id, true, ":status", "200", "content-type", "application/grpc", "grpc-status", n); else connection.headers(id, true, ":status", "200", "content-type", "application/grpc", "grpc-status", n, "grpc-message", t);
    connection.ended(this, open);
  }
  /** As gRPC has texts in headers. */
  static String escaped(String s) {
    StringBuilder r = new StringBuilder(); String x = "0123456789ABCDEF";
    for (byte c : s.getBytes(StandardCharsets.UTF_8)) if (c >= 32 && c < 127 && c != '%') r.append((char) c); else r.append('%').append(x.charAt(c >> 4 & 15)).append(x.charAt(c & 15));
    return r.toString();
  }
}
