import com.sun.tools.javac.api.*; import com.sun.tools.javac.comp.*; import com.sun.tools.javac.file.JavacFileManager; import com.sun.tools.javac.main.JavaCompiler; import com.sun.tools.javac.util.Context; import com.sun.tools.javac.util.ListBuffer; import com.sun.source.util.JavacTask;
import java.nio.file.*; import java.util.*; import java.util.Queue; import java.util.stream.*;
/** javac without the look at what is reached, assigned and thrown: Scala has no checked exceptions. `Javac OUT CLASSPATH DIR...` */
public class Javac {
  static class Mine extends JavaCompiler {
    Mine(Context c) { super(c); }
    @Override protected void flow(Env<AttrContext> e, Queue<Env<AttrContext>> r) { if (!compileStates.isDone(e, CompileStates.CompileState.FLOW)) compileStates.put(e, CompileStates.CompileState.FLOW); r.add(e); }
    static void register(Context c) { c.put(compilerKey, (Context.Factory<JavaCompiler>) Mine::new); }
    @Override public Queue<Env<AttrContext>> flow(Queue<Env<AttrContext>> l) { ListBuffer<Env<AttrContext>> r = new ListBuffer<>(); for (Env<AttrContext> e : l) if (compileStates.isDone(e, CompileStates.CompileState.FLOW)) r.append(e); else { if (shouldStop(CompileStates.CompileState.FLOW)) continue; compileStates.put(e, CompileStates.CompileState.FLOW); r.append(e); } return r; }
  }
  public static void main(String[] a) throws Exception {
    List<Path> l = new ArrayList<>(); for (int i = 2; i < a.length; i++) try (Stream<Path> s = Files.walk(Path.of(a[i]))) { s.filter(p -> p.toString().endsWith(".java")).forEach(l::add); }
    Context c = new Context(); JavacFileManager.preRegister(c); Mine.register(c);
    JavacTool t = JavacTool.create(); JavacFileManager m = t.getStandardFileManager(null, null, null); m.setContext(c); Files.createDirectories(Path.of(a[0]));
    JavacTask k = t.getTask(null, m, null, List.of("-d", a[0], "-cp", a[1], "-nowarn", "-Xlint:none", "-Xmaxerrs", "400", "-proc:none", "-XDshould-stop.ifError=ATTR", "-g", "--enable-preview", "--release", "21"), null, m.getJavaFileObjectsFromPaths(l), c); boolean ok = k.call(); System.out.println(l.size() + " files " + (ok ? "compiled" : "NOT COMPILED")); if (!ok) System.exit(1);
  }
}
