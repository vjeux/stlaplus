package java.net;

import java.io.*;
import java.util.*;

/** Asks a name server, over TCP. */
public final class Dns {
  public static final int A = 1, MX = 15;
  /** The answers as text: an address, or `priority host.` for mail servers. Null if the name does not exist. */
  public static List<String> query(String name, int type) throws IOException {
    String server = "127.0.0.1";
    try (BufferedReader r = new BufferedReader(new FileReader("/etc/resolv.conf", java.nio.charset.StandardCharsets.ISO_8859_1))) {
      for (String l; (l = r.readLine()) != null; ) { String[] w = l.trim().split("\\s+"); if (w.length > 1 && w[0].equals("nameserver")) { server = w[1]; break; } }
    } catch (IOException e) { }
    ByteArrayOutputStream q = new ByteArrayOutputStream();
    DataOutputStream o = new DataOutputStream(q);
    o.writeShort(0x5354); o.writeShort(0x0100); o.writeShort(1); o.writeShort(0); o.writeShort(0); o.writeShort(0);
    for (String p : name.split("\\.")) if (!p.isEmpty()) { o.writeByte(p.length()); o.writeBytes(p); }
    o.writeByte(0); o.writeShort(type); o.writeShort(1);
    try (Socket s = new Socket(server, 53)) {
      DataOutputStream out = new DataOutputStream(s.getOutputStream());
      out.write(new byte[] {(byte) (q.size() >> 8), (byte) q.size()});
      q.writeTo(out);
      DataInputStream in = new DataInputStream(s.getInputStream());
      byte[] b = new byte[in.readUnsignedShort()];
      in.readFully(b);
      if ((b[3] & 15) == 3) return null;
      int n = u16(b, 6), at = 12;
      at = skip(b, at) + 4;
      List<String> r = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        at = skip(b, at);
        int t = u16(b, at), len = u16(b, at + 8);
        at += 10;
        if (t == type) r.add(type == A ? (b[at] & 255) + "." + (b[at + 1] & 255) + "." + (b[at + 2] & 255) + "." + (b[at + 3] & 255) : u16(b, at) + " " + name(b, at + 2));
        at += len;
      }
      return r;
    }
  }
  private static int u16(byte[] b, int i) { return (b[i] & 255) << 8 | b[i + 1] & 255; }
  private static int skip(byte[] b, int at) { while (b[at] != 0) { if ((b[at] & 0xc0) == 0xc0) return at + 2; at += b[at] + 1; } return at + 1; }
  private static String name(byte[] b, int at) {
    StringBuilder s = new StringBuilder();
    for (int k = 0; b[at] != 0 && k < 128; k++) { if ((b[at] & 0xc0) == 0xc0) { at = u16(b, at) & 0x3fff; continue; } s.append(new String(b, at + 1, b[at], java.nio.charset.StandardCharsets.ISO_8859_1)).append('.'); at += b[at] + 1; }
    return s.toString();
  }
}
