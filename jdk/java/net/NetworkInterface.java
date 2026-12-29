package java.net;

import java.io.*;
import java.util.*;

public final class NetworkInterface {
  private final String name;
  private NetworkInterface(String n) { name = n; }
  public static Enumeration<NetworkInterface> getNetworkInterfaces() throws SocketException { List<NetworkInterface> l = new ArrayList<>(); String[] a = Sys.windows() ? asked(5) : new File("/sys/class/net").list(); if (a != null) for (String s : a) l.add(new NetworkInterface(s)); return Collections.enumeration(l); }
  /** On Windows, the system is asked: 4 for the addresses of name servers, 5 for the hardware addresses of all interfaces. */
  static String[] asked(int what) { byte[] b = new byte[8192]; int n = Sys.named(what, new byte[1], b); return n <= 0 ? new String[0] : new String(b, 0, n, java.nio.charset.StandardCharsets.ISO_8859_1).split("\n"); }
  public String getName() { return name; }
  public byte[] getHardwareAddress() throws SocketException {
    try (BufferedReader r = new BufferedReader(Sys.windows() ? new StringReader(name) : new FileReader("/sys/class/net/" + name + "/address", java.nio.charset.StandardCharsets.ISO_8859_1))) {
      String[] p = r.readLine().split(":");
      byte[] b = new byte[p.length];
      boolean any = false;
      for (int i = 0; i < b.length; i++) { b[i] = (byte) Integer.parseInt(p[i], 16); any |= b[i] != 0; }
      return any && b.length == 6 ? b : null;
    } catch (IOException | NumberFormatException e) { return null; }
  }
}
