package java.net;

import java.io.*;
import java.util.*;

public final class NetworkInterface {
  private final String name;
  private NetworkInterface(String n) { name = n; }
  public static Enumeration<NetworkInterface> getNetworkInterfaces() throws SocketException { List<NetworkInterface> l = new ArrayList<>(); String[] a = new File("/sys/class/net").list(); if (a != null) for (String s : a) l.add(new NetworkInterface(s)); return Collections.enumeration(l); }
  public String getName() { return name; }
  public byte[] getHardwareAddress() throws SocketException {
    try (BufferedReader r = new BufferedReader(new FileReader("/sys/class/net/" + name + "/address", java.nio.charset.StandardCharsets.ISO_8859_1))) {
      String[] p = r.readLine().split(":");
      byte[] b = new byte[p.length];
      boolean any = false;
      for (int i = 0; i < b.length; i++) { b[i] = (byte) Integer.parseInt(p[i], 16); any |= b[i] != 0; }
      return any && b.length == 6 ? b : null;
    } catch (IOException | NumberFormatException e) { return null; }
  }
}
