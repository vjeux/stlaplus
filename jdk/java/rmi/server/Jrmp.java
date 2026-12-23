package java.rmi.server;

import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.rmi.*;
import java.rmi.ConnectException;
import java.rmi.UnknownHostException;
import java.rmi.dgc.*;
import java.util.*;

/**
 * The Java Remote Method Protocol, version 2, as the Java RMI Specification describes it ("RMI Wire Protocol"), in both
 * roles. Objects travel in the format of java.io.ObjectOutputStream.
 */
public final class Jrmp {
  private static final int MAGIC = 0x4a524d49, VERSION = 2, STREAM = 0x4b, SINGLE = 0x4c, ACK = 0x4e, NOT_SUPPORTED = 0x4f,
      CALL = 0x50, RETURN = 0x51, PING = 0x52, PING_ACK = 0x53, DGC_ACK = 0x54, NORMAL = 1, EXCEPTIONAL = 2;
  private static final long DGC_HASH = -669196253586618813L, REGISTRY_HASH = 4905912898345647071L;

  // ---------------------------------------------------------------- addresses and references

  /** Where a process listens. */
  static final class Endpoint {
    final String host;
    final int port;
    Endpoint(String host, int port) { this.host = host; this.port = port; }
    @Override public int hashCode() { return host.hashCode() ^ port; }
    @Override public boolean equals(Object o) { return o instanceof Endpoint && host.equals(((Endpoint) o).host) && port == ((Endpoint) o).port; }
    @Override public String toString() { return "[" + host + ":" + port + "]"; }
  }
  /** The address that others use for this host. */
  static String host() {
    String h = System.getProperty("java.rmi.server.hostname");
    if (h != null) return h;
    try { return InetAddress.getLocalHost().getHostAddress(); } catch (IOException e) { return "127.0.0.1"; }
  }

  /** Names one object of a process. UnicastRef has just a port; UnicastRef2 can have a factory for sockets too, which must be null here. */
  public static final class Ref implements RemoteRef {
    final Endpoint at;
    final ObjID id;
    Ref(Endpoint at, ObjID id) { this.at = at; this.id = id; }
    @Override public String getRefClass(ObjectOutput o) { return "UnicastRef"; }
    @Override public void writeExternal(ObjectOutput o) throws IOException {
      o.writeUTF(at.host);
      o.writeInt(at.port);
      id.write(o);
      o.writeBoolean(false);
    }
    static Ref read(String kind, ObjectInput i) throws IOException, ClassNotFoundException {
      if (!kind.equals("UnicastRef") && !kind.equals("UnicastRef2")) throw new UnmarshalException("unknown kind of reference: " + kind);
      boolean two = kind.equals("UnicastRef2") && i.readByte() != 0;
      String host = i.readUTF();
      int port = i.readInt();
      if (two && i.readObject() != null) throw new UnmarshalException("socket factories are not available");
      Ref r = new Ref(new Endpoint(host, port), ObjID.read(i));
      i.readBoolean(); // whether the sender waits for an acknowledgment
      if (i instanceof In) ((In) i).refs.add(r); else hold(Arrays.asList(r));
      return r;
    }
    @Override public int remoteHashCode() { return id.hashCode(); }
    @Override public boolean remoteEquals(RemoteRef o) { return o instanceof Ref && id.equals(((Ref) o).id) && at.equals(((Ref) o).at); }
    @Override public String remoteToString() { return "UnicastRef [liveRef: [endpoint:" + at + "(remote),objID:" + id + "]]"; }
    @Override public Object invoke(Remote self, Method m, Object[] args, long hash) throws Exception {
      return call(this, -1, hash, out -> { Class<?>[] t = m.getParameterTypes(); for (int k = 0; k < t.length; k++) put(out, t[k], args[k]); }, in -> m.getReturnType() == void.class ? null : get(in, m.getReturnType()));
    }
  }

  // ---------------------------------------------------------------- streams

  /** Writes objects with their class; remote objects are replaced by the ones that stand for them. */
  static final class Out extends ObjectOutputStream {
    Out(OutputStream o) throws IOException { super(o); enableReplaceObject(true); }
    @Override protected Object replaceObject(Object o) throws IOException { if (o instanceof Remote && !(o instanceof java.lang.reflect.Proxy)) { Remote s = stub((Remote) o); if (s != null) return s; } return o; }
    @Override protected void annotateClass(Class<?> c) throws IOException { writeObject(null); }
    @Override protected void annotateProxyClass(Class<?> c) throws IOException { writeObject(null); }
  }
  static final class In extends ObjectInputStream {
    final List<Ref> refs = new ArrayList<>();
    In(InputStream i) throws IOException { super(i); }
    /** The address that classes could be loaded from is not used. */
    @Override protected void readAnnotation() throws IOException, ClassNotFoundException { try { readObject(); } catch (OptionalDataException e) { } }
  }
  static void put(ObjectOutput o, Class<?> t, Object v) throws IOException {
    if (!t.isPrimitive()) o.writeObject(v);
    else if (t == int.class) o.writeInt((Integer) v);
    else if (t == boolean.class) o.writeBoolean((Boolean) v);
    else if (t == long.class) o.writeLong((Long) v);
    else if (t == double.class) o.writeDouble((Double) v);
    else if (t == byte.class) o.writeByte((Byte) v);
    else if (t == char.class) o.writeChar((Character) v);
    else if (t == short.class) o.writeShort((Short) v);
    else o.writeFloat((Float) v);
  }
  static Object get(ObjectInput i, Class<?> t) throws IOException, ClassNotFoundException {
    if (!t.isPrimitive()) return i.readObject();
    if (t == int.class) return i.readInt();
    if (t == boolean.class) return i.readBoolean();
    if (t == long.class) return i.readLong();
    if (t == double.class) return i.readDouble();
    if (t == byte.class) return i.readByte();
    if (t == char.class) return i.readChar();
    if (t == short.class) return i.readShort();
    return i.readFloat();
  }
  /** The number that names a method: the start of the SHA-1 of its name and types. */
  static long hash(Method m) {
    StringBuilder b = new StringBuilder(m.getName()).append('(');
    for (Class<?> t : m.getParameterTypes()) b.append(code(t));
    b.append(')').append(code(m.getReturnType()));
    try {
      ByteArrayOutputStream o = new ByteArrayOutputStream();
      new DataOutputStream(o).writeUTF(b.toString());
      byte[] h = java.security.MessageDigest.getInstance("SHA").digest(o.toByteArray());
      long r = 0;
      for (int i = 7; i >= 0; i--) r = r << 8 | h[i] & 255;
      return r;
    } catch (IOException | java.security.NoSuchAlgorithmException e) { throw new InternalError(e); }
  }
  private static String code(Class<?> c) {
    if (c.isArray()) return "[" + code(c.getComponentType());
    if (!c.isPrimitive()) return "L" + c.getName().replace('.', '/') + ";";
    return c == int.class ? "I" : c == long.class ? "J" : c == boolean.class ? "Z" : c == void.class ? "V" : c == byte.class ? "B" : c == char.class ? "C" : c == double.class ? "D" : c == float.class ? "F" : "S";
  }

  // ---------------------------------------------------------------- calls to others

  public interface Send { void to(ObjectOutput o) throws IOException; }
  public interface Receive { Object from(ObjectInput i) throws IOException, ClassNotFoundException; }

  private static final class Link {
    final Socket s;
    final BufferedInputStream in;
    final BufferedOutputStream out;
    long used;
    Link(Endpoint e) throws RemoteException {
      InetAddress a;
      try { a = InetAddress.getByName(e.host); } catch (java.net.UnknownHostException x) { throw new UnknownHostException("Unknown host: " + e.host, x); }
      try { s = new Socket(a, e.port); }
      catch (java.net.ConnectException x) { throw new ConnectException("Connection refused to host: " + e.host, x); }
      catch (IOException x) { throw new ConnectIOException("Exception creating connection to: " + e.host, x); }
      try {
        in = new BufferedInputStream(s.getInputStream());
        out = new BufferedOutputStream(s.getOutputStream());
        DataOutputStream d = new DataOutputStream(out);
        d.writeInt(MAGIC);
        d.writeShort(VERSION);
        d.writeByte(STREAM);
        d.flush();
        DataInputStream i = new DataInputStream(in);
        int k = i.readUnsignedByte();
        if (k != ACK) throw new ConnectIOException(k == NOT_SUPPORTED ? "JRMP StreamProtocol not supported by server" : "non-JRMP server at remote endpoint");
        i.readUTF();
        i.readInt();
        // What this process listens to does not matter: references carry their own address.
        d.writeUTF(host());
        d.writeInt(0);
        d.flush();
      } catch (RemoteException x) { close(); throw x; } catch (IOException x) { close(); throw new ConnectIOException("error during JRMP connection establishment", x); }
    }
    void close() { try { s.close(); } catch (IOException e) { } }
  }
  private static final Map<Endpoint, Deque<Link>> LINKS = new HashMap<>();
  /** A connection that nobody uses now, or a new one. Others close theirs after 15 seconds. */
  private static Link link(Endpoint e) throws RemoteException {
    synchronized (LINKS) {
      Deque<Link> l = LINKS.get(e);
      while (l != null && !l.isEmpty()) {
        Link k = l.pop();
        boolean good = System.nanoTime() - k.used < 14000000000L;
        try { good &= k.in.available() == 0; } catch (IOException x) { good = false; }
        if (good) return k;
        k.close();
      }
    }
    return new Link(e);
  }
  private static void back(Endpoint e, Link k) { k.used = System.nanoTime(); synchronized (LINKS) { LINKS.computeIfAbsent(e, x -> new ArrayDeque<>()).push(k); } }

  /** Calls an object of another process. `op` is -1 unless the object is a registry or a collector, which count their methods. */
  public static Object call(Ref r, int op, long hash, Send send, Receive receive) throws Exception {
    Link k = link(r.at);
    boolean done = false;
    try {
      try {
        k.out.write(CALL);
        Out o = new Out(k.out);
        r.id.write(o);
        o.writeInt(op);
        o.writeLong(hash);
        send.to(o);
        o.flush();
      } catch (IOException e) { throw new MarshalException("error marshalling arguments", e); }
      int kind;
      In i;
      UID ack;
      try {
        int t = k.in.read();
        if (t < 0) throw new EOFException();
        if (t != RETURN) throw new UnmarshalException("Transport return code invalid");
        i = new In(k.in);
        kind = i.readByte();
        ack = UID.read(i);
      } catch (RemoteException e) { throw e; } catch (IOException e) { throw new UnmarshalException("Error unmarshaling return header", e); }
      Object v;
      try { v = kind == NORMAL ? receive.from(i) : i.readObject(); } catch (IOException | ClassNotFoundException e) { throw new UnmarshalException(kind == NORMAL ? "error unmarshalling return" : "Error unmarshaling return", e); }
      done = true;
      if (!i.refs.isEmpty()) {
        hold(i.refs);
        // The other side keeps what it sent until this arrives.
        try { DataOutputStream d = new DataOutputStream(k.out); d.writeByte(DGC_ACK); ack.write(d); d.flush(); } catch (IOException e) { done = false; }
      }
      if (kind == NORMAL) return v;
      if (kind != EXCEPTIONAL) throw new UnmarshalException("Return code invalid");
      if (v instanceof Exception) throw (Exception) v;
      throw new UnmarshalException("Return type not Exception");
    } finally { if (done) back(r.at, k); else k.close(); }
  }

  // ---------------------------------------------------------------- objects that others call

  static final class Target {
    final Remote object;
    final Ref ref;
    final Remote stub;
    final Map<Long, Method> methods = new HashMap<>();
    final Dispatcher special;
    final Listener on;
    /** Who holds the object, and until when. */
    final Map<VMID, Long> holders = new HashMap<>();
    int calls;
    Target(Remote o, Ref r, Remote s, Dispatcher d, Listener l) { object = o; ref = r; stub = s; special = d; on = l; }
  }
  /** Answers calls with a number instead of a method. Returns what sends the result. */
  public interface Dispatcher { Send call(int op, ObjectInput i) throws Exception; }

  // Each port has a table of the objects that others can call there. This lock guards all of them.
  private static final Object LOCK = new Object();
  /** What every port has, for leases. */
  private static final Target LEASES = new Target(null, new Ref(new Endpoint("", 0), new ObjID(ObjID.DGC_ID)), null, Jrmp::collector, null);
  private static final Map<Object, Target> OBJECTS = new IdentityHashMap<>();
  private static final Map<Integer, Listener> LISTENERS = new HashMap<>();
  /** The program runs as long as somebody can call one of its objects. Registries do not count. */
  private static int reasons;
  private static Thread keeper;

  static Remote stub(Remote r) { synchronized (LOCK) { Target t = OBJECTS.get(r); return t == null ? null : t.stub; } }

  static Remote export(Remote o, int port) throws RemoteException {
    Set<Class<?>> ifs = new LinkedHashSet<>();
    Map<Long, Method> ms = new HashMap<>();
    for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) for (Class<?> i : c.getInterfaces()) if (Remote.class.isAssignableFrom(i)) ifs.add(i);
    for (Class<?> i : ifs) methods(i, ms);
    synchronized (LOCK) {
      Listener l = listen(port);
      Ref r = new Ref(new Endpoint(host(), l.port), new ObjID());
      Remote s = (Remote) java.lang.reflect.Proxy.newProxyInstance(o.getClass().getClassLoader(), ifs.toArray(new Class<?>[0]), new RemoteObjectInvocationHandler(r));
      Target t = new Target(o, r, s, null, l);
      t.methods.putAll(ms);
      add(t);
      return s;
    }
  }
  private static void methods(Class<?> i, Map<Long, Method> out) { for (Method m : i.getDeclaredMethods()) if (!Modifier.isStatic(m.getModifiers())) out.put(hash(m), m); for (Class<?> j : i.getInterfaces()) if (Remote.class.isAssignableFrom(j)) methods(j, out); }
  /** An object with a number that everybody knows: a registry. */
  public static void export(Remote o, ObjID id, int port, Dispatcher d) throws RemoteException { synchronized (LOCK) { Listener l = listen(port); add(new Target(o, new Ref(new Endpoint(host(), l.port), id), null, d, l)); } }
  private static void add(Target t) throws ExportException {
    try {
      if (t.on.targets.containsKey(t.ref.id)) throw new ExportException("internal error: ObjID already in use");
      if (OBJECTS.containsKey(t.object)) throw new ExportException("object already exported");
    } catch (ExportException e) { t.on.closeIfIdle(); throw e; }
    t.on.targets.put(t.ref.id, t);
    OBJECTS.put(t.object, t);
    if (t.special == null && reasons++ == 0) { keeper = new Thread(Jrmp::keep, "RMI Reaper"); keeper.start(); }
  }
  private static void keep() { synchronized (LOCK) { while (reasons > 0 && Thread.currentThread() == keeper) try { LOCK.wait(); } catch (InterruptedException e) { return; } } }

  static boolean unexport(Remote o, boolean force) throws NoSuchObjectException {
    synchronized (LOCK) {
      Target t = OBJECTS.get(o);
      if (t == null) throw new NoSuchObjectException("object not exported");
      if (!force && t.calls > 0) return false;
      OBJECTS.remove(o);
      t.on.targets.remove(t.ref.id);
      t.on.closeIfIdle();
      if (t.special == null && --reasons == 0) LOCK.notifyAll();
      return true;
    }
  }

  // ---------------------------------------------------------------- listening

  /** The address of the caller while a call of it runs. */
  static final ThreadLocal<String> CLIENT = new ThreadLocal<>();

  static final class Listener {
    final Map<ObjID, Target> targets = new HashMap<>();
    final ServerSocket s;
    final int asked, port;
    Listener(int p) throws RemoteException {
      asked = p;
      try { s = new ServerSocket(p); } catch (IOException e) { throw new ExportException(e instanceof BindException ? "Port already in use: " + p : "Listen failed on port: " + p, e); }
      port = s.getLocalPort();
    }
    /** A certain port is free again when it has no objects any more. */
    void closeIfIdle() { if (asked != 0 && targets.isEmpty()) { LISTENERS.remove(asked); try { s.close(); } catch (IOException e) { } } }
    void run() {
      while (true) {
        Socket c;
        try { c = s.accept(); } catch (IOException e) { if (s.isClosed()) return; try { Thread.sleep(100); } catch (InterruptedException x) { return; } continue; }
        String from = c.getInetAddress().getHostAddress();
        daemon(() -> { CLIENT.set(from); try { serve(c, this); } catch (IOException e) { } finally { try { c.close(); } catch (IOException e) { } } }, "RMI TCP Connection-" + from);
      }
    }
  }
  private static void daemon(Runnable r, String name) { Thread t = new Thread(r, name); t.setDaemon(true); t.start(); }
  /** Port 0 stands for one port that the system chose, for all objects that do not ask for a certain one. */
  private static Listener listen(int port) throws RemoteException {
    Listener l = LISTENERS.get(port);
    if (l != null) return l;
    Listener n = new Listener(port);
    LISTENERS.put(port, n);
    daemon(n::run, "RMI TCP Accept-" + port);
    return n;
  }

  private static void serve(Socket s, Listener on) throws IOException {
    BufferedInputStream in = new BufferedInputStream(s.getInputStream());
    BufferedOutputStream out = new BufferedOutputStream(s.getOutputStream());
    DataInputStream i = new DataInputStream(in);
    DataOutputStream o = new DataOutputStream(out);
    if (i.readInt() != MAGIC || i.readShort() != VERSION) return;
    int kind = i.readUnsignedByte();
    if (kind == STREAM) {
      o.writeByte(ACK);
      o.writeUTF(s.getInetAddress().getHostAddress());
      o.writeInt(s.getPort());
      o.flush();
      i.readUTF();
      i.readInt();
    } else if (kind != SINGLE) { o.writeByte(NOT_SUPPORTED); o.flush(); return; }
    while (true) {
      int t = in.read();
      if (t < 0) return;
      if (t == CALL) { answer(in, out, on); if (kind == SINGLE) return; }
      else if (t == PING) { o.writeByte(PING_ACK); o.flush(); }
      else if (t == DGC_ACK) UID.read(i);
      else return;
    }
  }

  private static void answer(InputStream in, OutputStream out, Listener on) throws IOException {
    In i = new In(in);
    ObjID id = ObjID.read(i);
    Target t;
    synchronized (LOCK) { t = id.equals(LEASES.ref.id) ? LEASES : on.targets.get(id); if (t != null) t.calls++; }
    // Arguments that remain on the connection end it, as they are no message.
    if (t == null) { i.skipBytes(i.available()); reply(out, EXCEPTIONAL, new NoSuchObjectException("no such object in table"), null); return; }
    Send result = null;
    Throwable failure = null;
    try {
      int op = i.readInt();
      if (t.special != null) result = t.special.call(op, i);
      else {
        Method m = t.methods.get(i.readLong());
        if (m == null) throw new UnmarshalException("unrecognized method hash: method not supported by remote object");
        Class<?>[] types = m.getParameterTypes();
        Object[] args = new Object[types.length];
        try { for (int k = 0; k < args.length; k++) args[k] = get(i, types[k]); } catch (IOException | ClassNotFoundException e) { throw new UnmarshalException("error unmarshalling arguments", e); }
        hold(i.refs);
        try { Object v = m.invoke(t.object, args); result = o -> { if (m.getReturnType() != void.class) put(o, m.getReturnType(), v); }; }
        catch (InvocationTargetException e) { failure = e.getCause(); }
        catch (IllegalAccessException e) { throw new RemoteException("internal error", e); }
      }
    } catch (Throwable e) { failure = e; }
    try {
      if (failure != null) {
        // The caller must be able to tell these from its own.
        if (failure instanceof Error) failure = new ServerError("Error occurred in server thread", (Error) failure);
        else if (failure instanceof RemoteException) failure = new ServerException("RemoteException occurred in server thread", (Exception) failure);
        // Nothing of the call can be left on the connection.
        reply(out, EXCEPTIONAL, failure, null);
      } else reply(out, NORMAL, null, result);
    } finally { synchronized (LOCK) { t.calls--; } }
  }
  /** A result that cannot be written ends with the exception inside of the stream, and with it ends the connection. */
  private static void reply(OutputStream out, int kind, Throwable e, Send result) throws IOException {
    out.write(RETURN);
    Out o = new Out(out);
    o.writeByte(kind);
    new UID().write(o);
    try { if (e != null) o.writeObject(e); else result.to(o); } finally { o.flush(); }
  }

  // ---------------------------------------------------------------- leases

  // A process tells the owner of an object that it has a reference, and says so again before the time is over.
  private static final long LEASE = Long.getLong("java.rmi.dgc.leaseValue", 600000);
  private static final VMID ME = new VMID();
  private static final Map<Endpoint, Set<ObjID>> HELD = new HashMap<>();
  private static long sequence = Long.MIN_VALUE;
  private static boolean renewing;

  static void hold(List<Ref> l) {
    if (l.isEmpty()) return;
    Map<Endpoint, Set<ObjID>> now = new HashMap<>();
    synchronized (HELD) {
      for (Ref r : l) if (HELD.computeIfAbsent(r.at, x -> new HashSet<>()).add(r.id)) now.computeIfAbsent(r.at, x -> new HashSet<>()).add(r.id);
      if (!renewing) { renewing = true; daemon(Jrmp::renew, "RMI RenewClean"); }
    }
    for (Map.Entry<Endpoint, Set<ObjID>> e : now.entrySet()) try { dirty(e.getKey(), e.getValue()); } catch (Exception x) { }
  }
  private static void dirty(Endpoint e, Set<ObjID> ids) throws Exception {
    long n;
    synchronized (HELD) { n = sequence++; }
    ObjID[] a = ids.toArray(new ObjID[0]);
    call(new Ref(e, new ObjID(ObjID.DGC_ID)), 1, DGC_HASH, o -> { o.writeObject(a); o.writeLong(n); o.writeObject(new Lease(ME, LEASE)); }, i -> i.readObject());
  }
  private static void renew() {
    while (true) {
      try { Thread.sleep(LEASE / 2); } catch (InterruptedException e) { return; }
      Map<Endpoint, Set<ObjID>> all = new HashMap<>();
      synchronized (HELD) { for (Map.Entry<Endpoint, Set<ObjID>> e : HELD.entrySet()) all.put(e.getKey(), new HashSet<>(e.getValue())); }
      for (Map.Entry<Endpoint, Set<ObjID>> e : all.entrySet()) try { dirty(e.getKey(), e.getValue()); } catch (Exception x) { synchronized (HELD) { HELD.remove(e.getKey()); } }
    }
  }
  /** Method 0 is `clean`, method 1 `dirty`. Objects stay until the program takes them back, so there is nothing to do. */
  private static Send collector(int op, ObjectInput i) throws Exception {
    if (i.readLong() != DGC_HASH) throw new SkeletonMismatchException("interface hash mismatch");
    ObjID[] ids = (ObjID[]) i.readObject();
    i.readLong();
    if (op == 0) { VMID who = (VMID) i.readObject(); i.readBoolean(); holders(ids, who, 0); return o -> { }; }
    if (op != 1) throw new UnmarshalException("invalid method number");
    Lease l = (Lease) i.readObject();
    VMID who = l.getVMID() == null ? new VMID() : l.getVMID();
    long time = Math.min(l.getValue(), LEASE);
    holders(ids, who, System.currentTimeMillis() + time);
    return o -> o.writeObject(new Lease(who, time));
  }
  private static void holders(ObjID[] ids, VMID who, long until) { synchronized (LOCK) { for (ObjID id : ids) for (Listener l : LISTENERS.values()) { Target t = l.targets.get(id); if (t != null) if (until == 0) t.holders.remove(who); else t.holders.put(who, until); } } }

  // ---------------------------------------------------------------- the registry

  /** The reference to the registry of a host. */
  public static Ref registry(String host, int port) { return new Ref(new Endpoint(host == null || host.isEmpty() ? host() : host, port), new ObjID(ObjID.REGISTRY_ID)); }
  public static long registryHash() { return REGISTRY_HASH; }
}
