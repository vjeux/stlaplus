import java.net.*;
import java.io.*;
public class Net { public static void main(String[] a) throws Exception {
  InetAddress l = InetAddress.getLocalHost();
  System.out.println(l + " " + l.getHostName() + " " + l.getCanonicalHostName());
  System.out.println(InetAddress.getByName("localhost") + " " + InetAddress.getByName("::1") + " " + InetAddress.getByName("127.0.0.1") + " " + InetAddress.getByName("[::1]"));
  try { InetAddress.getByName("no.such.host.invalid"); } catch (UnknownHostException e) { System.out.println(e); }
  for (String h : new String[] {"127.0.0.1", "::1", l.getHostName()}) {
    ServerSocket s = new ServerSocket(0);
    Thread t = new Thread(() -> { try (Socket c = s.accept()) { System.out.println("from " + c.getInetAddress()); c.getOutputStream().write("hi\n".getBytes()); } catch (IOException e) { System.out.println(e); } });
    t.start();
    try (Socket c = new Socket(h, s.getLocalPort())) { System.out.println(new BufferedReader(new InputStreamReader(c.getInputStream())).readLine() + " " + c.getInetAddress()); }
    t.join(); s.close();
  }
  try { new Socket("localhost", 1); } catch (IOException e) { System.out.println(e); }
} }
