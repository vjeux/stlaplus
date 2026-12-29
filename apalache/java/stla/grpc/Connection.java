package stla.grpc;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One client: HTTP/2 without TLS (RFC 9113), as much of it as gRPC needs. This thread reads, and the threads of the calls write. */
final class Connection implements Runnable {
  private static final int DATA = 0, HEADERS = 1, RESET = 3, SETTINGS = 4, PING = 6, AWAY = 7, WINDOW = 8, CONTINUATION = 9, FRAME = 16384, ROOM = 1 << 20;
  private static final byte[] HELLO = "PRI * HTTP/2.0\r\n\r\nSM\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1);
  private final Server server; private final Socket socket; private final Map<Integer, Call> calls = new HashMap<>(); private final Hpack table = new Hpack(); private OutputStream out;
  /** What may still be sent, what a new stream may send, and the longest frame that the client takes. */
  private long window = 65535, start = 65535; private int frame = FRAME, last, behind; private boolean over;

  Connection(Server server, Socket socket) { this.server = server; this.socket = socket; }

  /** Ends the connection. */
  private static final class Wrong extends IOException { final int code; Wrong(int code, String text) { super(text); this.code = code; } }

  @Override public void run() {
    try (Socket s = socket) {
      s.setTcpNoDelay(true); out = new BufferedOutputStream(s.getOutputStream(), 65536); DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream(), 65536));
      // At most 2^31 - 1 calls at once, 1 MiB on the way for each call and for all, and 8 KiB of headers: what the original says.
      frame(SETTINGS, 0, 0, new byte[] {0, 3, 127, -1, -1, -1, 0, 4, 0, 16, 0, 0, 0, 6, 0, 0, 32, 0}, 18); frame(WINDOW, 0, 0, four(ROOM - 65535), 4);
      byte[] h = new byte[HELLO.length]; in.readFully(h); if (!Arrays.equals(h, HELLO)) throw new Wrong(1, "HTTP/2 client preface string missing or corrupt.");
      try { byte[] b = new byte[FRAME]; while (true) read(in, b); }
      catch (Wrong e) { byte[] t = e.getMessage().getBytes(StandardCharsets.UTF_8), x = new byte[8 + t.length]; System.arraycopy(four(last), 0, x, 0, 4); System.arraycopy(four(e.code), 0, x, 4, 4); System.arraycopy(t, 0, x, 8, t.length); frame(AWAY, 0, 0, x, x.length); }
    } catch (IOException e) { /* The client is gone. */ }
    finally { List<Call> l; synchronized (this) { over = true; l = new ArrayList<>(calls.values()); calls.clear(); notifyAll(); } for (Call c : l) c.gone(); }
  }
  private static byte[] four(int n) { return new byte[] {(byte) (n >> 24), (byte) (n >> 16), (byte) (n >> 8), (byte) n}; }
  private static int four(byte[] b, int i) { return (b[i] & 255) << 24 | (b[i + 1] & 255) << 16 | (b[i + 2] & 255) << 8 | b[i + 3] & 255; }

  private void read(DataInputStream in, byte[] b) throws IOException {
    int n = in.readUnsignedByte() << 16 | in.readUnsignedShort(), type = in.readUnsignedByte(), flags = in.readUnsignedByte(), id = in.readInt() & Integer.MAX_VALUE; if (n > FRAME) throw new Wrong(6, "Frame length: " + n + " exceeds maximum: " + FRAME);
    in.readFully(b, 0, n);
    switch (type) {
      case DATA: {
        int at = 0, k = n; if ((flags & 8) != 0) { if (n == 0 || (b[0] & 255) >= n) throw new Wrong(1, "Frame payload too small for padding."); at = 1; k = n - 1 - (b[0] & 255); } Call c; int all = 0, one = 0;
        synchronized (this) { c = calls.get(id); behind += n; if (behind >= ROOM / 2) { all = behind; behind = 0; } if (c != null && (flags & 1) == 0) { c.behind += n; if (c.behind >= ROOM / 2) { one = c.behind; c.behind = 0; } } }
        if (c != null) { c.data(b, at, k); if ((flags & 1) != 0) c.half(); }
        if (all > 0) frame(WINDOW, 0, 0, four(all), 4); if (one > 0) frame(WINDOW, 0, id, four(one), 4); break;
      }
      case HEADERS: {
        int at = 0, k = n; if ((flags & 8) != 0) { if (n == 0) throw new Wrong(6, "Frame length too small."); k = n - (b[0] & 255); at = 1; } if ((flags & 32) != 0) at += 5; if (k < at) throw new Wrong(1, "Frame payload too small for padding.");
        byte[] all = Arrays.copyOfRange(b, at, k);
        for (int f = flags; (f & 4) == 0; ) {
          int m = in.readUnsignedByte() << 16 | in.readUnsignedShort(), t = in.readUnsignedByte(); f = in.readUnsignedByte(); int i = in.readInt() & Integer.MAX_VALUE; if (t != CONTINUATION || i != id || m > FRAME) throw new Wrong(1, "Continuation expected"); int o = all.length; if (o + m > ROOM) throw new Wrong(11, "Header size exceeded max allowed size"); all = Arrays.copyOf(all, o + m); in.readFully(all, o, m);
        }
        List<String> l; try { l = table.read(all, all.length); } catch (IOException e) { throw new Wrong(9, "HPACK: " + e.getMessage()); }
        Call c; synchronized (this) { c = calls.get(id); }
        // More headers for a call that is there can only be its end.
        if (c != null) { c.half(); break; } if ((id & 1) == 0) throw new Wrong(1, "Request stream " + id + " is not correct for server connection"); if (id <= last) break; last = id; begin(id, l, (flags & 1) != 0); break;
      }
      case RESET: { Call c; synchronized (this) { c = calls.remove(id); notifyAll(); } if (c != null) c.gone(); break; }
      case SETTINGS: {
        if ((flags & 1) != 0) break; if (n % 6 != 0) throw new Wrong(6, "Frame length " + n + " invalid.");
        synchronized (this) { for (int i = 0; i < n; i += 6) { int k = (b[i] & 255) << 8 | b[i + 1] & 255, v = four(b, i + 2); if (k == 4) { if (v < 0) throw new Wrong(3, "Setting INITIAL_WINDOW_SIZE is invalid"); for (Call c : calls.values()) c.window += v - start; start = v; } else if (k == 5) { if (v < FRAME || v > 16777215) throw new Wrong(1, "Setting MAX_FRAME_SIZE is invalid"); frame = v; } } notifyAll(); }
        frame(SETTINGS, 1, 0, b, 0); break;
      }
      case PING: if (n != 8) throw new Wrong(6, "Frame length " + n + " incorrect size for ping."); if ((flags & 1) == 0) frame(PING, 1, 0, b, 8); break;
      case WINDOW: { if (n != 4) throw new Wrong(6, "Invalid frame length " + n + "."); int k = four(b, 0) & Integer.MAX_VALUE; synchronized (this) { if (id == 0) window += k; else { Call c = calls.get(id); if (c != null) c.window += k; } notifyAll(); } break; }
      default: // priorities, the client's end, and what nobody knows
    }
  }
  private static String get(List<String> l, String name) { for (int i = 0; i < l.size(); i += 2) if (l.get(i).equals(name)) return l.get(i + 1); return null; }
  /** A new call, or an answer that only HTTP knows. */
  private void begin(int id, List<String> l, boolean end) throws IOException {
    String path = get(l, ":path"), type = get(l, "content-type"), method = get(l, ":method"), packing = get(l, "grpc-encoding");
    if (path == null) { refuse(id, 404, Failure.UNIMPLEMENTED, "Expected path but is missing"); return; } if (!path.startsWith("/")) { refuse(id, 404, Failure.UNIMPLEMENTED, "Expected path to start with /: " + path); return; }
    if (type == null) { refuse(id, 415, Failure.INTERNAL, "Content-Type is missing from the request"); return; }
    if (!type.toLowerCase(Locale.US).startsWith("application/grpc") || type.length() > 16 && type.charAt(16) != '+' && type.charAt(16) != ';') { refuse(id, 415, Failure.INTERNAL, "Content-Type '" + type + "' is not supported"); return; }
    if (!"POST".equals(method)) { refuse(id, 405, Failure.INTERNAL, "Method '" + method + "' is not supported"); return; }
    Call c = new Call(this, id, server.most, packing); synchronized (this) { c.window = start; calls.put(id, c); } if (end) c.half();
    if (packing != null && !packing.equals("identity") && !packing.equals("gzip")) { c.close(Failure.UNIMPLEMENTED, "Can't find decompressor for " + packing); return; }
    server.run(c, path.substring(1));
  }
  private void refuse(int id, int status, int code, String text) throws IOException {
    byte[] t = text.getBytes(StandardCharsets.UTF_8); headers(id, false, ":status", String.valueOf(status), "content-type", "text/plain; charset=utf-8", "grpc-status", String.valueOf(code), "grpc-message", Call.escaped(text)); synchronized (this) { frame(DATA, 1, id, t, t.length); }
  }

  private synchronized void frame(int type, int flags, int id, byte[] b, int n) throws IOException { frame(type, flags, id, b, 0, n); out.flush(); }
  private void frame(int type, int flags, int id, byte[] b, int at, int n) throws IOException { byte[] h = {(byte) (n >> 16), (byte) (n >> 8), (byte) n, (byte) type, (byte) flags, (byte) (id >> 24), (byte) (id >> 16), (byte) (id >> 8), (byte) id}; out.write(h); out.write(b, at, n); }
  synchronized void headers(int id, boolean end, String... h) throws IOException {
    if (over) throw new IOException("the client is gone"); byte[] b = Hpack.write(h); int k = Math.min(b.length, frame); frame(HEADERS, (end ? 1 : 0) | (k == b.length ? 4 : 0), id, b, 0, k);
    while (k < b.length) { int m = Math.min(b.length - k, frame); frame(CONTINUATION, k + m == b.length ? 4 : 0, id, b, k, m); k += m; } out.flush();
  }
  /** Sends as much as the client takes, and waits for more room. */
  void data(Call c, byte[] b) throws IOException, InterruptedException {
    for (int at = 0; at < b.length; ) synchronized (this) {
      while (true) { if (over || calls.get(c.id) != c) throw new IOException("the call is gone"); if (window > 0 && c.window > 0) break; wait(); }
      int n = (int) Math.min(Math.min(window, c.window), Math.min(frame, b.length - at)); window -= n; c.window -= n; frame(DATA, 0, c.id, b, at, n); at += n; if (at == b.length || window == 0 || c.window == 0) out.flush();
    }
  }
  /** The answer is complete. A client that still has something to say need not say it. */
  void ended(Call c, boolean open) throws IOException { synchronized (this) { calls.remove(c.id); } if (open) frame(RESET, 0, c.id, four(0), 4); }
}
