package stla;

import com.sun.tools.javac.code.*;
import com.sun.tools.javac.code.Symbol.*;
import com.sun.tools.javac.tree.*;
import com.sun.tools.javac.tree.JCTree.*;
import java.util.*;
import stla.Model.*;

/** The statements of one method, and the whole function around them. */
final class Body extends Emit {
  StringBuilder out = new StringBuilder();
  int ind = 1;
  int ids;
  boolean usesJump;
  final Set<JCBreak> tailBreaks = new HashSet<>();

  /** What encloses the current statement, innermost last. */
  static class Level {}
  /** A loop in Blood. A Java `break` or `continue` to one of its targets is a plain one here. */
  static final class Loop extends Level {
    final Set<JCTree> breaks = Collections.newSetFromMap(new IdentityHashMap<>()), continues = Collections.newSetFromMap(new IdentityHashMap<>());
    Runnable update;
    final Set<Jump> pending = new LinkedHashSet<>();
    boolean left; // by `break` or `return`
  }
  /** A Blood `try` with Java's catch clauses; exceptions of finalizers that run inside it pass through. */
  static class Catch extends Level { final Set<String> flags = new LinkedHashSet<>(); }
  /** A Blood `try` around code with a finalizer. */
  static final class Fin extends Catch { String flag; Runnable code; int depth; }

  static final class Jump { JCTree target; boolean cont; int code; }
  final List<Jump> jumps = new ArrayList<>();
  final List<Level> levels = new ArrayList<>();
  /** What can be from before a collection where the code leaves a statement by `break`, goes to its next round by `continue`, or finds its condition false. */
  final Map<JCTree, Set<Object>> broken = new IdentityHashMap<>(), continued = new IdentityHashMap<>(), ended = new IdentityHashMap<>();

  // Marks replaced when it is clear which frame the code is in: see Frames.
  static final char LEAVE = '\u0002', LEFT = '\u0003', POP = '\u0004', UNWIND = '\u0005', ONCE = '\u0006', LATER = '\u0007';

  Body(Build b, Cls c, Meth m) { super(b, c, m); }

  // ---------------------------------------------------------------- parts that end with an exception

  /** The method that this is a part of, or null. */
  Body whole;
  /** The functions made of such parts, and how many there are. */
  final StringBuilder tail = new StringBuilder();
  int tails;
  final Set<Meth> bare = new HashSet<>();

  /** The locals and the object of the rest that some trees use. Null if they change one of these locals. */
  private Set<Symbol> captured(List<? extends JCTree> l, boolean[] self) {
    Set<Symbol> r = new LinkedHashSet<>();
    boolean[] bad = {false};
    TreeScanner s = new TreeScanner() {
      void set(JCExpression e) { Symbol x = TreeInfo.symbol(TreeInfo.skipParens(e)); if (x != null && !(TreeInfo.skipParens(e) instanceof JCArrayAccess) && names.containsKey(x)) bad[0] = true; }
      @Override public void visitAssign(JCAssign t) { set(t.lhs); super.visitAssign(t); }
      @Override public void visitAssignop(JCAssignOp t) { set(t.lhs); super.visitAssignop(t); }
      @Override public void visitUnary(JCUnary t) { if (t.getTag().isIncOrDecUnaryOp()) set(t.arg); super.visitUnary(t); }
      @Override public void visitIdent(JCIdent t) {
        if (names.containsKey(t.sym)) r.add(t.sym);
        else if (t.name == f.names._this || t.name == f.names._super || t.sym != null && t.sym.owner != null && t.sym.owner.kind == Kinds.Kind.TYP && (t.sym.kind == Kinds.Kind.VAR || t.sym.kind == Kinds.Kind.MTH) && !t.sym.isStatic()) self[0] = true;
      }
    };
    for (JCTree t : l) s.scan(t);
    return bad[0] ? null : r;
  }

  /**
   * Puts code that always ends with an exception into a function of its own. Then the rest needs no places for what this code keeps, and its own frame is made only when it
   * runs. The function keeps its arguments itself. `error`: the name of an exception that it handles. False if it is better where it is.
   */
  boolean apart(JCTree key, List<? extends JCTree> l, String error, java.util.function.Consumer<Body> code) {
    if (whole != null || m.never || m.ctor || m == c.clinit || m.decl == null) return false;
    boolean[] self = {false};
    Set<Symbol> used = captured(l, self);
    if (used == null) return false;
    Meth p = m.parts.get(key);
    if (p == null) { p = new Meth(); p.cls = c; p.jname = m.jname; p.desc = m.desc; p.ret = "V"; p.params = List.of(); p.flags = m.flags; p.isStatic = !self[0]; p.framed = true; m.parts.put(key, p); }
    p.nulls.clear();
    Body k = new Body(b, c, p);
    k.whole = this; k.nulls = nulls; k.assigned = assigned; k.facts = facts;
    if (cpos >= 0) { comments(TreeInfo.getStartPos(l.get(0))); k.cpos = cpos; }
    String n = m.name + "_x" + (tails + 1);
    while (c.used.contains(n)) n += "_";
    StringBuilder ps = new StringBuilder(self[0] ? "this: " + c.name + ", " : ""), as = new StringBuilder(self[0] ? "this, " : ""), head = new StringBuilder();
    boolean refs = self[0] && !b.lasts(c);
    if (refs) head.append("    vm.st(").append(k.at(k.slot())).append(", this.r)\n");
    for (Symbol s : used) {
      X x = local(s);
      k.names.put(s, x.s); k.taken.add(s);
      ps.append(x.s).append(": ").append(bty(x.ty)).append(", ");
      as.append(x.s).append(", ");
      if (Model.isRef(x.ty) && !b.lasts(x.ty)) { refs = true; head.append("    vm.st(").append(k.at(k.slot())).append(", ").append(x.s).append(".r)\n"); }
    }
    if (error != null) { ps.append(error).append(": Ex, "); as.append(error).append(", "); head.append("    vm.st(").append(k.at(k.slot())).append(", ").append(error).append(".ref())\n"); }
    code.accept(k);
    k.arrived(k.out.toString());
    if (k.usesJump) head.append("    let jmp: i32 = 0\n");
    p.fx |= k.fx;
    m.nulls.addAll(p.nulls);
    if ((p.fx & Model.GC) == 0) return false;
    tails++;
    visited.addAll(k.visited);
    callees.addAll(k.callees);
    cpos = k.cpos;
    Frames g = new Frames(k, k.out.toString(), "th.begin", head + "    th.begun(sf, vm)?\n");
    tail.append("\n// A part of ").append(m.name).append(" that ends with an exception.\n@cold ").append(k.arith ? "@overflow(wrap) " : "").append("fn ").append(c.name).append('.').append(n).append('(').append(ps).append("vm: VM, mut th: Th) needs { Os } fails { Ex } {\n").append(g.text).append("}\n");
    fx |= p.fx & ~(Model.GC | Model.SPIN);
    lastPoint();
    // Where the exception came out of a method that let the collector run, what this one got from its caller has to be there still.
    if (error != null && refs) fx |= Model.GC;
    line(c.name + "." + n + "(" + as + "vm, mut th)?");
    gone();
    return true;
  }
  /** Blood does not see that the code before never comes back. */
  void gone() { line(m.ret.equals("V") ? POP + "return ()" : "return " + LEAVE + zero(m.ret) + LEFT); }
  boolean dead(JCStatement s) { return b.dead(f, s); }

  // ---------------------------------------------------------------- output

  void line(String s) { out.append("    ".repeat(ind)).append(s).append('\n'); }

  String capture(Runnable r) {
    StringBuilder old = out;
    out = new StringBuilder();
    r.run();
    String s = out.toString();
    out = old;
    return s;
  }

  // ---------------------------------------------------------------- locals

  String fresh(String prefix) { return prefix + prefix + (++ids); }

  @Override void declareLocal(Symbol s) {
    String n = Build.local(s.name.toString());
    if (n.matches("(tt|ee|rr|ff|mm|go)[0-9]*|sf|jmp|t[0-9]+")) n += "_";
    // The compiler has a variable for `i` in `i++` if that is an object, and gives it another name each time.
    if (s.name.toString().matches("\\$-?[0-9]+")) n = "old" + (++ids);
    names.put(s, n);
    if (frame && m.slotted.contains(s)) slotOf.put(s, slot());
  }

  @Override String letLine(Symbol s, X init) {
    String n = names.get(s), t = Model.desc(f, s.type);
    Integer k = slotOf.get(s);
    String v = init == null ? zero(t) : init.s;
    // What the caller keeps, and null, need no place. A value that comes later does.
    if (k != null && (init == null || init.fixed)) v += LATER + "" + k;
    else if (k != null) { fx |= Model.VM; v = keep(init.p(), k); }
    if (Model.isRef(t)) given(s, init == null || b.lasts(t) ? new X("", t).fixed() : init);
    // The slot can hold a value from an earlier round of a loop. It only keeps an object alive for longer.
    return "let " + n + ": " + bty(t) + " = " + v;
  }

  // ---------------------------------------------------------------- statements

  void stmts(List<? extends JCStatement> l) {
    boolean go = true;
    Facts before = facts;
    int changed = changes.size();
    for (int i = 0; i < l.size(); i++) {
      JCStatement s = l.get(i);
      // javac takes `if (true) break;` for a `break`, and makes no code for what follows.
      if (!go) { unreachable(s, "the statement before it never ends"); continue; }
      int end = b.end(f, l, i);
      if (end > i) {
        List<? extends JCStatement> part = l.subList(i, end);
        if (apart(s, part, null, k -> k.stmts(part))) { i = end - 1; go = false; continue; }
      }
      int here = changes.size();
      stmt(s);
      go = completes(s) && !dead(s);
      if (dead(s) && !(s instanceof JCThrow)) gone();
      // Where one way does not come here, its condition was the other way.
      if (s instanceof JCIf && go) {
        JCIf k = (JCIf) s;
        if (!goesOn(k.thenpart)) learn(k.cond, false);
        else if (k.elsepart != null && !goesOn(k.elsepart)) learn(k.cond, true);
        forget(changes.subList(here, changes.size()));
      }
    }
    restore(before, changed);
  }
  boolean goesOn(JCStatement s) { return completes(s) && !dead(s); }

  void scoped(JCStatement s) {
    int keep = slots;
    ind++;
    if (s instanceof JCBlock) { stmts(((JCBlock) s).stats); comments(((JCBlock) s).endpos); } else stmts(List.of(s));
    ind--;
    slots = keep;
  }

  void stmt(JCStatement s) {
    visited.add(s);
    if (s instanceof JCSkip) return;
    comments(TreeInfo.getStartPos(s));
    if (s instanceof JCVariableDecl) {
      JCVariableDecl d = (JCVariableDecl) s;
      int keep = slots;
      X i = d.init == null ? null : ex(d.init, Model.desc(f, d.sym.type));
      if (hoisted.contains(d.sym)) {
        if (i != null) { Integer k = slotOf.get(d.sym); line(names.get(d.sym) + " = " + (k == null || i.fixed ? i.s : keep(i.p(), k))); if (Model.isRef(i.ty)) { given(d.sym, i); changes.add(d.sym); forget(Set.of(d.sym)); } }
        slots = keep;
        return;
      }
      slots = keep;
      declareLocal(d.sym);
      // The initializer's temporaries and the variable may share a slot: the variable is written last.
      line(letLine(d.sym, i));
      return;
    }
    int keep = slots;
    if (s instanceof JCExpressionStatement) {
      X x = discard(((JCExpressionStatement) s).expr);
      if (!x.s.equals("()")) line(x.s);
    } else if (s instanceof JCBlock) {
      if (((JCBlock) s).stats.isEmpty()) { comments(((JCBlock) s).endpos); return; }
      line("{"); scoped(s); line("}");
    } else if (s instanceof JCIf) ifStmt((JCIf) s, "");
    else if (s instanceof JCWhileLoop) whileLoop((JCWhileLoop) s, s);
    else if (s instanceof JCDoWhileLoop) doLoop((JCDoWhileLoop) s, s);
    else if (s instanceof JCForLoop) forLoop((JCForLoop) s, s);
    else if (s instanceof JCLabeledStatement) labeled((JCLabeledStatement) s);
    else if (s instanceof JCSwitch) switchStmt((JCSwitch) s, s);
    else if (s instanceof JCReturn) ret((JCReturn) s);
    else if (s instanceof JCBreak) { if (!tailBreaks.contains(s)) jump(((JCBreak) s).target, false, s); broken.computeIfAbsent(((JCBreak) s).target, k -> new HashSet<>()).addAll(old); }
    else if (s instanceof JCContinue) { jump(((JCContinue) s).target, true, s); continued.computeIfAbsent(((JCContinue) s).target, k -> new HashSet<>()).addAll(old); }
    else if (s instanceof JCThrow) {
      X x = checked(ex(((JCThrow) s).expr), nulls.thrown(((JCThrow) s).expr));
      thrPoint();
      line("fail thrown(" + x.p() + ".r)");
    } else if (s instanceof JCTry) tryStmt((JCTry) s);
    else if (s instanceof JCSynchronized) {
      JCSynchronized y = (JCSynchronized) s;
      sync(checked(as(ex(y.lock), "Ljava.lang.Object;"), nulls.enter(y.lock)), () -> { line("{"); scoped(y.body); line("}"); }, completes(y.body));
    } else throw bug(s, "statement");
    slots = keep;
  }

  /** How many `if`s without `else` stand inside each other, each at the end of the one around it. */
  static int nested(JCStatement s) {
    int n = 0;
    while (true) {
      while (s instanceof JCBlock && !((JCBlock) s).stats.isEmpty()) s = ((JCBlock) s).stats.last();
      if (!(s instanceof JCIf) || ((JCIf) s).elsepart != null) return n;
      n++;
      s = ((JCIf) s).thenpart;
    }
  }

  /** Blood allows about 100 levels, and generated parsers have more. */
  void flatIf(JCStatement s) {
    if (s instanceof JCBlock) { List<JCStatement> l = ((JCBlock) s).stats; for (int i = 0; i < l.size() - 1; i++) stmt(l.get(i)); if (!l.isEmpty()) flatIf(l.get(l.size() - 1)); return; }
    if (!(s instanceof JCIf) || ((JCIf) s).elsepart != null) { stmt(s); return; }
    visited.add(s);
    line("if !(" + ex(((JCIf) s).cond, "Z").s + ") { break }");
    flatIf(((JCIf) s).thenpart);
  }

  void ifStmt(JCIf s, String prefix) {
    visited.add(s);
    if (prefix.isEmpty() && nested(s) > 24) { careful(() -> once(new Loop(), () -> { flatIf(s); return true; })); return; }
    line(prefix + "if " + cond(s.cond) + (assertion(s.cond) ? " && vm.asserts(C_" + c.name + ")" : "") + " {");
    Facts before = facts;
    int changed = changes.size();
    Set<Object> o = new HashSet<>(old);
    learn(s.cond, true);
    scoped(s.thenpart);
    Set<Object> o1 = goesOn(s.thenpart) ? old : Set.of();
    old = o; restore(before, changed);
    learn(s.cond, false);
    JCStatement e = s.elsepart;
    while (e instanceof JCBlock && ((JCBlock) e).stats.size() == 1 && ((JCBlock) e).stats.head instanceof JCIf && ((JCIf) ((JCBlock) e).stats.head).elsepart != null) e = ((JCBlock) e).stats.head;
    if (e instanceof JCIf) ifStmt((JCIf) e, "} else ");
    else {
      if (e != null && !(e instanceof JCSkip)) { line("} else {"); scoped(e); }
      line("}");
    }
    if (e != null && !goesOn(e)) old.clear();
    old.addAll(o1); restore(before, changed);
  }

  /** Code with ways through it that nobody follows here: after it, everything can be from before a collection if there was one. */
  void careful(Runnable r) {
    int gc = gcSeq, last = lastSeq, changed = changes.size();
    Facts before = facts;
    Set<Object> o = new HashSet<>(old), all = new HashSet<>(alive);
    int lost = losses.size();
    r.run();
    old.addAll(o); old.addAll(losses.subList(lost, losses.size()));
    if (gcSeq != gc || lastSeq != last) old.addAll(all);
    restore(before, changed);
  }

  /** `!$assertionsDisabled && !condition`, which javac makes of `assert`. */
  static boolean assertion(JCExpression e) {
    e = TreeInfo.skipParens(e);
    if (e instanceof JCBinary && e.getTag() == JCTree.Tag.AND) e = TreeInfo.skipParens(((JCBinary) e).lhs);
    if (!(e instanceof JCUnary)) return false;
    Symbol f = TreeInfo.symbol(TreeInfo.skipParens(((JCUnary) e).arg));
    return f != null && f.name.toString().equals("$assertionsDisabled");
  }
  static boolean isTrue(JCExpression e) { return e == null || TreeInfo.skipParens(e).type.constValue() instanceof Number && ((Number) TreeInfo.skipParens(e).type.constValue()).intValue() == 1; }
  static boolean isFalse(JCExpression e) { return e != null && TreeInfo.skipParens(e).type.constValue() instanceof Number && ((Number) TreeInfo.skipParens(e).type.constValue()).intValue() == 0; }

  Loop loop(JCStatement s, JCStatement outer) {
    Loop l = new Loop();
    l.breaks.add(s);
    // `outer` is the statement with its labels.
    for (JCStatement o = outer; o instanceof JCLabeledStatement; o = ((JCLabeledStatement) o).body) l.breaks.add(o);
    l.continues.add(s);
    return l;
  }

  /** Emits a loop. What can be from before a collection when a round ends, can be so when the next one begins: the next time that the whole program is emitted, this is known. */
  void looping(JCStatement s, Runnable r) {
    int spin0 = spinSeq, changed = changes.size();
    Facts before = facts;
    forget(changedIn(s));
    Set<Object> head = m.old.computeIfAbsent(s, k -> new HashSet<>());
    old.addAll(head);
    r.run();
    restore(before, changed);
    // A loop that may wait for another thread must not keep that one from collecting. A function that can collect need not come to a place where it stops for others.
    if (spinSeq > spin0) m.polls.add(s);
    head.addAll(old);
    head.addAll(continued.getOrDefault(s, Set.of()));
    old = new HashSet<>(ended.getOrDefault(s, Set.of()));
  }
  /** The condition of a loop was evaluated: this is what holds after the loop. */
  String cond(JCStatement loop, String c) { ended.computeIfAbsent(loop, k -> new HashSet<>()).addAll(old); return c; }

  void poll(JCStatement s) { if (!m.polls.contains(s)) return; ind++; line("th.poll(vm)"); ind--; gcPoint(); }

  void body(Loop l, JCStatement s) {
    levels.add(l);
    scoped(s);
    levels.remove(levels.size() - 1);
  }

  /** The start of an endless loop. Blood wants a `loop` to have some exit; one that only ends with an exception is a `while`. */
  static String head(JCStatement s) {
    boolean[] exit = {false};
    Set<JCTree> in = Collections.newSetFromMap(new IdentityHashMap<>());
    new TreeScanner() { @Override public void scan(JCTree t) { if (t != null) in.add(t); super.scan(t); } }.scan(s);
    new TreeScanner() {
      @Override public void visitReturn(JCReturn t) { exit[0] = true; }
      @Override public void visitBreak(JCBreak t) { exit[0] |= t.target == s || !in.contains(t.target); }
      @Override public void visitContinue(JCContinue t) { exit[0] |= !in.contains(t.target); }
    }.scan(s);
    return exit[0] ? "loop {" : "while true {";
  }

  void whileLoop(JCWhileLoop s, JCStatement outer) {
    visited.add(s);
    Loop l = loop(s, outer);
    looping(s, () -> {
      line(isTrue(s.cond) ? head(s) : "while " + cond(s, cond(s.cond)) + " {");
      learn(s.cond, true);
      poll(s);
      body(l, s.body);
      line("}");
    });
    after(l);
  }

  void doLoop(JCDoWhileLoop s, JCStatement outer) {
    visited.add(s);
    Loop l = loop(s, outer);
    boolean cont = jumpsTo(s.body, s, true);
    looping(s, () -> {
      if (cont) {
        // `continue` goes to the condition; the first round skips it.
        String go = fresh("go");
        line("let " + go + ": bool = true");
        String head = capture(() -> body(l, s.body));
        old.addAll(continued.getOrDefault(s, Set.of()));
        line("while " + go + " || " + cond(s, cond(s.cond)) + " {");
        ind++; line(go + " = false"); ind--;
        poll(s);
        out.append(head);
        line("}");
      } else {
        line(isTrue(s.cond) || !completes(s.body) ? head(s) : "loop {");
        poll(s);
        body(l, s.body);
        if (!isTrue(s.cond)) { if (completes(s.body)) { ind++; line("if !(" + cond(s, ex(s.cond, "Z").s) + ") { break }"); ind--; } else unreachable(s.cond, "the body of the loop never ends"); }
        line("}");
      }
    });
    after(l);
  }

  void forLoop(JCForLoop s, JCStatement outer) {
    visited.add(s);
    boolean scope = !s.init.isEmpty();
    if (scope) { line("{"); ind++; }
    int keep = slots;
    stmts(s.init);
    Loop l = loop(s, outer);
    l.update = () -> { for (JCExpressionStatement u : s.step) { int k = slots; line(discard(u.expr).s); slots = k; } };
    looping(s, () -> {
      line(isTrue(s.cond) ? head(s) : "while " + cond(s, cond(s.cond)) + " {");
      if (s.cond != null) learn(s.cond, true);
      poll(s);
      body(l, s.body);
      if (completes(s.body)) { ind++; l.update.run(); ind--; }
      else for (JCExpressionStatement u : s.step) if (!visited.contains(TreeInfo.skipParens(u.expr))) unreachable(u, "the body of the loop never ends");
      line("}");
    });
    slots = keep;
    if (scope) { ind--; line("}"); }
    after(l); // outside of the block: javac has the same names for the counter of each `for (x : list)`, and a jump that goes on with a loop further out counts there
  }

  void labeled(JCLabeledStatement s) {
    JCStatement t = s;
    while (t instanceof JCLabeledStatement) t = ((JCLabeledStatement) t).body;
    if (t instanceof JCWhileLoop) whileLoop((JCWhileLoop) t, s);
    else if (t instanceof JCDoWhileLoop) doLoop((JCDoWhileLoop) t, s);
    else if (t instanceof JCForLoop) forLoop((JCForLoop) t, s);
    else if (t instanceof JCSwitch) switchStmt((JCSwitch) t, s);
    else {
      Loop l = loop(t, s);
      l.continues.clear();
      JCStatement in = t;
      once(l, () -> { if (in instanceof JCBlock) stmts(((JCBlock) in).stats); else stmt(in); return completes(in); });
    }
  }

  /** A loop that runs once, so that `break` can leave the code in it. Without a way out, which Blood does not take, it is a `while`. */
  void once(Loop l, java.util.function.BooleanSupplier code) {
    int keep = slots, changed = changes.size();
    Facts before = facts;
    String body = capture(() -> {
      levels.add(l);
      ind++;
      if (code.getAsBoolean()) { line("break"); l.left = true; }
      ind--;
      levels.remove(levels.size() - 1);
    });
    slots = keep;
    line(ONCE + (l.left ? "loop {" : "while true {"));
    out.append(body);
    line("}");
    restore(before, changed);
    after(l);
  }

  // ---------------------------------------------------------------- jumps

  void jump(JCTree target, boolean cont, JCStatement at) {
    Loop first = null;
    List<Loop> crossed = new ArrayList<>();
    List<Catch> open = new ArrayList<>();
    for (int i = levels.size() - 1; i >= 0; i--) {
      Level v = levels.get(i);
      if (v instanceof Fin) { open.add((Fin) v); finish((Fin) v, i, open); open.clear(); }
      else if (v instanceof Catch) open.add((Catch) v);
      else {
        Loop l = (Loop) v;
        if ((cont ? l.continues : l.breaks).contains(target)) {
          if (crossed.isEmpty()) { leaveLoop(l, i, cont); return; }
          Jump j = null;
          for (Jump k : jumps) if (k.target == target && k.cont == cont) j = k;
          if (j == null) { j = new Jump(); j.target = target; j.cont = cont; j.code = jumps.size() + 1; jumps.add(j); }
          for (Loop k : crossed) k.pending.add(j);
          usesJump = true;
          line("jmp = " + j.code);
          line("break");
          crossed.get(0).left = true;
          return;
        }
        crossed.add(l);
      }
    }
    throw bug(at, "jump target not found");
  }

  void leaveLoop(Loop l, int level, boolean cont) {
    if (cont && l.update != null) at(level, l.update);
    l.left |= !cont;
    line(cont ? "continue" : "break");
  }

  /** Emits code as if it stood at an outer level. But it stands in the loops inside of that one: a `finally` that jumps by itself has to leave them, too. */
  void at(int level, Runnable r) {
    List<Level> rest = new ArrayList<>(levels.subList(level, levels.size()));
    levels.subList(level, levels.size()).clear();
    for (Level v : rest) if (v instanceof Loop) levels.add(v);
    r.run();
    levels.subList(level, levels.size()).clear();
    levels.addAll(rest);
  }

  /** Runs a finalizer because the code jumps out of its `try`. */
  void finish(Fin v, int level, List<Catch> crossed) {
    for (Catch k : crossed) k.flags.add(v.flag);
    line(v.flag + " = true");
    at(level, v.code);
  }

  /** After a loop: goes on with the jumps that only passed through it. */
  void after(Loop l) {
    for (JCTree t : l.breaks) old.addAll(broken.getOrDefault(t, Set.of()));
    for (Jump j : l.pending) {
      int i = levels.size() - 1;
      while (!(levels.get(i) instanceof Loop)) i--;
      Loop o = (Loop) levels.get(i);
      line("if jmp == " + j.code + " {");
      ind++;
      // Here the code goes on that jumped.
      Set<Object> here = new HashSet<>(old), from = (j.cont ? continued : broken).computeIfAbsent(j.target, k -> new HashSet<>());
      old.addAll(from);
      if ((j.cont ? o.continues : o.breaks).contains(j.target)) { line("jmp = 0"); leaveLoop(o, i, j.cont); }
      else { line("break"); o.left = true; }
      from.addAll(old);
      old = here;
      ind--;
      line("}");
    }
  }

  void ret(JCReturn s) {
    boolean fin = false;
    for (Level v : levels) { fin |= v instanceof Fin; if (v instanceof Loop) ((Loop) v).left = true; }
    X x = s.expr == null ? null : ex(s.expr, m.ret);
    if (x != null && Model.isRef(m.ret) && !x.fixed && !b.lasts(m.ret)) m.loose = true;
    if (fin && x != null && !(x.pure && x.reads.isEmpty() && x.k != null)) {
      String r = fresh("r");
      // The finalizer can give the local another value.
      if (!x.fixed) x.root = false;
      X y = keep(x);
      line("let " + r + ": " + bty(m.ret) + " = " + y.s);
      x = new X(r, m.ret);
    }
    List<Catch> open = new ArrayList<>();
    for (int i = levels.size() - 1; i >= 0; i--) {
      Level v = levels.get(i);
      if (v instanceof Catch) open.add((Catch) v);
      if (v instanceof Fin) { finish((Fin) v, i, open); open.clear(); }
    }
    if (x == null) line(POP + "return ()");
    else line("return " + LEAVE + x.s + LEFT);
  }

  // ---------------------------------------------------------------- switch

  static final class Group { final List<JCExpression> labels = new ArrayList<>(); boolean dflt; List<JCStatement> stats = List.of(); }

  void switchStmt(JCSwitch s, JCStatement outer) {
    visited.add(s);
    List<Group> gs = new ArrayList<>();
    Group g = new Group();
    for (JCCase k : s.cases) {
      for (JCCaseLabel l : k.labels) {
        if (l instanceof JCConstantCaseLabel) g.labels.add(((JCConstantCaseLabel) l).expr); else g.dflt = true;
      }
      if (k.stats.isEmpty()) continue;
      g.stats = k.stats;
      gs.add(g);
      g = new Group();
    }
    if (!g.labels.isEmpty() || g.dflt) gs.add(g);
    X sel = ex(s.selector);
    String t = sel.ty;
    if (gs.isEmpty()) { if (!sel.pure) line("let _ = " + sel.s); return; }
    // Variables of one group that another one uses live outside of the match.
    boolean through = false, inner = false;
    for (int i = 0; i < gs.size(); i++) {
      if (i < gs.size() - 1 && completesAll(gs.get(i).stats)) through = true;
      Set<JCBreak> tails = new HashSet<>();
      if (!gs.get(i).stats.isEmpty()) tails(gs.get(i).stats.get(gs.get(i).stats.size() - 1), s, tails);
      int all = 0;
      for (JCStatement x : gs.get(i).stats) all += breaksTo(x, s);
      if (all == tails.size()) tailBreaks.addAll(tails); else inner = true;
    }
    for (JCStatement o = outer; o instanceof JCLabeledStatement; o = ((JCLabeledStatement) o).body) if (jumpsTo(s, o, false)) inner = true;
    hoistShared(gs);
    Loop l = loop(s, outer);
    l.continues.clear();
    if (through) {
      // A group that runs into the next one: every group from the entry on runs until a break.
      for (Group x : gs) for (JCStatement y : x.stats) undoTails(y);
      String at = fresh("go");
      StringBuilder b = new StringBuilder("let " + at + ": i32 = match " + paren(typed(sel)) + " { ");
      int dflt = gs.size();
      for (int i = 0; i < gs.size(); i++) {
        if (gs.get(i).dflt) dflt = i;
        if (!gs.get(i).labels.isEmpty()) b.append(pattern(gs.get(i), t)).append(" => ").append(i).append(", ");
      }
      line(b.append("_ => ").append(dflt).append(" }").toString());
      Set<Object> first = new HashSet<>(old);
      Facts before = facts;
      int changed = changes.size();
      once(l, () -> {
        boolean ends = false;
        for (int i = 0; i < gs.size(); i++) {
          int k = i;
          old.addAll(first); restore(before, changed);
          boolean done = !completesAll(gs.get(i).stats);
          int keep = slots;
          if (ends) line("if " + at + " == " + k + " {"); else line("if " + at + " <= " + k + " {");
          ind++;
          stmts(gs.get(i).stats);
          ind--;
          line("}");
          slots = keep;
          ends = done;
        }
        old.addAll(first);
        return true;
      });
      return;
    }
    Runnable match = () -> {
      line("match " + paren(typed(sel)) + " {");
      boolean dflt = false;
      ind++;
      Set<Object> first = new HashSet<>(old), all = new HashSet<>();
      Facts before = facts;
      int changed = changes.size();
      for (Group x : gs) {
        if (x.dflt) dflt = true;
        // The default group matches whatever is left, so it goes last.
        if (!x.dflt) { old = new HashSet<>(first); arm(pattern(x, t), x); restore(before, changed); if (completesAll(x.stats)) all.addAll(old); }
      }
      for (Group x : gs) if (x.dflt) { old = new HashSet<>(first); arm("_", x); restore(before, changed); if (completesAll(x.stats)) all.addAll(old); }
      if (!dflt) { line("_ => {}"); all.addAll(first); }
      ind--;
      line("}");
      old = all;
      old.addAll(broken.getOrDefault(s, Set.of()));
    };
    if (inner) once(l, () -> { match.run(); return true; });
    else match.run(); // every `break` was the last thing in its group
  }

  static String paren(String s) { return s.indexOf('{') >= 0 ? "(" + s + ")" : s; }

  void arm(String pattern, Group g) {
    int keep = slots;
    line(pattern + " => {");
    ind++;
    stmts(g.stats);
    ind--;
    line("}");
    slots = keep;
  }

  String pattern(Group g, String t) {
    StringBuilder b = new StringBuilder();
    for (JCExpression e : g.labels) { if (b.length() > 0) b.append(" | "); X x = ex(e); b.append(x.named && x.ty.equals(t) ? x.s : constText(Build.coerceConst(x.k, t), t)); }
    return b.toString();
  }

  /** In Java the whole switch is one scope: `case 1: int x; ... case 2: x = 3;`. */
  void hoistShared(List<Group> gs) {
    Map<Symbol, JCVariableDecl> decl = new LinkedHashMap<>();
    Map<Symbol, Integer> in = new HashMap<>();
    Set<Symbol> shared = new LinkedHashSet<>();
    for (int i = 0; i < gs.size(); i++) {
      for (JCStatement s : gs.get(i).stats) if (s instanceof JCVariableDecl) { decl.put(((JCVariableDecl) s).sym, (JCVariableDecl) s); in.put(((JCVariableDecl) s).sym, i); }
    }
    for (int i = 0; i < gs.size(); i++) {
      int k = i;
      for (JCStatement s : gs.get(i).stats) new TreeScanner() {
        @Override public void visitIdent(JCIdent t) { Integer at = in.get(t.sym); if (at != null && at != k) shared.add(t.sym); }
      }.scan(s);
    }
    for (Symbol s : shared) { declareLocal(s); line(letLine(s, null)); hoisted.add(s); }
  }

  final Set<Symbol> hoisted = new HashSet<>();

  void tails(JCStatement s, JCSwitch t, Set<JCBreak> r) {
    if (s instanceof JCBreak) { if (((JCBreak) s).target == t) r.add((JCBreak) s); }
    else if (s instanceof JCBlock) { if (!((JCBlock) s).stats.isEmpty()) tails(((JCBlock) s).stats.last(), t, r); }
    else if (s instanceof JCIf) { tails(((JCIf) s).thenpart, t, r); if (((JCIf) s).elsepart != null) tails(((JCIf) s).elsepart, t, r); }
  }

  void undoTails(JCStatement s) { new TreeScanner() { @Override public void visitBreak(JCBreak t) { tailBreaks.remove(t); } }.scan(s); }

  static int breaksTo(JCTree in, JCTree t) {
    int[] n = {0};
    new TreeScanner() { @Override public void visitBreak(JCBreak b) { if (b.target == t) n[0]++; } }.scan(in);
    return n[0];
  }

  static boolean jumpsTo(JCTree in, JCTree t, boolean cont) {
    boolean[] r = {false};
    new TreeScanner() {
      @Override public void visitBreak(JCBreak b) { if (!cont && b.target == t) r[0] = true; }
      @Override public void visitContinue(JCContinue b) { if (cont && b.target == t) r[0] = true; }
    }.scan(in);
    return r[0];
  }

  // ---------------------------------------------------------------- what Java says about reaching the end

  static boolean completesAll(List<? extends JCStatement> l) { for (JCStatement s : l) if (!completes(s)) return false; return true; }

  static boolean completes(JCStatement s) {
    if (s instanceof JCReturn || s instanceof JCThrow || s instanceof JCBreak || s instanceof JCContinue) return false;
    if (s instanceof JCBlock) return completesAll(((JCBlock) s).stats);
    if (s instanceof JCIf) return ((JCIf) s).elsepart == null || completes(((JCIf) s).thenpart) || completes(((JCIf) s).elsepart);
    if (s instanceof JCWhileLoop) return !isTrue(((JCWhileLoop) s).cond) || jumpsTo(s, s, false);
    if (s instanceof JCForLoop) return !isTrue(((JCForLoop) s).cond) || jumpsTo(s, s, false);
    if (s instanceof JCDoWhileLoop) {
      JCDoWhileLoop d = (JCDoWhileLoop) s;
      return jumpsTo(s, s, false) || !isTrue(d.cond) && (completes(d.body) || jumpsTo(d.body, d, true));
    }
    if (s instanceof JCLabeledStatement) return completes(((JCLabeledStatement) s).body) || jumpsTo(s, s, false);
    if (s instanceof JCSynchronized) return completes(((JCSynchronized) s).body);
    if (s instanceof JCTry) {
      JCTry t = (JCTry) s;
      if (t.finalizer != null && !completes(t.finalizer)) return false;
      boolean r = completes(t.body);
      for (JCCatch k : t.catchers) r |= completes(k.body);
      return r;
    }
    if (s instanceof JCSwitch) {
      JCSwitch w = (JCSwitch) s;
      boolean dflt = false;
      for (JCCase k : w.cases) for (JCCaseLabel l : k.labels) dflt |= l instanceof JCDefaultCaseLabel;
      return !dflt || w.cases.isEmpty() || completesAll(w.cases.last().stats) || jumpsTo(s, s, false);
    }
    return true;
  }

  /** Whether Blood sees too that nothing comes after this. */
  boolean ends(JCStatement s) {
    if (s instanceof JCReturn || s instanceof JCThrow || dead(s)) return true;
    if (s instanceof JCBlock) return ends(((JCBlock) s).stats);
    if (s instanceof JCIf) return ((JCIf) s).elsepart != null && ends(((JCIf) s).thenpart) && ends(((JCIf) s).elsepart);
    return false;
  }
  /** What stands behind one that never ends isn't written (`stmts`), so the last one that counts is the first of these. */
  boolean ends(List<? extends JCStatement> l) { for (JCStatement s : l) if (!goesOn(s)) return ends(s); return false; }

  // ---------------------------------------------------------------- exceptions

  void tryStmt(JCTry t) {
    if (t.finalizer == null || t.finalizer.stats.isEmpty()) { tryCatch(t, null); return; }
    if ((t.finalizer.flags & Flags.BODY_ONLY_FINALIZE) != 0) {
      // From try-with-resources: runs when the body is left, but neither after an exception nor inside of this try.
      Fin v = new Fin();
      v.flag = fresh("f");
      v.code = () -> { line("{"); scoped(t.finalizer); line("}"); };
      tryCatch(t, v);
      if (completes(t.body)) v.code.run();
      else if (!visited.contains(t.finalizer.stats.head)) unreachable(t.finalizer, "the try block never ends");
      return;
    }
    boolean ok = completes(t.body);
    for (JCCatch k : t.catchers) ok |= completes(k.body);
    protect(() -> tryCatch(t, null), () -> { line("{"); scoped(t.finalizer); line("}"); }, ok, completes(t.finalizer));
  }

  void sync(X lock, Runnable body, boolean completes) {
    String n = fresh("m");
    // The local that names the object can get another value.
    if (!lock.fixed) lock.root = false;
    X k = keep(lock);
    line("let " + n + ": Object = " + k.s);
    gcPoint();
    line(n + ".enter(vm, mut th)?");
    protect(body, () -> line(n + ".exit(vm, mut th)"), completes, true);
  }

  void protect(Runnable body, Runnable finalizer, boolean completes, boolean finalizerCompletes) {
    Fin v = new Fin();
    v.flag = fresh("f");
    v.code = finalizer;
    int thr = thrSeq, gc = gcSeq, last = lastSeq, changed = changes.size();
    Facts before = facts;
    Set<Object> o = new HashSet<>(old), all = new HashSet<>(alive);
    int lost = losses.size();
    ind++;
    String code = capture(() -> { levels.add(v); body.run(); levels.remove(levels.size() - 1); });
    ind--;
    boolean flagged = code.contains(v.flag + " = true");
    if (flagged) line("let " + v.flag + ": bool = false");
    if (thrSeq != thr) {
      // A `finally` that always leaves by itself keeps every exception of the body: for the code around it there is only what the `finally` throws.
      if (!finalizerCompletes && v.flags.isEmpty()) thrSeq = thr;
      String e = fresh("e");
      line("try {");
      out.append(code);
      line("} catch { " + e + " => {");
      int keep = slots;
      ind++;
      Set<Object> now = old;
      old = new HashSet<>(o);
      old.addAll(losses.subList(lost, losses.size())); restore(before, changed);
      if (gcSeq != gc || lastSeq != last) { old.addAll(all); fx |= Model.GC; }
      passThrough(v, e);
      unwind();
      if (frame) { fx |= Model.VM; line("vm.st(" + at(slot()) + ", " + e + ".ref())"); }
      finalizer.run();
      if (finalizerCompletes) line("fail " + e);
      old = now;
      ind--;
      slots = keep;
      line("} }");
    } else {
      line("{");
      out.append(code);
      line("}");
    }
    if (completes) finalizer.run();
  }

  void passThrough(Catch v, String e) {
    if (v.flags.isEmpty()) return;
    line("if " + String.join(" || ", v.flags) + " { fail " + e + " }");
  }

  /** Drops the frames of the functions the exception came through, and what this one kept for the code that did not end. After an
   *  OutOfMemoryError that may be what filled the memory. */
  void unwind() { if ((m.fx & (Model.GC | Model.LAST)) != 0) { fx |= Model.TH | Model.VM; line(UNWIND + "" + slots); } }

  void tryCatch(JCTry t, Fin fin) {
    if (t.catchers.isEmpty()) { line("{"); scoped(t.body); line("}"); return; }
    Catch v = new Catch();
    int thr = thrSeq, gc = gcSeq, last = lastSeq, changed = changes.size();
    Facts before = facts;
    Set<Object> o = new HashSet<>(old), all = new HashSet<>(alive);
    int lost = losses.size();
    String code = capture(() -> { levels.add(v); if (fin != null) levels.add(fin); scoped(t.body); if (fin != null) levels.remove(levels.size() - 1); levels.remove(levels.size() - 1); });
    if (fin != null && code.contains(fin.flag + " = true")) { v.flags.add(fin.flag); line("let " + fin.flag + ": bool = false"); }
    if (thrSeq == thr) { line("{"); out.append(code); line("}"); for (JCCatch k : t.catchers) unreachable(k, "nothing in the try block can throw"); return; }
    String e = fresh("e");
    line("try {");
    out.append(code);
    line("} catch { " + e + " => {");
    int keep = slots;
    ind++;
    passThrough(v, e);
    Set<Object> after = goesOn(t.body) ? old : new HashSet<>();
    old = new HashSet<>(o);
    old.addAll(losses.subList(lost, losses.size())); restore(before, changed);
    if (gcSeq != gc || lastSeq != last) old.addAll(all);
    unwind();
    boolean gone = true;
    List<JCTree> bodies = new ArrayList<>();
    for (JCCatch k : t.catchers) { gone &= dead(k.body); bodies.add(k.body); }
    if (gone && apart(t, bodies, e, k -> k.handlers(t, e, after))) { ind--; slots = keep; line("} }"); old = after; return; }
    handlers(t, e, after);
    ind--;
    slots = keep;
    line("} }");
    old = after; restore(before, changed);
  }

  /** The catch clauses of a statement for the exception `e`. `after` gets what can be from before a collection where one of them ends. */
  void handlers(JCTry t, String e, Set<Object> after) {
    String x = "xx" + e.substring(2);
    Facts before = facts;
    int changed = changes.size();
    gcPoint();
    fx |= Model.IO;
    int k = frame ? slot() : 0;
    line("let " + x + ": Throwable = caught(" + e + ", " + (frame ? at(k) : "0") + ", vm, mut th)");
    boolean first = true, all = false;
    for (JCCatch h : t.catchers) {
      List<String> types = new ArrayList<>();
      if (h.param.vartype instanceof JCTypeUnion) for (JCExpression u : ((JCTypeUnion) h.param.vartype).alternatives) types.add(Model.desc(f, u.type));
      else types.add(Model.desc(f, h.param.sym.type));
      StringBuilder test = new StringBuilder();
      for (String y : types) { test.append(test.length() == 0 ? "" : " || ").append(bty(y)).append(".is(").append(x).append(".r, vm)"); all |= y.equals("Ljava.lang.Throwable;"); }
      line((first ? "" : "} else ") + "if " + test + " {");
      first = false;
      int keep2 = slots;
      ind++;
      Set<Object> o = new HashSet<>(old);
      declareLocal(h.param.sym);
      X i = as(new X(x, "Ljava.lang.Throwable;"), Model.desc(f, h.param.sym.type));
      line(letLine(h.param.sym, i));
      stmts(h.body.stats);
      comments(h.body.endpos);
      if (goesOn(h.body)) after.addAll(old);
      old = o; restore(before, changed);
      ind--;
      slots = keep2;
    }
    line("} else { fail " + e + " }");
  }

  // ---------------------------------------------------------------- comments

  int cpos = -1;
  void comments(int upTo) {
    if (cpos < 0 || upTo == com.sun.tools.javac.util.Position.NOPOS || upTo <= cpos) return;
    for (String l : c.unit.comments(cpos, upTo)) line(l);
    cpos = upTo;
  }

  // ---------------------------------------------------------------- the function

  String signature(String name, String ret) {
    StringBuilder s = new StringBuilder("pub fn ").append(c.name).append('.').append(name).append('(');
    String sep = "";
    if (!m.isStatic) { s.append("this: ").append(c.name); sep = ", "; }
    int i = 0;
    for (String p : m.params) { s.append(sep).append(paramName(i++)).append(": ").append(bty(p)); sep = ", "; }
    if ((m.fx & Model.VM) != 0) { s.append(sep).append("vm: VM"); sep = ", "; }
    if ((m.fx & Model.TH) != 0) s.append(sep).append("mut th: Th");
    s.append(')');
    if (!ret.equals("V")) s.append(" -> ").append(bty(ret));
    return s + effects(m.fx);
  }

  /** Everything that has a thread can reach the system: entering a function looks at the native stack. */
  static String effects(int fx) { return ((fx & (Model.IO | Model.TH)) != 0 ? " needs { Os }" : "") + ((fx & Model.THR) != 0 ? " fails { Ex }" : ""); }

  String paramName(int i) { return m.decl == null ? "a" + i : names.get(m.decl.params.get(i).sym); }

  String function(Runnable code) {
    out = new StringBuilder();
    ind = 1;
    code.run();
    arrived(out.toString());
    String o = out.toString(), code_ = o.lines().filter(l -> !l.trim().startsWith("//")).collect(java.util.stream.Collectors.joining("\n"));
    // Getters and the like: a call would cost more than the body, so it goes into the caller, and needs no frame there.
    boolean small = m.decl != null && code_.length() < 260 && code_.lines().count() <= 4 && !code_.contains("loop ") && !code_.contains("while ") && !code_.contains("try ");
    Frames g = new Frames(this, o, m.framed ? "th.enter" : null, "");
    if (g.some) fx |= Model.VM | Model.TH | Model.THR | Model.GC;
    StringBuilder s = new StringBuilder();
    if (m.never) s.append("@cold ").append(arith ? "@overflow(wrap) " : "");
    else if (m.apart() || m.jump()) s.append("@inline(never) ").append(arith ? "@overflow(wrap) " : "");
    else if (m.here() || small && !g.some) s.append("@inline(always) ").append(arith ? "@overflow(wrap) " : "");
    else if (arith) s.append("@overflow(wrap)\n");
    s.append(signature(m.name, m.ret)).append(" {\n");
    if (usesJump) s.append("    let jmp: i32 = 0\n");
    return s.append(g.text).append("}\n").append(tail).toString();
  }

  /** Notes everything that did not get into the function: parts of the method that nobody looked at, and code that is not there as often as it was made. */
  void arrived(String text) {
    for (Map.Entry<String, List<JCTree>> e : made.entrySet()) {
      String k = e.getKey();
      int n = 0;
      for (int i = text.indexOf(k); i >= 0 && n < e.getValue().size(); i = text.indexOf(k, i + 1)) n++;
      if (n < e.getValue().size()) w.lost(m, k, e.getValue().get(n), e.getValue().size() - n);
    }
    if (c.lambda != null || m.decl == null && m != c.clinit) return;
    TreeScanner all = new TreeScanner() {
      @Override public void scan(JCTree t) {
        if (t == null || t instanceof JCSkip || t instanceof JCModifiers) return;
        w.parts.incrementAndGet();
        boolean something = t instanceof JCMethodInvocation || t instanceof JCNewClass || t instanceof JCNewArray || t instanceof JCAssign || t instanceof JCAssignOp || t instanceof JCUnary || t instanceof JCBinary
            || t instanceof JCConditional || t instanceof JCTypeCast || t instanceof JCInstanceOf || t instanceof LetExpr || t instanceof JCThrow || t instanceof JCReturn || t instanceof JCIf || t instanceof JCTry
            || t instanceof JCSwitch || t instanceof JCBreak || t instanceof JCContinue || t instanceof JCSynchronized || t instanceof JCDoWhileLoop || t instanceof JCWhileLoop || t instanceof JCForLoop;
        if (something && !visited.contains(t)) {
          // javac's own constants, and code behind a condition that is a constant.
          boolean constant = t instanceof JCExpression && ((JCExpression) t).type != null && ((JCExpression) t).type.constValue() != null;
          if (!constant) w.lost(m, "NOT LOOKED AT", t, 1);
        }
        if (t instanceof JCExpression && ((JCExpression) t).type != null && ((JCExpression) t).type.constValue() != null) return;
        super.scan(t);
      }
    };
    if (m != c.clinit) all.scan(m.decl.body);
    if (m == c.clinit || m.ctor && TreeInfo.isInitialConstructor(m.decl)) for (JCTree t : c.decl.defs) {
      if (t instanceof JCVariableDecl && ((JCVariableDecl) t).sym.isStatic() == (m == c.clinit)) { Fld v = c.fieldByName.get(((JCVariableDecl) t).name.toString()); if (v.image == null && !Build.isAssertFlag(v)) all.scan(((JCVariableDecl) t).init); }
      else if (t instanceof JCBlock && ((((JCBlock) t).flags & Flags.STATIC) != 0) == (m == c.clinit)) all.scan(t);
    }
  }

  void params() {
    new TreeScanner() {
      void set(JCExpression e) { Symbol s = TreeInfo.symbol(TreeInfo.skipParens(e)); if (s != null && !(TreeInfo.skipParens(e) instanceof JCArrayAccess)) assigned.add(s); }
      @Override public void visitAssign(JCAssign t) { set(t.lhs); super.visitAssign(t); }
      @Override public void visitAssignop(JCAssignOp t) { set(t.lhs); super.visitAssignop(t); }
      @Override public void visitUnary(JCUnary t) { if (t.getTag().isIncOrDecUnaryOp()) set(t.arg); super.visitUnary(t); }
    }.scan(m.decl.body);
    for (JCVariableDecl p : m.decl.params) {
      params.add(p.sym);
      String n = Build.local(p.name.toString());
      while (names.containsValue(n)) n += "_";
      names.put(p.sym, n);
    }
    for (JCVariableDecl p : m.decl.params) {
      if (!assigned.contains(p.sym)) continue;
      String n = names.get(p.sym);
      declareLocal(p.sym);
      names.put(p.sym, n);
      line(letLine(p.sym, new X(n, Model.desc(f, p.sym.type)).fixed()));
    }
  }

  String emit() {
    if (m == c.clinit) return function(this::clinit);
    if (c.lambda != null) return function(this::lambdaBody);
    return function(() -> {
      params();
      cpos = TreeInfo.getStartPos(m.decl.body);
      List<JCStatement> l = m.decl.body.stats;
      Runnable run = () -> { if (m.ctor) constructor(l); else stmts(l); comments(m.decl.body.endpos); };
      boolean done = completesAll(l);
      if ((m.flags & Flags.SYNCHRONIZED) != 0) sync(m.isStatic ? as(classLiteral("L" + c.flat + ";"), "Ljava.lang.Object;") : as(thisX(), "Ljava.lang.Object;"), run, done);
      else run.run();
      if (done) { if (m.ret.equals("V")) out.append("    ".repeat(ind)).append(POP).append("return ()\n"); }
      else if (!m.ret.equals("V") && ((m.flags & Flags.SYNCHRONIZED) != 0 || !ends(l))) line("return " + zero(m.ret)); // not reached
    });
  }

  /** Java runs the field initializers right after the call of the superclass's constructor. */
  void constructor(List<JCStatement> l) {
    int i = 0;
    while (i < l.size() && TreeInfo.isSyntheticInit(l.get(i))) stmt(l.get(i++));
    boolean initial = TreeInfo.isInitialConstructor(m.decl);
    if (i < l.size() && TreeInfo.isSelfCall(l.get(i))) stmt(l.get(i++));
    while (i < l.size() && TreeInfo.isSyntheticInit(l.get(i))) stmt(l.get(i++));
    if (initial) {
      int at = cpos;
      cpos = -1;
      for (JCTree t : c.decl.defs) {
        if (t instanceof JCVariableDecl && !((JCVariableDecl) t).sym.isStatic() && ((JCVariableDecl) t).init != null) initField((JCVariableDecl) t);
        else if (t instanceof JCBlock && (((JCBlock) t).flags & Flags.STATIC) == 0 && !((JCBlock) t).stats.isEmpty()) stmt((JCBlock) t);
      }
      cpos = at;
    }
    while (i < l.size()) stmt(l.get(i++));
  }

  void initField(JCVariableDecl d) {
    int keep = slots;
    Fld v = c.fieldByName.get(d.name.toString());
    X x = ex(d.init, v.ty);
    fx |= Model.VM;
    // A constructor of a superclass can have called a method that sets it.
    if (b.replaced(v)) { line("this." + v.name + "put(" + keep(x).s + ", vm, mut th)?"); gcPoint(); }
    else line(v.isStatic ? c.name + "." + v.name + "set(" + x.s + ", vm)" : "this." + v.name + "set(" + x.s + ", vm)");
    slots = keep;
  }

  void clinit() {
    for (JCTree t : c.decl.defs) {
      if (t instanceof JCVariableDecl) {
        JCVariableDecl d = (JCVariableDecl) t;
        Fld v = c.fieldByName.get(d.name.toString());
        if (v.isStatic && d.init != null && v.constant == null && v.image == null && !Build.isAssertFlag(v)) initField(d);
      } else if (t instanceof JCBlock && (((JCBlock) t).flags & Flags.STATIC) != 0) stmt((JCBlock) t);
    }
    out.append("    ").append(POP).append("return ()\n");
  }

  // ---------------------------------------------------------------- lambdas

  static final Map<String, String> BOX = Map.of("I", "Ljava.lang.Integer;", "J", "Ljava.lang.Long;", "Z", "Ljava.lang.Boolean;", "C", "Ljava.lang.Character;",
      "B", "Ljava.lang.Byte;", "S", "Ljava.lang.Short;", "F", "Ljava.lang.Float;", "D", "Ljava.lang.Double;");
  static final Map<String, String> UNBOX = Map.of("I", "intValue", "J", "longValue", "Z", "booleanValue", "C", "charValue", "B", "byteValue", "S", "shortValue", "F", "floatValue", "D", "doubleValue");

  X checkCast(X x, String t) {
    if (x.ty.equals(t) || x.ty.equals("N")) return as(x, t);
    if (x.ty.charAt(0) == 'L' && t.charAt(0) == 'L' && clsOf(x.ty).isSubOf(clsOf(t)) || t.equals("Ljava.lang.Object;")) return as(x, t);
    fx |= Model.VM;
    thrPoint();
    String extra = bty(t).equals("Arr") ? elemCode(t.substring(1)) + ", " : "";
    X r = new X(bty(t) + ".cast(" + x.p() + ".r, " + extra + "vm)?", t).with(x).impure();
    r.root = x.root; r.fixed = x.fixed; r.nn = x.nn;
    return r;
  }

  /** Conversions a method reference makes between its interface's types and the method's. */
  @Override X adapt(X x, String t) {
    if (t.equals("V") || x.ty.equals(t)) return x;
    boolean a = Model.isRef(x.ty), z = Model.isRef(t);
    if (a && z) return checkCast(x, t);
    if (!a && !z) return conv(x, t);
    if (z) {
      String box = BOX.get(x.ty);
      X r = call(lookup(w.classes.get(box.substring(1, box.length() - 1)), "valueOf", List.of(x.ty), box, null), null, List.of(x), null);
      return as(r, t);
    }
    String from = x.ty.equals("Ljava.lang.Object;") || !UNBOXED.containsKey(x.ty) ? BOX.get(t) : x.ty, p = UNBOXED.get(from);
    X u = checkCast(x, from);
    return conv(invoke(lookup(clsOf(from), UNBOX.get(p), List.of(), p, null), u, List.of(), null), t);
  }

  static final Map<String, String> UNBOXED = new HashMap<>();
  static { for (Map.Entry<String, String> e : BOX.entrySet()) UNBOXED.put(e.getValue(), e.getKey()); }

  void lambdaBody() {
    Lambda l = c.lambda;
    m.loose = true;
    if (l.impl == null) { line("return " + zero(m.ret)); return; }
    List<X> all = new ArrayList<>();
    fx |= Model.VM;
    for (int i = 0; i < l.captured.size(); i++) {
      Fld v = c.fields.get(i);
      X x = new X("this." + v.name + "(vm)", v.ty);
      x.root = x.pure = true;
      all.add(x);
    }
    for (int i = 0; i < l.samParams.size(); i++) {
      X x = new X("a" + i, l.samParams.get(i));
      x.root = x.pure = true;
      all.add(Model.isRef(x.ty) ? checkCast(x, l.instParams.get(i)) : x);
    }
    boolean recv = !l.impl.isStatic && !l.impl.ctor;
    List<X> args = new ArrayList<>();
    X self = recv ? all.remove(0) : null;
    if (recv) self = checkCast(self, "L" + (l.implOwner.isSubOf(l.impl.cls) ? l.implOwner : l.impl.cls).flat + ";");
    for (int i = 0; i < all.size(); i++) args.add(adapt(all.get(i), l.impl.params.get(i)));
    X r = l.impl.ctor ? construct(l.impl.cls, l.impl, args) : recv && l.refKind != 7 ? invoke(l.impl, self, args, null) : call(l.impl, self, args, null);
    if (m.ret.equals("V")) { line(r.ty.equals("V") ? r.s : "let _ = " + r.s); line(POP + "return ()"); return; }
    X y = adapt(r, l.instRet);
    line("return " + LEAVE + adapt(y, m.ret).s + LEFT);
  }

  @Override String cond(JCExpression e) { return super.cond(e); }
}
