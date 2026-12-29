import java.nio.file.*; import java.util.*; import java.util.regex.*; import java.util.stream.*;
/** Keeps only the sources of a directory that a class named with one of these prefixes needs, by their names: `Named DIR PACKAGE PREFIX...`. For a library of which only one part is used, when the rest wants other libraries. */
public class Named {
  public static void main(String[] a) throws Exception {
    Path r = Path.of(a[0]); Map<String, Path> all = new TreeMap<>(); try (Stream<Path> s = Files.walk(r)) { s.filter(p -> p.toString().endsWith(".java")).forEach(p -> { String n = r.relativize(p).toString(); all.put(n.substring(0, n.length() - 5).replace('/', '.'), p); }); }
    Deque<String> todo = new ArrayDeque<>(); for (String c : all.keySet()) for (int i = 2; i < a.length; i++) if (c.startsWith(a[i])) todo.add(c); Set<String> seen = new HashSet<>(); Pattern p = Pattern.compile(Pattern.quote(a[1]) + "\\.[\\w.$]+");
    while (!todo.isEmpty()) { String c = todo.pop(); if (!seen.add(c)) continue; Matcher m = p.matcher(Files.readString(all.get(c))); while (m.find()) for (String x = m.group(); x.contains("."); x = x.substring(0, x.lastIndexOf('.'))) if (all.containsKey(x)) { todo.add(x); break; } }
    for (Map.Entry<String, Path> e : all.entrySet()) if (!seen.contains(e.getKey())) Files.delete(e.getValue()); System.out.println(seen.size() + " of " + all.size() + " files of " + a[1]);
  }
}
