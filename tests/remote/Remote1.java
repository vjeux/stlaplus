import java.io.*;
import java.rmi.*;
import java.rmi.registry.*;
import java.rmi.server.*;
import java.util.*;

/** `Remote1 server PORT` and `Remote1 client PORT`, each on the JVM or in the port. */
public class Remote1 {
  public interface Service extends Remote {
    int add(int a, long b) throws RemoteException;
    Object echo(Object o) throws RemoteException;
    String[] names(boolean b, char c, double d, float f, byte e, short g) throws RemoteException;
    void fail(int how) throws RemoteException, IOException;
    int back(Listener l, String s) throws RemoteException;
    void stop() throws RemoteException;
  }
  public interface Listener extends Remote { int heard(String s) throws RemoteException; }
  public static class Impl extends UnicastRemoteObject implements Service {
    Impl() throws RemoteException {}
    public int add(int a, long b) { return (int) (a + b); }
    public Object echo(Object o) { return o; }
    public String[] names(boolean b, char c, double d, float f, byte e, short g) { return new String[] {"" + b, "" + c, "" + d, "" + f, "" + e, "" + g}; }
    public void fail(int how) throws IOException { if (how == 0) throw new IllegalStateException("state"); if (how == 1) throw new FileNotFoundException("file"); if (how == 2) throw new StackOverflowError("deep"); if (how == 3) throw new RemoteException("remote", new IOException("inner")); }
    public int back(Listener l, String s) throws RemoteException { return l.heard(s) + l.heard(s + s); }
    public void stop() { new Thread(() -> { try { Thread.sleep(200); } catch (InterruptedException e) { } System.exit(0); }).start(); }
  }
  static class Ear extends UnicastRemoteObject implements Listener { Ear() throws RemoteException {} public int heard(String s) { System.out.println("heard " + s); return s.length(); } }
  static class Point implements Serializable { int x = 1; long y = 2; String s = "p"; Point next; transient int t = 5; double[] d = {1.5, 2.5}; @Override public String toString() { return x + "," + y + "," + s + "," + t + "," + Arrays.toString(d) + (next == null ? "" : " -> " + next); } }
  enum Kind { A, B }
  static String error(java.util.concurrent.Callable<?> c) { try { return "" + c.call(); } catch (Throwable t) { StringBuilder b = new StringBuilder(); for (Throwable x = t; x != null; x = x.getCause()) b.append(b.length() > 0 ? " <- " : "").append(x); return b.toString(); } }

  public static void main(String[] a) throws Exception {
    int port = Integer.parseInt(a[1]);
    if (a[0].equals("server")) { Registry r = LocateRegistry.createRegistry(port); Service s = new Impl(); r.rebind("service", s); r.rebind("other", s); System.out.println("ready"); return; }
    Service s = null;
    for (int i = 0; s == null; i++) try { s = (Service) Naming.lookup("//localhost:" + port + "/service"); } catch (ConnectException | NotBoundException e) { if (i > 100) throw e; Thread.sleep(100); }
    Service f = s;
    System.out.println(Arrays.toString(new TreeSet<>(Arrays.asList(LocateRegistry.getRegistry("localhost", port).list())).toArray()) + " " + s.toString().replaceAll("\\[UnicastRef.*", ""));
    System.out.println(s.add(3, 4) + " " + Arrays.toString(s.names(true, 'x', 2.5, 1.5f, (byte) -3, (short) 700)));
    Point p = new Point();
    p.next = new Point();
    p.next.x = 9;
    Map<String, Object> m = new TreeMap<>();
    m.put("list", new ArrayList<>(Arrays.asList(1, "two", 3L, null, true, 'c', 4.5)));
    m.put("kind", Kind.B);
    m.put("array", new int[][] {{1, 2}, {3}}.length);
    m.put("date", new Date(0));
    m.put("set", new HashSet<>(Arrays.asList("q")));
    m.put("big", new java.math.BigInteger("123456789012345678901234567890"));
    System.out.println(s.echo(p) + " " + s.echo(m) + " " + s.echo("\u20ac") + " " + s.echo(null) + " " + s.echo(Kind.A) + " " + s.echo(String.class) + " " + Arrays.deepToString((int[][]) s.echo(new int[][] {{1, 2}, {3}})));
    char[] c = new char[70000]; Arrays.fill(c, 'z');
    System.out.println(((String) s.echo(new String(c))).length() + " " + ((byte[]) s.echo(new byte[100000])).length);
    for (int k = 0; k < 5; k++) { int n = k; System.out.println(error(() -> { f.fail(n); return "nothing"; })); }
    System.out.println(s.back(new Ear(), "ab") + " " + s.echo(s).equals(s));
    System.out.println(error(() -> LocateRegistry.getRegistry("localhost", port).lookup("missing")) + "; " + error(() -> Naming.lookup("//localhost:1/x")).replaceAll("host: .*?;", "host;") + "; " + error(() -> s0(f)));
    Thread[] t = new Thread[8];
    int[] sum = new int[8];
    for (int k = 0; k < t.length; k++) { int n = k; t[k] = new Thread(() -> { try { for (int j = 0; j < 200; j++) sum[n] += f.add(j, n); } catch (RemoteException e) { e.printStackTrace(); } }); t[k].start(); }
    for (Thread x : t) x.join();
    System.out.println(Arrays.toString(sum));
    s.stop();
    System.exit(0);
  }
  static Object s0(Service s) throws Exception { return s.echo(new Object() { @Override public String toString() { return "not serializable"; } }); }
}
