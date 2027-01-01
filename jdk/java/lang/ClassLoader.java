package java.lang;

import java.io.*;
import java.net.URL;
import java.util.*;

/** The system's loader knows the classes of the program and those on the class path; others ask their parent first. */
public class ClassLoader {
  private static final ClassLoader ONE = new ClassLoader(null);
  private final ClassLoader up;
  private final Map<String, Class<?>> loaded = new HashMap<>();
  protected ClassLoader() { this(ONE); }
  protected ClassLoader(ClassLoader parent) { this.up = parent; }
  public static ClassLoader getSystemClassLoader() { return ONE; }
  /** Whether `assert` statements in a class do something. */
  private final Map<String, Boolean> asserts = new HashMap<>();
  Boolean switched(String name) { synchronized (asserts) { return asserts.get(name); } }
  public void setClassAssertionStatus(String className, boolean on) { synchronized (asserts) { asserts.put(className, on); } Class<?> c = Class.program(className); if (c != null) Reflection.quiet(c.id(), !on); }
  public final ClassLoader getParent() { return up; }

  /** Classes of the program that somebody has asked for: to find one by its name, all of them are looked at. */
  private static final Map<String, Class<?>> found = new HashMap<>();
  private static Class<?> program(String name) { synchronized (found) { Class<?> c = found.get(name); if (c == null && (c = Class.program(name)) != null) found.put(name, c); return c; } }
  public Class<?> loadClass(String name) throws ClassNotFoundException {
    if (name == null) throw new NullPointerException();
    Class<?> c = program(name);
    if (c != null) return c;
    if (name.indexOf('/') >= 0 && this == ONE && (Class.program(name.replace('/', '.')) != null && !name.startsWith("java/") && !name.startsWith("sun/") && !name.startsWith("org/w3c/") && !name.startsWith("org/xml/") && !(name.startsWith("javax/") && !name.startsWith("javax/mail/")) || Resources.outside(name + ".class"))) throw new NoClassDefFoundError("IllegalName: " + name);
    synchronized (loaded) {
      c = loaded.get(name);
      if (c != null) return c;
      if (up != null) try { return up.loadClass(name); } catch (ClassNotFoundException e) { }
      c = findClass(name);
      loaded.put(name, c);
      return c;
    }
  }
  protected Class<?> findClass(String name) throws ClassNotFoundException {
    if (this != ONE) throw new ClassNotFoundException(name);
    byte[] b;
    try { b = Resources.outside(name.replace('.', '/') + ".class", name.indexOf('.') >= 0); if (b != null && StandIns.fits(name, b)) return standIn(name); } catch (IOException e) { throw new ClassNotFoundException(name, e); }
    if (b == null) throw new ClassNotFoundException(name);
    return ClassReader.define(this, name, b);
  }
  private Class<?> standIn(String name) { Class<?> c = Class.standIn(name); Boolean b = switched(name); if (b != null) Reflection.quiet(c.id(), !b); return c; }
  /** Reads a class from a file that was found, or null. */
  protected final Class<?> define(String name, URL u) throws ClassNotFoundException {
    if (u == null) throw new ClassNotFoundException(name);
    byte[] b;
    try (InputStream in = u.openStream()) {
      if (name.indexOf('.') >= 0) Resources.check(u);
      b = in.readAllBytes(); } catch (IOException e) { throw new ClassNotFoundException(name, e); }
    return ClassReader.define(this, name, b);
  }
  protected final Class<?> defineClass(String name, byte[] b, int at, int n) { return ClassReader.define(this, name, Arrays.copyOfRange(b, at, at + n)); }
  protected final Class<?> findLoadedClass(String name) { synchronized (loaded) { return loaded.get(name); } }

  public URL getResource(String name) { URL u = up == null ? null : up.getResource(name); return u != null ? u : findResource(name); }
  protected URL findResource(String name) { return this == ONE ? Resources.url(name) : null; }
  /** The folder or the jar in which this loader finds a file. */
  protected URL place(String name) { return this == ONE ? Resources.place(name) : null; }
  public InputStream getResourceAsStream(String name) { URL u = getResource(name); try { return u == null ? null : u.openStream(); } catch (IOException e) { return null; } }
  public Enumeration<URL> getResources(String name) throws IOException { List<URL> l = up == null ? new ArrayList<>() : Collections.list(up.getResources(name)); l.addAll(Collections.list(findResources(name))); return Collections.enumeration(l); }
  protected Enumeration<URL> findResources(String name) throws IOException { return Collections.enumeration(this == ONE ? Resources.urls(name) : new ArrayList<>()); }
  public static Enumeration<URL> getSystemResources(String name) throws IOException { return ONE.getResources(name); }
  public static URL getSystemResource(String name) { return ONE.getResource(name); }
  public static InputStream getSystemResourceAsStream(String name) { return ONE.getResourceAsStream(name); }
}
