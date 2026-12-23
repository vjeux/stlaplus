import java.io.*;
import java.lang.reflect.Modifier;
import java.nio.file.*;
import java.util.*;

/**
 * Prints what Java's serialization has for the classes of its library, one per line: name, serialVersionUID, fields.
 * `java translator/Forms.java jdk` goes through the files in jdk; the lines belong into suids.txt.
 */
public class Forms {
  public static void main(String[] a) throws Exception {
    Path root = Paths.get(a[0]);
    TreeSet<String> names = new TreeSet<>();
    try (var s = Files.walk(root)) { s.filter(p -> p.toString().endsWith(".java")).forEach(p -> names.add(root.relativize(p).toString().replace(".java", "").replace('/', '.'))); }
    Deque<String> todo = new ArrayDeque<>(names);
    while (!todo.isEmpty()) {
      Class<?> c;
      try { c = Class.forName(todo.poll(), false, ClassLoader.getPlatformClassLoader()); } catch (ClassNotFoundException | LinkageError e) { continue; }
      for (Class<?> k : c.getDeclaredClasses()) todo.add(k.getName());
      ObjectStreamClass d = c.isInterface() || c.isEnum() ? null : ObjectStreamClass.lookup(c);
      if (d == null) continue;
      StringBuilder b = new StringBuilder(c.getName()).append(' ').append(d.getSerialVersionUID());
      for (ObjectStreamField f : d.getFields()) b.append(' ').append(f.getName()).append(':').append(f.getTypeString() == null ? String.valueOf(f.getTypeCode()) : f.getTypeString());
      System.out.println(b.append(d.getFields().length == 0 ? " -" : ""));
    }
  }
}
