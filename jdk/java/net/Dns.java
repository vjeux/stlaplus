package java.net;

import java.io.*;
import java.util.*;
import javax.naming.*;

/**
 * Asks the name servers of `/etc/resolv.conf` for mail servers, in the way of Java's: over UDP, and over TCP if the answer was too long for that. It goes through all servers up to four times, and waits
 * twice as long in each round, from one second on.
 */
public final class Dns {
  private static final int MX = 15, UDP = 2, TCP = 1;
  private static final class Failed extends IOException { final NamingException why; Failed(NamingException e) { why = e; } }

  /** The answers as `priority host.`. */
  public static List<String> mail(String domain) throws NamingException {
    try { return ask(question(domain)); } catch (NamingException e) { e.setRemainingName(domain.isEmpty() ? "." : domain); throw e; }
  }

  private static byte[] question(String domain) throws NamingException {
    ByteArrayOutputStream q = new ByteArrayOutputStream();
    int id = new Random().nextInt(65536);
    q.writeBytes(new byte[] {(byte) (id >> 8), (byte) id, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0});
    String[] labels = domain.split("\\.", -1);
    for (int i = 0; i < labels.length; i++) {
      byte[] b = labels[i].getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
      if (b.length == 0) { if (i < labels.length - 1) throw new InvalidNameException("Empty label must be the last label in a domain name"); break; }
      if (b.length > 63) throw new InvalidNameException("Label exceeds 63 octets: " + labels[i]);
      q.write(b.length);
      q.writeBytes(b);
    }
    q.writeBytes(new byte[] {0, 0, MX, 0, 1});
    return q.toByteArray();
  }

  /** The addresses in the file. In a line with several of them Java takes all. */
  private static List<InetAddress> servers() {
    List<InetAddress> l = new ArrayList<>();
    if (Sys.windows()) for (String a : NetworkInterface.asked(4)) try { l.add(InetAddress.getByName(a)); } catch (IOException e) { }
    else try (BufferedReader r = new BufferedReader(new FileReader("/etc/resolv.conf", java.nio.charset.StandardCharsets.ISO_8859_1))) {
      for (String s; (s = r.readLine()) != null; ) {
        StringTokenizer t = new StringTokenizer(s);
        if (!t.hasMoreTokens() || !t.nextToken().equals("nameserver")) continue;
        while (t.hasMoreTokens()) { String a = t.nextToken(); if (a.startsWith("#") || a.startsWith(";")) break; l.add(InetAddress.getByName(a)); }
      }
    } catch (IOException e) { }
    if (l.isEmpty()) try { l.add(InetAddress.getByName("127.0.0.1")); } catch (IOException e) { }
    return l;
  }

  private static List<String> ask(byte[] q) throws NamingException {
    List<InetAddress> all = servers();
    boolean[] out = new boolean[all.size()];
    Exception last = null;
    for (int round = 0; round < 4; round++) for (int i = 0; i < out.length; i++) {
      if (out[i]) continue;
      try {
        byte[] b = udp(all.get(i), q, 1000 << round);
        if ((b[2] & 2) != 0) b = tcp(all.get(i), q, 1000 << round);
        return answers(b);
      } catch (Failed e) {
        // Another server may know better, unless there is no such name.
        if (e.why instanceof NameNotFoundException) throw e.why;
        last = e.why;
        out[i] = !(e.why instanceof CommunicationException);
      } catch (IOException e) { last = e; if (e instanceof PortUnreachableException) out[i] = true; }
    }
    if (last instanceof NamingException) throw (NamingException) last;
    CommunicationException e = new CommunicationException("DNS error");
    e.setRootCause(last);
    throw e;
  }

  private static int socket(InetAddress to, int type) throws IOException {
    int f = Sys.socket(to.bytes.length == 4 ? 2 : 10, 0x80000 | type);
    if (f < 0) throw new SocketException(Sys.error(f));
    int e = Sys.connect(f, to.bytes, 53);
    if (e < 0) { Sys.close(f); throw new ConnectException(Sys.error(e)); }
    return f;
  }
  private static byte[] udp(InetAddress to, byte[] q, int ms) throws IOException {
    int f = socket(to, UDP);
    try {
      if (Sys.write(f, q, 0, q.length) < 0) throw new PortUnreachableException();
      long end = System.nanoTime() + ms * 1000000L;
      byte[] b = new byte[8000];
      while (true) {
        long left = (end - System.nanoTime()) / 1000000;
        if (left <= 0 || Sys.poll(f, 1, (int) left) == 0) throw new SocketTimeoutException();
        int n = Sys.read(f, b, 0, b.length, false);
        if (n < 0) throw new PortUnreachableException();
        // Answers to other questions do not count.
        if (b[0] == q[0] && b[1] == q[1]) { check(b); return Arrays.copyOf(b, n); }
      }
    } finally { Sys.close(f); }
  }
  private static byte[] tcp(InetAddress to, byte[] q, int ms) throws IOException {
    try (Socket s = new Socket(to, 53)) {
      s.setSoTimeout(ms);
      DataOutputStream o = new DataOutputStream(s.getOutputStream());
      byte[] all = new byte[q.length + 2];
      all[0] = (byte) (q.length >> 8);
      all[1] = (byte) q.length;
      System.arraycopy(q, 0, all, 2, q.length);
      o.write(all);
      DataInputStream in = new DataInputStream(s.getInputStream());
      byte[] b = new byte[in.readUnsignedShort()];
      in.readFully(b);
      if (b.length < 12) throw new EOFException();
      check(b);
      return b;
    }
  }
  private static void check(byte[] b) throws Failed {
    if (b[2] >= 0) throw new Failed(new CommunicationException("DNS error: expecting response"));
    int k = b[3] & 15;
    if (k == 0) return;
    String[] says = {"", "DNS format error", "DNS server failure", "DNS name not found", "DNS operation not supported", "DNS service refused"};
    String m = (k < says.length ? says[k] : "DNS error") + " [response code " + k + "]";
    throw new Failed(k == 2 ? new ServiceUnavailableException(m) : k == 3 ? new NameNotFoundException(m) : k == 4 || k == 5 ? new OperationNotSupportedException(m) : new NamingException(m));
  }

  private static List<String> answers(byte[] b) throws NamingException {
    try {
      int n = u16(b, 6), at = skip(b, 12) + 4;
      List<String> r = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        at = skip(b, at);
        int t = u16(b, at), len = u16(b, at + 8);
        at += 10;
        if (t == MX) r.add(u16(b, at) + " " + name(b, at + 2));
        at += len;
      }
      return r;
    } catch (IndexOutOfBoundsException e) { throw new CommunicationException("DNS error: corrupted message"); }
  }
  private static int u16(byte[] b, int i) { return (b[i] & 255) << 8 | b[i + 1] & 255; }
  private static int skip(byte[] b, int at) { while (b[at] != 0) { if ((b[at] & 0xc0) == 0xc0) return at + 2; at += b[at] + 1; } return at + 1; }
  private static String name(byte[] b, int at) {
    StringBuilder s = new StringBuilder();
    for (int k = 0; b[at] != 0 && k < 128; k++) { if ((b[at] & 0xc0) == 0xc0) { at = u16(b, at) & 0x3fff; continue; } s.append(new String(b, at + 1, b[at], java.nio.charset.StandardCharsets.ISO_8859_1)).append('.'); at += b[at] + 1; }
    return s.length() == 0 ? "." : s.toString();
  }
}
