package org.eclipse.lsp4j.debug.launch;

import com.google.gson.*;
import com.google.gson.stream.JsonWriter;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.logging.*;
import org.eclipse.lsp4j.debug.services.*;
import org.eclipse.lsp4j.jsonrpc.Launcher;
import org.eclipse.lsp4j.jsonrpc.json.*;
import org.eclipse.lsp4j.jsonrpc.services.JsonRequest;

/** Speaks the Debug Adapter Protocol over two streams. */
public final class DSPLauncher {
  private static final String ENDPOINT = "org.eclipse.lsp4j.jsonrpc.RemoteEndpoint", SERVICES = "org.eclipse.lsp4j.jsonrpc.services.GenericEndpoint", INPUT = "org.eclipse.lsp4j.jsonrpc.json.StreamMessageProducer";
  /** With the names of the original classes and methods, which are in the text. */
  private static void log(String c, String method, Level l, String m, Throwable e) { Logger.getLogger(c).logp(l, c, method, m, e); }

  public static Launcher<IDebugProtocolClient> createServerLauncher(IDebugProtocolServer server, InputStream in, OutputStream out) { return new Connection(server, in, out); }

  private static final class Connection implements Launcher<IDebugProtocolClient> {
    private final IDebugProtocolServer server;
    private final InputStream in;
    private final OutputStream out;
    private final IDebugProtocolClient remote;
    private int seq;

    Connection(IDebugProtocolServer server, InputStream in, OutputStream out) {
      this.server = server; this.in = in; this.out = out;
      remote = new Events((name, body) -> {
        try { send("event", name, null, true, null, body); }
        catch (IOException e) { DSPLauncher.log(ENDPOINT, "notify", closed(e) ? Level.INFO : Level.WARNING, "Failed to send notification message.", e); }
      });
    }
    public IDebugProtocolClient getRemoteProxy() { return remote; }
    public Future<Void> startListening() {
      ExecutorService x = Executors.newCachedThreadPool();
      Future<Void> f = x.submit(() -> { listen(); return null; });
      x.shutdown();
      return f;
    }
    private static boolean closed(Throwable t) { return t instanceof InterruptedIOException || t instanceof java.nio.charset.CharacterCodingException || "Pipe closed".equals(t.getMessage()) || "Pipe broken".equals(t.getMessage()) || "Socket closed".equals(t.getMessage()) || "Socket is closed".equals(t.getMessage()); }
    /** Whether the other side has gone. Then the debugger waits for the next one. Any other failure of the stream ends it. */
    private static boolean gone(Throwable t) {
      String m = t.getMessage();
      return t instanceof InterruptedIOException || t instanceof java.nio.channels.ClosedChannelException || t instanceof IOException && ("Stream closed".equals(m) || "Pipe closed".equals(m))
          || t instanceof java.net.SocketException && ("Connection reset".equals(m) || "Socket closed".equals(m) || "Broken pipe (Write failed)".equals(m));
    }

    private synchronized void send(String type, String name, Object request, boolean ok, String message, Object body) throws IOException {
      StringWriter s = new StringWriter();
      JsonWriter w = new JsonWriter(s);
      w.setHtmlSafe(true);
      w.beginObject();
      w.name("type").value(type);
      w.name("seq").value(++seq);
      if (type.equals("event")) w.name("event").value(name);
      else {
        w.name("request_seq");
        JsonOut.write(w, request);
        w.name("command").value(name);
        w.name("success").value(ok);
        if (message != null) w.name("message").value(message);
      }
      if (body != null) { w.name("body"); JsonOut.write(w, body); }
      w.endObject();
      byte[] b = s.toString().getBytes(StandardCharsets.UTF_8);
      out.write(("Content-Length: " + b.length + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
      out.write(b);
      out.flush();
    }

    /** Reads messages until the stream ends. */
    private void listen() {
      StringBuilder line = new StringBuilder(), all = new StringBuilder();
      int length = -1;
      String code = "UTF-8";
      try {
        while (true) {
          int c = in.read();
          if (c < 0) return;
          all.append((char) c);
          if (c == '\r') continue;
          if (c != '\n') { line.append((char) c); continue; }
          if (line.length() > 0) {
            int k = line.indexOf(":"), n = line.indexOf("charset=");
            String name = k < 0 ? "" : line.substring(0, k).trim();
            if (name.equals("Content-Length")) try { length = Integer.parseInt(line.substring(k + 1).trim()); } catch (NumberFormatException e) { error(e); }
            if (name.equals("Content-Type") && n >= 0) code = line.substring(n + 8).trim();
            line.setLength(0);
            continue;
          }
          // An empty line ends the headers. What comes next is read anew, with the values that they have at first.
          int n = length;
          String set = code, input = all.toString();
          length = -1;
          code = "UTF-8";
          all.setLength(0);
          if (n < 0) { error(new IllegalStateException("Missing header Content-Length in input \"" + input + "\"")); continue; }
          byte[] b = in.readNBytes(n);
          if (b.length < n) return;
          try { handle(new String(b, set)); } catch (Exception e) { error(e); }
        }
      } catch (IOException e) {
        if (!gone(e)) throw new org.eclipse.lsp4j.jsonrpc.JsonRpcException(e);
        DSPLauncher.log(INPUT, "fireStreamClosed", Level.INFO, e.getMessage() == null ? "The input stream was closed." : e.getMessage(), e);
      }
    }
    private static void error(Throwable e) { DSPLauncher.log(INPUT, "fireError", Level.SEVERE, e.getMessage() == null ? "An error occurred while processing an incoming message." : e.getMessage(), e); }

    private void handle(String text) throws IOException {
      JsonObject m = JsonParser.parseString(text).getAsJsonObject();
      if (!m.has("type") || !m.get("type").getAsString().equals("request")) return;
      String name = m.get("command").getAsString();
      JsonElement id = m.get("seq"), a = m.get("arguments");
      Object request = id;
      CompletableFuture<?> f;
      try {
        f = IDebugProtocolServer.request(server, name, a == null || a.isJsonNull() ? null : a.getAsJsonObject());
        if (f == In.UNKNOWN) f = own(name, a);
        if (f == In.UNKNOWN) {
          DSPLauncher.log(SERVICES, "request", Level.WARNING, "Unsupported request method: " + name, null);
          send("response", name, request, false, "Unsupported request method: " + name, null);
          return;
        }
      } catch (Throwable t) { failed(name, request, new RuntimeException(new InvocationTargetException(t))); return; }
      f.whenComplete((r, t) -> {
        try { if (t != null) failed(name, request, t instanceof CompletionException ? t : new CompletionException(t)); else send("response", name, request, true, null, r); }
        catch (IOException e) { DSPLauncher.log(ENDPOINT, "lambda$handleRequest$1", closed(e) ? Level.INFO : Level.SEVERE, "Failed to send response message.", e); }
      });
    }

    private void failed(String name, Object request, Throwable t) throws IOException {
      DSPLauncher.log(ENDPOINT, "fallbackResponseError", Level.SEVERE, "Internal error: " + t.getMessage(), t);
      StringWriter w = new StringWriter();
      t.printStackTrace(new PrintWriter(w, true));
      send("response", name, request, false, "Internal error.", w.toString());
    }

    /** Requests beyond the protocol: methods of the server that are annotated with a name. */
    private CompletableFuture<?> own(String name, JsonElement a) throws Exception {
      for (Method k : server.getClass().getMethods()) {
        JsonRequest r = k.getAnnotation(JsonRequest.class);
        if (r == null || !r.value().equals(name)) continue;
        Object[] args = new Object[k.getParameterCount()];
        if (args.length == 1 && a != null && a.isJsonObject()) {
          Class<?> t = k.getParameterTypes()[0];
          args[0] = t.getConstructor().newInstance();
          for (Method s : t.getMethods()) {
            if (!s.getName().startsWith("set") || s.getParameterCount() != 1) continue;
            JsonElement v = a.getAsJsonObject().get(Character.toLowerCase(s.getName().charAt(3)) + s.getName().substring(4));
            Class<?> p = s.getParameterTypes()[0];
            if (v == null) continue;
            s.invoke(args[0], p == Integer.class || p == int.class ? In.integer(v, null) : p == Boolean.class || p == boolean.class ? In.bool(v, null) : p == String.class ? In.string(v) : In.any(v));
          }
        }
        return (CompletableFuture<?>) k.invoke(server, args);
      }
      return In.UNKNOWN;
    }
  }
}
