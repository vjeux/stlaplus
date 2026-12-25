package stla.spec;

import java.util.*;

/**
 * Machine code for x86-64 from {@link Code}. Two arrays of numbers belong to it: rdi points at the first element of the one that has the words
 * of the state from place 1 on, and room for the values that find no processor register; rsi points at the one for the next states. Its word 0
 * says where the next one goes, and word 1 is the first place where there is no room for the longest any more.
 *
 * The code has no loops, so each way through it goes forward in the text. A value stays in one place, a processor register or a word of the
 * array, from the first instruction that writes it to the last one that reads it. What overlaps never shares a place ({@link #allocate}).
 * Result: 1 at the end, 0 for a question (its number is in place 0), 2 if there is no more room for next states.
 */
final class Mach {
  private static final int RAX = 0, RCX = 1, RDX = 2, RSI = 6, RDI = 7, OUT = 15;
  /** Registers for values: first those that a function may change, then those that it has to give back as they were. rax, rcx and rdx are for the
   *  work of one instruction, r15 has the word 0 of the array for next states. */
  private static final int[] POOL = {8, 9, 10, 11, 3, 5, 12, 13, 14}; private static final int FREE = 4;
  private byte[] b = new byte[4096]; int n;
  private final Map<Integer, Long> consts;
  /** For each register of the code: a processor register, or 16 and the place in the array, or -1. */
  private int[] place; private Clean life;
  /** Words of the first array that the code uses. */
  int slots;
  /** For each EMIT the registers that make up the state. */
  final List<int[]> states = new ArrayList<>();
  final List<V[]> shown = new ArrayList<>();
  /** Words of the array for next states that one of them takes: the number of its EMIT, and its registers. */
  int most;
  /** For each EMIT its fingerprint; null where that needs the state itself. */
  private Print[] prints;
  // The TRY around the present instruction, and the jumps to its end. Jumps to the end of all, and to the answer that there is no room.
  private Code.Ins around; private List<Integer> ends; private final List<Integer> exits = new ArrayList<>(), full = new ArrayList<>();

  Mach(Code c) { this(c, true); }
  Mach(Code c, boolean print) {
    consts = c.consts; life = Clean.life(c); allocate(c.inputs); boolean out = widest(c.all);
    List<Integer> saved = new ArrayList<>(); for (int i = FREE; i < POOL.length; i++) for (int p : place) if (p == POOL[i]) { saved.add(p); break; }
    if (out) saved.add(OUT);
    for (int r : saved) push(r);
    if (out) mem(0x8b, OUT, RSI, 0);
    list(c.all);
    if (out) mem(0x89, OUT, RSI, 0);
    number(RAX, 1); for (int j : exits) here(j);
    for (int i = saved.size() - 1; i >= 0; i--) pop(saved.get(i));
    put(0xc3);
    if (!full.isEmpty()) { for (int j : full) here(j); number(RAX, 2); for (int i = saved.size() - 1; i >= 0; i--) pop(saved.get(i)); put(0xc3); }
    life = null; if (!print) return;
    prints = new Print[shown.size()]; none = new boolean[prints.length];
  }
  private boolean[] none;
  /** Made when it is needed first. */
  Print print(int i) { Print p = prints[i]; if (p == null && !none[i]) try { p = prints[i] = new Print(shown.get(i)); } catch (Code.Ask x) { none[i] = true; } return p; }
  /** How long the longest next state is. Answers whether there is anything that writes to the second array. */
  private boolean widest(List<Code.Ins> l) {
    boolean r = false;
    for (Code.Ins i : l) {
      if (i.op == Code.EMIT) { int k = 1; for (V v : i.state) k += V2.registers(v, new ArrayList<>()).size(); most = Math.max(most, k); r = true; }
      if (i.op == Code.TRY) { most = Math.max(most, 2); r = true; }
      if (i.yes != null) r |= widest(i.yes); if (i.no != null) r |= widest(i.no);
    }
    return r;
  }

  /**
   * Gives each value a place. In the order of the text, those that are written first get a processor register as long as there is one; then the
   * value goes to the array that is needed longest. The words of the state stay where they are.
   */
  private void allocate(int inputs) {
    int n = life.from.length; place = new int[n]; Arrays.fill(place, -1); for (int r = 0; r < inputs && r < n; r++) place[r] = 16 + r;
    List<Integer> all = new ArrayList<>(); for (int r = inputs; r < n; r++) if (life.from[r] >= 0 && !consts.containsKey(r)) all.add(r);
    all.sort((x, y) -> life.from[x] != life.from[y] ? Integer.compare(life.from[x], life.from[y]) : Integer.compare(x, y));
    int[] holds = new int[POOL.length]; Arrays.fill(holds, -1);
    for (int r : all) {
      int k = -1, far = 0;
      for (int i = 0; i < holds.length; i++) { if (holds[i] >= 0 && life.to[holds[i]] < life.from[r]) holds[i] = -1; if (holds[i] < 0) { if (k < 0) k = i; } else if (holds[far] < 0 || life.to[holds[i]] > life.to[holds[far]]) far = i; }
      if (k < 0 && life.to[holds[far]] > life.to[r]) { place[holds[far]] = -2; k = far; }
      if (k < 0) place[r] = -2; else { holds[k] = r; place[r] = POOL[k]; }
    }
    // The others share the words of the array in the same way.
    PriorityQueue<int[]> busy = new PriorityQueue<>((x, y) -> x[0] != y[0] ? Integer.compare(x[0], y[0]) : Integer.compare(x[1], y[1])); PriorityQueue<Integer> free = new PriorityQueue<>(); slots = inputs;
    for (int r : all) if (place[r] == -2) {
      while (!busy.isEmpty() && busy.peek()[0] < life.from[r]) free.add(busy.poll()[1]);
      int p = free.isEmpty() ? slots++ : free.poll(); place[r] = 16 + p; busy.add(new int[] {life.to[r], p});
    }
  }

  // ---------------------------------------------------------------- bytes

  private void put(int... l) { if (n + l.length + 16 > b.length) b = Arrays.copyOf(b, b.length * 2); for (int x : l) b[n++] = (byte) x; }
  private void word(int x) { put(x, x >> 8, x >> 16, x >> 24); }
  private void push(int r) { if (r > 7) put(0x41); put(0x50 | r & 7); }
  private void pop(int r) { if (r > 7) put(0x41); put(0x58 | r & 7); }
  /** An instruction with 64 bits, a processor register and another one. */
  private void rr(int op, int r, int m) { put(0x48 | (r >> 3) << 2 | m >> 3); code(op); put(0xc0 | (r & 7) << 3 | m & 7); }
  private void code(int op) { if (op > 255) put(op >> 8); put(op); }
  /** The same with [base + disp], where the base is rdi or rsi. */
  private void mem(int op, int r, int base, int disp) { put(0x48 | (r >> 3) << 2); code(op); if (disp == (byte) disp) put(0x40 | (r & 7) << 3 | base, disp); else { put(0x80 | (r & 7) << 3 | base); word(disp); } }
  /** The same with [rsi + r15 * 8 + disp * 8]. */
  private void out(int op, int r, int disp) { disp *= 8; put(0x4a | (r >> 3) << 2, op); if (disp == (byte) disp) put(0x44 | (r & 7) << 3, 0xfe, disp); else { put(0x84 | (r & 7) << 3, 0xfe); word(disp); } }
  /** The same with the place of a value. */
  private void with(int op, int r, int v) { int p = place[v]; if (p < 0) throw new IllegalStateException("a value without a place"); if (p < 16) rr(op, r, p); else mem(op, r, RDI, (p - 16) * 8); }
  /** A number into a processor register. The flags stay as they are. */
  private void number(int r, long k) {
    if (k >= 0 && k <= 0xffffffffL) { if (r > 7) put(0x41); put(0xb8 | r & 7); word((int) k); return; }
    if (k == (int) k) { put(0x48 | r >> 3, 0xc7, 0xc0 | r & 7); word((int) k); return; }
    put(0x48 | r >> 3, 0xb8 | r & 7); word((int) k); word((int) (k >>> 32));
  }
  /** A value into a processor register. The flags stay as they are. */
  private void load(int r, int v) { Long k = consts.get(v); if (k != null) number(r, k); else if (place[v] != r) with(0x8b, r, v); }
  /** The processor register that an instruction writes its result to, and what brings it to its place. */
  private int target(int v) { int p = place[v]; if (p < 0) throw new IllegalStateException("a result without a place"); return p < 16 ? p : RAX; }
  private void save(int r, int v) { if (place[v] >= 16) mem(0x89, r, RDI, (place[v] - 16) * 8); else if (place[v] != r) rr(0x8b, place[v], r); }
  /** r = r op v, or the flags of r - v; `k` is the number of the operation: 0 +, 1 |, 4 &, 5 -, 6 ^, 7 compare. */
  private void alu(int k, int r, int v) {
    Long c = consts.get(v);
    if (c == null) { with(k << 3 | 3, r, v); return; }
    if (c == (byte) (long) c) { put(0x48 | r >> 3, 0x83, 0xc0 | k << 3 | r & 7, (int) (long) c); return; }
    if (c == (int) (long) c) { put(0x48 | r >> 3, 0x81, 0xc0 | k << 3 | r & 7); word((int) (long) c); return; }
    number(RCX, c); rr(k << 3 | 3, r, RCX);
  }
  private int jump(int op) { if (op == 0xe9) put(0xe9); else put(0x0f, op); word(0); return n; }
  private void here(int from) { int d = n - from; b[from - 4] = (byte) d; b[from - 3] = (byte) (d >> 8); b[from - 2] = (byte) (d >> 16); b[from - 1] = (byte) (d >> 24); }

  // ---------------------------------------------------------------- instructions

  /** The conditions of the processor: equal, less, true for anything but 0; one more is the opposite. */
  private static final int E = 4, NE = 5, L = 12, G = 15;
  /** Compares, and answers under which condition the EQ or LT is 1. */
  private int compare(Code.Ins i) {
    int a = i.a, b = i.b, c = i.op == Code.EQ ? E : L;
    if (consts.containsKey(a) && !consts.containsKey(b)) { int t = a; a = b; b = t; if (c == L) c = G; }
    int r = RAX; if (!consts.containsKey(a) && place[a] < 16) r = place[a]; else load(RAX, a);
    alu(7, r, b); return c;
  }
  /** Sets the flags by a value that is 0 or not. */
  private int test(int v) {
    if (consts.containsKey(v)) { load(RAX, v); rr(0x85, RAX, RAX); } else if (place[v] < 16) rr(0x85, place[v], place[v]); else { mem(0x83, 7, RDI, (place[v] - 16) * 8); put(0); }
    return NE;
  }
  /** Whether only one instruction reads a value. If that stands right behind a comparison, nothing is written between the two, so what it compares is
   *  still there, and the flags are enough. */
  private boolean once(int v) { return life.uses[v] == 1 && !consts.containsKey(v); }
  private static boolean asks(Code.Ins i, int v) { return (i.op == Code.IF || i.op == Code.PICK) && i.a == v; }
  private boolean not(Code.Ins i, int v) { Long k = consts.get(i.b), j = consts.get(i.a); return i.op == Code.XOR && (i.a == v && k != null && k == 1 || i.b == v && j != null && j == 1); }

  private void list(List<Code.Ins> l) {
    for (int j = 0; j < l.size(); j++) {
      Code.Ins i = l.get(j);
      if ((i.op == Code.EQ || i.op == Code.LT) && once(i.to) && j + 1 < l.size()) {
        Code.Ins x = l.get(j + 1);
        if (asks(x, i.to)) { after(x, compare(i)); j++; continue; }
        if (not(x, i.to) && once(x.to) && j + 2 < l.size()) { Code.Ins y = l.get(j + 2); if (asks(y, x.to)) { after(y, compare(i) ^ 1); j += 2; continue; } }
      }
      ins(i);
    }
  }
  /** An IF or PICK when the flags are there: it takes the first way under the condition `c`. */
  private void after(Code.Ins i, int c) {
    if (i.op == Code.PICK) {
      int d = target(i.to); load(d, i.c);
      if (consts.containsKey(i.b)) { number(RCX, consts.get(i.b)); rr(0x0f40 | c, d, RCX); } else with(0x0f40 | c, d, i.b);
      save(d, i.to); return;
    }
    int no = jump(0x80 | c ^ 1);
    if (i.yes != null) list(i.yes);
    if (i.no != null) { int end = jump(0xe9); here(no); list(i.no); here(end); } else here(no);
  }
  private void exit(int result) { number(RAX, result); exits.add(jump(0xe9)); }
  private void room() { mem(0x3b, OUT, RSI, 8); full.add(jump(0x80 | L ^ 1)); }
  private void ins(Code.Ins i) {
    switch (i.op) {
      case Code.CONST: return; // written where it is used
      case Code.ADD: case Code.SUB: case Code.AND: case Code.OR: case Code.XOR: {
        int k = i.op == Code.ADD ? 0 : i.op == Code.SUB ? 5 : i.op == Code.AND ? 4 : i.op == Code.OR ? 1 : 6, a = i.a, b = i.b, d = target(i.to);
        if (i.op != Code.SUB && consts.containsKey(a)) { int t = a; a = b; b = t; }
        load(d, a); alu(k, d, b); save(d, i.to); return;
      }
      case Code.MUL: {
        int a = i.a, b = i.b, d = target(i.to); if (consts.containsKey(a)) { int t = a; a = b; b = t; }
        load(d, a); if (consts.containsKey(b)) { number(RCX, consts.get(b)); rr(0x0faf, d, RCX); } else with(0x0faf, d, b); save(d, i.to); return;
      }
      case Code.EQ: case Code.LT: { int c = compare(i), d = target(i.to); put(0x0f, 0x90 | c, 0xc0); rr(0x0fb6, d, RAX); save(d, i.to); return; }
      case Code.SHL: case Code.SHR: {
        int d = target(i.to), k = i.op == Code.SHL ? 4 : 5; Long c = consts.get(i.b);
        if (c != null) { load(d, i.a); put(0x48 | d >> 3, 0xc1, 0xc0 | k << 3 | d & 7, (int) (c & 63)); } else { load(RCX, i.b); load(d, i.a); put(0x48 | d >> 3, 0xd3, 0xc0 | k << 3 | d & 7); }
        save(d, i.to); return;
      }
      case Code.COUNT: { int d = target(i.to); load(d, i.a); put(0xf3); rr(0x0fb8, d, d); save(d, i.to); return; }
      case Code.DIV: case Code.REM: load(RAX, i.a); load(RCX, i.b); put(0x48, 0x99, 0x48, 0xf7, 0xf9); save(i.op == Code.DIV ? RAX : RDX, i.to); return;
      case Code.PICK: case Code.IF: after(i, test(i.a)); return;
      case Code.MOVE: { int d = target((int) i.k); load(d, i.a); save(d, (int) i.k); return; }
      case Code.TRY: {
        // Its register keeps where the next state goes that comes first.
        save(OUT, i.to);
        Code.Ins outer = around; List<Integer> o = ends; around = i; ends = new ArrayList<>();
        list(i.yes); for (int j : ends) here(j);
        around = outer; ends = o; return;
      }
      case Code.ASK:
        if (around == null) { number(RAX, i.k); mem(0x89, RAX, RDI, 0); exit(0); return; }
        with(0x8b, OUT, around.to); room();
        number(RAX, -1 - around.k); out(0x89, RAX, 0); number(RAX, i.k); out(0x89, RAX, 1); put(0x49, 0x83, 0xc7, 2); ends.add(jump(0xe9)); return;
      case Code.RESULT: { int r = RAX; if (!consts.containsKey(i.a) && place[i.a] < 16) r = place[i.a]; else load(RAX, i.a); mem(0x89, r, RDI, 0); return; }
      case Code.EMIT: {
        List<Integer> r = new ArrayList<>(); for (V v : i.state) V2.registers(v, r);
        room(); number(RAX, states.size()); out(0x89, RAX, 0);
        for (int k = 0; k < r.size(); k++) { int v = r.get(k), x = RAX; if (!consts.containsKey(v) && place[v] < 16) x = place[v]; else load(RAX, v); out(0x89, x, k + 1); }
        put(0x49, 0x81, 0xc7); word(r.size() + 1);
        int[] p = new int[r.size()]; for (int k = 0; k < p.length; k++) p[k] = r.get(k);
        states.add(p); shown.add(i.state); return;
      }
      default: throw new IllegalStateException("instruction " + i.op);
    }
  }
  byte[] code() { return Arrays.copyOf(b, n); }
}
