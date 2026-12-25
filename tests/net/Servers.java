import java.io.*; import java.net.*; import java.nio.charset.StandardCharsets; import java.nio.file.*; import java.util.*;
/** Servers LOGDIR : DNS 53/udp, SMTP 25, HTTP 80 on 127.0.0.1, all sessions logged. */
public class Servers {
  static Path d;
  static synchronized void log(String f, String s) throws IOException { Files.writeString(d.resolve(f), s, StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
  public static void main(String[] a) throws Exception {
    d = Paths.get(a[0]); Files.createDirectories(d);
    DatagramSocket u = new DatagramSocket(53, InetAddress.getByName("127.0.0.1"));
    ServerSocket s25 = new ServerSocket(25, 10, InetAddress.getByName("127.0.0.1")), s80 = new ServerSocket(80, 10, InetAddress.getByName("127.0.0.1"));
    new Thread(() -> dns(u)).start(); ServerSocket s53 = new ServerSocket(53, 10, InetAddress.getByName("127.0.0.1")); new Thread(() -> dnsTcp(s53)).start(); new Thread(() -> smtp(s25)).start(); new Thread(() -> http(s80)).start();
    Files.writeString(d.resolve("ready"), "x");
  }
  static void dnsTcp(ServerSocket s) {
    while (true) try (Socket c = s.accept()) { DataInputStream i = new DataInputStream(c.getInputStream()); byte[] b = new byte[i.readUnsignedShort()]; i.readFully(b); byte[] r = answer(b, " tcp"); DataOutputStream o = new DataOutputStream(c.getOutputStream()); o.writeShort(r.length); o.write(r); } catch (Exception e) { e.printStackTrace(); }
  }
  static void dns(DatagramSocket u) {
    while (true) try { byte[] b = new byte[1500]; DatagramPacket p = new DatagramPacket(b, b.length); u.receive(p); byte[] r = answer(b, ""); u.send(new DatagramPacket(r, r.length, p.getSocketAddress())); } catch (Exception e) { e.printStackTrace(); }
  }
  static byte[] answer(byte[] b, String how) throws Exception {
      int i = 12; StringBuilder n = new StringBuilder(); while (b[i] != 0) { int l = b[i++]; n.append(new String(b, i, l, StandardCharsets.ISO_8859_1)).append('.'); i += l; } i++;
      int type = (b[i] & 255) << 8 | b[i + 1] & 255; int qend = i + 4;
      log("dns", n + " type " + type + how + "\n");
      ByteArrayOutputStream o = new ByteArrayOutputStream(); DataOutputStream w = new DataOutputStream(o);
      String q = n.toString().toLowerCase(); List<byte[]> ans = new ArrayList<>();
      if (type == 15 && q.equals("test.example.")) { ans.add(mx(20, "mail2.test.example")); ans.add(mx(10, "mail.test.example")); }
      if (type == 1 && q.startsWith("mail")) ans.add(new byte[] {127, 0, 0, 1});
      if (type == 1 && q.startsWith("tlaplus-execution")) ans.add(new byte[] {127, 0, 0, 1});
      boolean known = q.endsWith("example.") || q.startsWith("tlaplus-execution") || q.equals("nomx.example.");
      w.write(b, 0, 2); w.writeShort(known ? 0x8580 : 0x8583); w.writeShort(1); w.writeShort(ans.size()); w.writeShort(0); w.writeShort(0); w.write(b, 12, qend - 12);
      for (byte[] r : ans) { w.writeShort(0xc00c); w.writeShort(type); w.writeShort(1); w.writeInt(60); w.writeShort(r.length); w.write(r); }
      return o.toByteArray();
  }
  static byte[] mx(int pref, String h) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); o.write(pref >> 8); o.write(pref); for (String l : h.split("\\.")) { o.write(l.length()); o.write(l.getBytes()); } o.write(0); return o.toByteArray(); }
  static void smtp(ServerSocket s) {
    while (true) try (Socket c = s.accept()) {
      BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.ISO_8859_1)); OutputStream o = c.getOutputStream();
      o.write("220 sim ESMTP\r\n".getBytes()); boolean data = false; StringBuilder b = new StringBuilder("--- connection\n");
      for (String l; (l = r.readLine()) != null; ) {
        b.append(l).append('\n');
        if (data) { if (l.equals(".")) { data = false; o.write("250 2.0.0 Ok: queued\r\n".getBytes()); } continue; }
        String k = l.toUpperCase();
        if (k.startsWith("EHLO")) o.write("250-sim\r\n250-8BITMIME\r\n250 SIZE 10000000\r\n".getBytes()); else if (k.equals("DATA")) { data = true; o.write("354 go\r\n".getBytes()); } else if (k.equals("QUIT")) { o.write("221 bye\r\n".getBytes()); break; } else if (k.startsWith("RCPT") && k.contains("BAD@")) o.write("550 5.1.1 no such user\r\n".getBytes()); else o.write("250 ok\r\n".getBytes());
      }
      log("smtp", b.toString());
    } catch (Exception e) { e.printStackTrace(); }
  }
  static void http(ServerSocket s) {
    while (true) try (Socket c = s.accept()) {
      BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.ISO_8859_1)); StringBuilder b = new StringBuilder("--- request\n");
      for (String l; (l = r.readLine()) != null && !l.isEmpty(); ) b.append(l).append('\n');
      c.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n".getBytes()); log("http", b.toString());
    } catch (Exception e) { e.printStackTrace(); }
  }
}
