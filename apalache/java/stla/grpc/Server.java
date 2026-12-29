package stla.grpc;

import java.io.IOException;
import java.net.*;
import java.util.*;

/** A server for gRPC, without TLS. */
public final class Server {
  /** What answers a call, in a thread of its own. */
  public interface Method { void run(Call c) throws Exception; }
  final int most; private final Map<String, Method> methods = new HashMap<>(); private ServerSocket socket;

  /** No message of a client may be longer than `most` bytes. */
  public Server(int most) { this.most = most; }
  /** `name` is that of the service, a slash and that of the method. */
  public void add(String name, Method m) { methods.put(name, m); }
  public void bind(int port) throws IOException { socket = new ServerSocket(port, 4096); }
  public void serve() { while (true) { Socket s; try { s = socket.accept(); } catch (IOException e) { continue; } begin(new Connection(this, s), "grpc-connection"); } }
  private static void begin(Runnable r, String name) { Thread t = new Thread(r, name); t.setDaemon(true); t.start(); }

  void run(Call c, String name) {
    Method m = methods.get(name);
    begin(() -> {
      try { try { if (m == null) throw new Failure(Failure.UNIMPLEMENTED, "Method not found: " + name); m.run(c); } catch (Failure e) { c.close(e.code, e.text); } catch (IOException e) { throw e; } catch (Exception | Error e) { c.close(Failure.UNKNOWN, "Application error processing RPC"); } }
      catch (IOException e) { /* The client does not listen any more. */ }
    }, "grpc-call");
  }

  /** A method with one question and one answer. It begins when the client has said all. */
  public abstract static class Unary<Q> implements Method {
    /** Any exception stands for bytes that are no such question. */
    protected abstract Q read(Message m) throws Exception;
    protected abstract byte[] answer(Q question) throws Failure;
    @Override public final void run(Call c) throws Exception {
      Q q = null; for (byte[] b; (b = c.next()) != null; ) { if (q != null) { c.close(Failure.INTERNAL, "Too many requests"); return; } q = read(new Message(b)); }
      // The original waits for the question, too, although it cannot come any more.
      if (q == null) { c.idle(); return; }
      c.head(); byte[] a; try { a = answer(q); } catch (Failure e) { throw e; } catch (Throwable e) { throw new Failure(Failure.INTERNAL, null); }
      c.send(a); c.close(0, null);
    }
  }
}
