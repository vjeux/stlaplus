package stla.spec;

import java.util.*;

/**
 * Machine code for x86-64 or ARM from {@link Code}. The registers have their names from x86-64, see {@link Asm} for those of ARM. Two arrays of numbers belong to it: rdi points at the first element of the one that has the words
 * of the state from place 1 on, and room for the values that find no processor register; rsi points at the one for the next states. Its word 0
 * says where the next one goes, and word 1 is the first place where there is no room for the longest any more.
 *
 * Each way through it goes forward in the text, but for loops ({@link Clean}). A value stays in one place, a processor register or a word of the
 * array, from the first instruction that writes it to the last one that reads it. What overlaps never shares a place ({@link #allocate}).
 * rdx points at the table with the answers to questions ({@link Terms}); the code only reads it.
 *
 * Result: 1 at the end, 0 where TLC has to do it (the number of the reason is in place 0), 2 if there is no more room for next states, 3 if an answer is not in the table: the question
 * stands in the first array ({@link Code#ask}). Then the code has put aside all that it has in processor registers, and where it was. When it is called again, it goes on from there.
 *
 * A function ({@link Function}) has a frame of its own in the first array, behind that of its caller, and rdi points at it as long as the function runs. The place where the caller goes on stands in the
 * frame, too. So nothing of a call is anywhere but in this array, and the code can also stop inside of calls when an answer is missing.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the program writes machine code for x86-64 itself.
 */
final class Mach extends Bytes {
  private static final int RAX = Asm.RAX, RCX = Asm.RCX, RDX = Asm.RDX, RSI = Asm.RSI, RDI = Asm.RDI, TABLE = ARM ? 27 : 14, OUT = ARM ? 28 : 15, T = Arm.T;
  /** Registers for values: first those that a function may change, then those that it has to give back as they were. rax, rcx and rdx are for the
   *  work of one instruction, r15 has the word 0 of the array for next states. ARM has more of them: there x27 is in the place of r14, x28 in that of r15. */
  private static final int[] POOL = ARM ? new int[] {4, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 19, 20, 21, 22, 23, 24, 25, 26} : new int[] {8, 9, 10, 11, 3, 5, 12, 13, 14}; private static final int FREE = ARM ? 11 : 4;
  /** Smaller numbers of a place are registers, the others begin with word 0 of the array. */
  private static final int WORDS = 32;
  /** How many of them there are: r14 has the address of the table where the code asks questions. */
  private int pool = POOL.length; private boolean looks, calls;
  private Code.Consts consts;
  /** For each register of the code: a processor register, or WORDS and the place in the array, or -1. */
  private int[] place; private Clean life;
  /** The code itself, and each function that it calls. `frame`: the words that it has in the array; from `hold` on, there is room for the place where it goes on and for the processor registers that it uses. */
  private static final class Part { final Code code; final Function f; Clean life; int[] place; int frame, hold, start, reload; final List<Integer> held = new ArrayList<>(); final List<int[]> misses = new ArrayList<>(); final List<Stub> stubs = new ArrayList<>(); /** The last ones that belong together, by what they answer. */ final Map<Long, Stub> last = new HashMap<>(); Part(Code c, Function f) { code = c; this.f = f; } }
  private final List<Part> parts = new ArrayList<>(); private Part part; /** Calls whose target is not known yet: the place behind the jump, and the part. */ private final List<int[]> jumps = new ArrayList<>();
  private void parts(Code.Text l) { if (l != null) for (Code.Ins i = l.first; i != null; i = i.next) { if (i.op == Code.CALL) { boolean there = false; for (Part x : parts) there |= x.f == i.f; if (!there) { parts.add(new Part(i.f.code, i.f)); parts(i.f.code.all); } } parts(i.yes); parts(i.no); } }
  /** Words of the first array that the code uses; and where a question stands that has no answer yet, three words. */
  int slots, ask;
  /** For each EMIT, by its number, the registers that make up the state; null if it is not written, because nothing ever reaches it. */
  final List<int[]> states = new ArrayList<>();
  final List<V[]> shown = new ArrayList<>();
  /** Words of the array for next states that one of them takes: the number of its EMIT, and its registers. */
  int most;
  /** For each EMIT its fingerprint; null where that needs the state itself. */
  private Print[] prints;
  /** The TRY around the present instruction; and the jumps to the answer that there is no room. */
  private Try around; private final List<Integer> full = new ArrayList<>();
  private static final class Try { final Code.Ins of; int end; Try(Code.Ins i) { of = i; } }
  /**
   * What the code does where it asks, once for each reason and each TRY, and where that is jumped to from. All of them stand behind the code, so the usual way has no jumps over them.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `stub` and `place_stubs`, from src/code.blood.
   */
  private static final class Stub { final Try around; final long why; final List<Integer> from = new ArrayList<>(); Stub(Try t, long k) { around = t; why = k; } }
  private List<Integer> stub(Code.Ins ask) { long why = part.f == null ? ask.k : 0; Try t = part.f == null ? around : null; if (part.stubs.isEmpty() || part.stubs.get(part.stubs.size() - 1).around != t) part.last.clear(); Stub s = part.last.get(why); if (s == null) { s = new Stub(t, why); part.stubs.add(s); part.last.put(why, s); } return s.from; }
  /** The stubs of a part. `close`: the end of the code, with the answer in rax. */
  private void stubs(Part x, int close) {
    part = x; consts = x.code.consts; place = x.place; life = x.life; if (x.f != null) { for (Stub s : x.stubs) for (int k : s.from) here(k); if (!x.stubs.isEmpty()) leave(0); return; }
    // The ones of a TRY stand side by side, but for those in front of another one inside of it.
    List<Stub> l = new ArrayList<>(); Set<Try> done = Collections.newSetFromMap(new IdentityHashMap<>()); for (Stub s : x.stubs) if (s.around == null) l.add(s); else if (done.add(s.around)) for (Stub y : x.stubs) if (y.around == s.around) l.add(y);
    for (int i = 0; i < l.size(); i++) {
      Stub s = l.get(i); for (int k : s.from) here(k); number(RAX, s.why); if (s.around == null) { write(RAX, RDI, 0); number(RAX, 0); back(close); continue; }
      List<Integer> same = new ArrayList<>(); while (i + 1 < l.size() && l.get(i + 1).around == s.around) { same.add(jump(0xe9)); Stub y = l.get(++i); for (int k : y.from) here(k); number(RAX, y.why); } for (int k : same) here(k);
      load(OUT, s.around.of.to); room(); outs(); out(RAX, 1); number(RAX, -1 - s.around.of.k); if (s.around.of.member > 0) { load(RCX, s.around.of.member); if (ARM) { arm.timesNumber(RCX, RCX, s.around.of.each); arm.op(5, RAX, RAX, RCX); } else { put(0x48, 0x69, 0xc9); word(s.around.of.each); rr(0x2b, RAX, RCX); } } out(RAX, 0); if (ARM) arm.opNumber(0, OUT, OUT, 2); else put(0x49, 0x83, 0xc7, 2); back(s.around.end);
    }
  }

  Mach(Code c) { this(c, true); }
  /** For tests: gets each piece of code, see `tests/spec/Same.java`. Then nothing in the compiler goes by how long something takes. */
  static java.util.function.Consumer<Code> seen;
  Mach(Code c, boolean print) { this(c, print, false, false); }
  /** Whether the code gets, in rcx and r8, how far the hash of a next state has to be shifted and where the table of states begins: then it tells the processor about each place there at once. Where these two stand in the array. */
  private final boolean fetch; private int fetched;
  /** Whether the code only says that an answer is missing. It does not say which one, and it always begins at its start: somebody else asks all that it asks. */
  private final boolean once;
  Mach(Code c, boolean print, boolean fetch, boolean once) { this(c, print, fetch, once, false); }
  /** Whether the code can go on after somebody has emptied a full array of next states, see `drained`. Then it says 2, and the first word of the array has the place behind the last one. */
  private final boolean drains;
  Mach(Code c, boolean print, boolean fetch, boolean once, boolean drains) {
    this.fetch = fetch; this.once = once; this.drains = drains; c.once(); if (seen != null) seen.accept(c);
    try { make(c, print); } catch (Arm.Far e) { again(); make(c, print); }
  }
  /** On ARM, a jump under a condition only reaches 1 MB. If that isn't enough, all is written once more with jumps that take two instructions. */
  private void again() { arm.far = true; n = slots = ask = most = fetched = 0; pool = POOL.length; looks = calls = false; around = null; parts.clear(); jumps.clear(); states.clear(); shown.clear(); full.clear(); emptied.clear(); reloads.clear(); tables.clear(); }
  private void make(Code c, boolean print) {
    for (int k = 0; k < c.emits; k++) { states.add(null); shown.add(null); }
    parts.add(new Part(c, null)); parts(c.all); calls = parts.size() > 1; for (Part x : parts) looks |= looks(x.code.all); if (looks && !ARM) pool--;
    int deep = 0; boolean out = widest(c.all); List<Integer> saved = new ArrayList<>();
    for (Part x : parts) {
      consts = x.code.consts; life = x.life = Clean.life(x.code); allocate(x.code.inputs); x.place = place; x.frame = slots; if (x.f == null && fetch) { fetched = x.frame; x.frame += 2; }
      for (int k = 0; k < pool; k++) for (int p : place) if (p == POOL[k]) { x.held.add(p); break; } if (out && x.f == null) x.held.add(OUT);
      if (looks || calls || drains) { x.hold = x.frame; x.frame += x.held.size() + 1; } if (x.f == null && looks) { ask = x.frame; x.frame += 3; } if (x.f == null && calls) x.frame += 2; else deep = Math.max(deep, x.frame);
    }
    for (int k = FREE; k < POOL.length; k++) for (Part x : parts) if (x.held.contains(POOL[k])) { saved.add(POOL[k]); break; }
    if (looks) saved.add(TABLE); if (out) saved.add(OUT);
    Part top = parts.get(0); slots = top.frame; int where = calls ? top.frame - 2 : top.hold; if (calls) slots += Function.DEEP * deep; if (once) c.hold = c.ask = 0; else if (looks || drains) { c.hold = where; c.ask = ask; } c.slots = Math.max(c.regs, slots);
    begin(saved);
    if (out) read(OUT, RSI, 0);
    if (looks) copy(TABLE, RDX); if (fetch) { write(RCX, RDI, fetched * 8); write(Asm.R8, RDI, (fetched + 1) * 8); }
    int again = 0; if ((looks || drains) && !once) { read(RAX, RDI, where * 8); full(RAX); again = jump(0x80 | NE); }
    write(top);
    if (out) write(OUT, RSI, 0);
    number(RAX, 1); int close = n; end(saved, calls); stubs(top, close);
    if (!full.isEmpty()) { for (int k : full) here(k); number(RAX, 2); end(saved, calls); }
    if (!emptied.isEmpty()) drained(top, where, saved);
    for (Part x : parts) if (x.f != null) { x.start = n; write(x); stubs(x, 0); }
    for (int[] x : jumps) aim(x[0], parts.get(x[1]).start);
    for (Part x : parts) if (!x.misses.isEmpty()) missing(x, where, saved);
    if ((looks || drains) && !once) {
      // An answer was missing. rax has the place where the code goes on, from its start. Inside of calls, rdi points at the frame of the function that has asked: its distance from the first frame stands there, with the place that brings back its registers.
      for (Part x : parts) if (calls && (!x.misses.isEmpty() || x == top && !emptied.isEmpty())) { x.reload = n; reload(x); read(RAX, RDI, x.hold * 8); at(RAX); }
      for (Object[] r : reloads) { int at = ((Part) r[1]).reload; if (at == 0) throw new IllegalStateException("nobody brings the registers back"); fill((Integer) r[0], at); } // 0 is the start: all would begin again
      here(again); if (ARM) write(Arm.ZERO, RDI, where * 8); else { put(0x31, 0xc9); write(RCX, RDI, where * 8); } if (calls) { if (ARM) { arm.load(T, RDI, (where + 1) * 8); arm.op(0, RDI, RDI, T); } else mem(0x03, RDI, RDI, (where + 1) * 8); } else reload(top); at(RAX);
    }
    tables(); part = null; consts = c.consts; place = top.place;
    life = null; if (!print) return;
    prints = new Print[shown.size()]; none = new boolean[prints.length];
  }
private void write(Part x) { part = x; consts = x.code.consts; place = x.place; life = x.life; list(x.code.all); }
/** The registers that the caller wants back go onto the stack, and in front of them the address of the first frame, if there are others. */
private void begin(List<Integer> saved) { if (ARM) { int[] l = stack(saved); if (l.length > 0) arm.push(l); return; } for (int r : saved) push(r); if (calls) push(RDI); }
private int[] stack(List<Integer> saved) { int[] l = new int[saved.size() + (calls ? 1 : 0)]; int k = 0; if (calls) l[k++] = RDI; for (int r : saved) l[k++] = r; return l; }
/** r = the address of the first frame. */
private void first(int r) { if (ARM) arm.load(r, Arm.SP, 0); else put(0x48, 0x8b, 0x04 | r << 3, 0x24); }
private void end(List<Integer> saved, boolean calls) { if (ARM) { int[] l = stack(saved); if (l.length > 0) arm.pop(l); arm.move(0, RAX); arm.back(); return; } if (calls) pop(RCX); for (int i = saved.size() - 1; i >= 0; i--) pop(saved.get(i)); put(0xc3); }
/** All that a part has in processor registers goes into its frame, and the place where it goes on; and back. */
private void put(Part x) { write(RAX, RDI, x.hold * 8); for (int i = 0; i < x.held.size(); i++) write(x.held.get(i), RDI, (x.hold + 1 + i) * 8); }
private void reload(Part x) { for (int i = 0; i < x.held.size(); i++) read(x.held.get(i), RDI, (x.hold + 1 + i) * 8); }
/** The address of the first byte of all. */
private void start(int r) { if (ARM) arm.address(r, 0); else { put(0x48 | (r >> 3) << 2, 0x8d, 0x05 | (r & 7) << 3); word(-(n + 4)); } }
/** Goes on at a place that is counted from the start of all. */
private void at(int r) { start(RCX); if (ARM) { arm.op(0, r, r, RCX); arm.go(r); return; } rr(0x03, r, RCX); put(0xff, 0xe0 | r); }
private boolean[] none;
private static boolean looks(Code.Text l) { if (l != null) for (Code.Ins i = l.first; i != null; i = i.next) if (i.op == Code.LOOK || i.op == Code.READ || i.op == Code.FIELD || looks(i.yes) || looks(i.no)) return true; return false; }
  /** Made when it is needed first. */
  Print print(int i) { Print p = prints[i]; if (p == null && !none[i]) try { p = prints[i] = new Print(shown.get(i)); } catch (Code.Ask x) { none[i] = true; } return p; }
  /** How long the longest next state is. Answers whether there is anything that writes to the second array. */
  private boolean widest(Code.Text l) {
    boolean r = false;
    for (Code.Ins i = l.first; i != null; i = i.next) {
      if (i.op == Code.EMIT) { int k = 1 + i.words().length; most = Math.max(most, k); r = true; }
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
    int n = life.from.length; place = new int[n]; Arrays.fill(place, -1); for (int r = 0; r < inputs && r < n; r++) place[r] = WORDS + r;
    List<Integer> all = new ArrayList<>(); for (int r = inputs; r < n; r++) if (life.from[r] >= 0 && !consts.containsKey(r)) all.add(r);
    all.sort((x, y) -> life.from[x] != life.from[y] ? Integer.compare(life.from[x], life.from[y]) : Integer.compare(x, y));
    int[] holds = new int[pool]; Arrays.fill(holds, -1);
    for (int r : all) {
      // The result of an instruction can take the register of the operand that it begins with, if this was the last one that reads it.
      int k = -1, far = 0, a = life.like[r]; if (a >= 0 && a != r && life.to[a] == life.from[r] && !consts.containsKey(a)) for (int i = 0; i < holds.length; i++) if (holds[i] == a) k = i;
      if (k >= 0) { holds[k] = r; place[r] = POOL[k]; continue; }
      for (int i = 0; i < holds.length; i++) { if (holds[i] >= 0 && life.to[holds[i]] < life.from[r]) holds[i] = -1; if (holds[i] < 0) { if (k < 0) k = i; } else if (holds[far] < 0 || life.to[holds[i]] > life.to[holds[far]]) far = i; }
      if (k < 0 && life.to[holds[far]] > life.to[r]) { place[holds[far]] = -2; k = far; }
      if (k < 0) place[r] = -2; else { holds[k] = r; place[r] = POOL[k]; }
    }
    // The others share the words of the array in the same way.
    PriorityQueue<int[]> busy = new PriorityQueue<>((x, y) -> x[0] != y[0] ? Integer.compare(x[0], y[0]) : Integer.compare(x[1], y[1])); PriorityQueue<Integer> free = new PriorityQueue<>(); slots = inputs;
    for (int r : all) if (place[r] == -2) {
      while (!busy.isEmpty() && busy.peek()[0] < life.from[r]) free.add(busy.poll()[1]);
      int p = free.isEmpty() ? slots++ : free.poll(); place[r] = WORDS + p; busy.add(new int[] {life.to[r], p});
    }
  }

  // ---------------------------------------------------------------- bytes

  private void read(int r, int base, int disp) { if (ARM) arm.load(r, base, disp); else mem(0x8b, r, base, disp); }
  private void write(int r, int base, int disp) { if (ARM) arm.store(r, base, disp); else mem(0x89, r, base, disp); }
  private void copy(int r, int m) { if (ARM) arm.move(r, m); else rr(0x8b, r, m); }
  /** Compares on ARM: `tested` is the register that a jump looks at itself, because it only matters whether that is 0; else -1. */
  private int tested = -1; private void compare(int x, int y) { arm.compare(x, y); tested = -1; } private void compareNumber(int x, long k) { arm.compareNumber(x, k); tested = -1; }
  /** Whether a register is 0. */
  private void full(int r) { if (ARM) tested = r; else rr(0x85, r, r); }
  /** The register that has a value on ARM; if none has it, it goes into this one. */
  private int in(int v, int r) { Long k = consts.get(v); if (k != null) { arm.number(r, k); return r; } int p = place[v]; if (p < 0) throw new IllegalStateException("a value without a place"); if (p < WORDS) return p; read(r, RDI, (p - WORDS) * 8); return r; }
  /** The same for one that is only written somewhere, or chosen: 0 has a register of its own. */
  private int any(int v, int r) { if (!ARM) { if (!consts.containsKey(v) && place[v] < WORDS) return place[v]; load(r, v); return r; } Long k = consts.get(v); return k != null && k == 0 ? Arm.ZERO : in(v, r); }
  /** On ARM: a number that is known later, from 0 to 2^31. */
  private void later(int r) { arm.ins(0xD2800000 | r); arm.ins(0xF2A00000 | r); }
  private void fill(int at, int k) { if (!ARM) { write(at + 4, k); return; } write(at - 4, read(at - 4) | (k & 0xffff) << 5); write(at, read(at) | (k >> 16) << 5); }
  private void push(int r) { if (r > 7) put(0x41); put(0x50 | r & 7); }
  private void pop(int r) { if (r > 7) put(0x41); put(0x58 | r & 7); }
  /** An instruction with 64 bits, a processor register and another one. */
  private void rr(int op, int r, int m) { put(0x48 | (r >> 3) << 2 | m >> 3); code(op); put(0xc0 | (r & 7) << 3 | m & 7); }
  private void code(int op) { if (op > 255) put(op >> 8); put(op); }
  /** The same with [base + disp], where the base is rdi or rsi. */
  private void mem(int op, int r, int base, int disp) { put(0x48 | (r >> 3) << 2); code(op); if (disp == (byte) disp) put(0x40 | (r & 7) << 3 | base, disp); else { put(0x80 | (r & 7) << 3 | base); word(disp); } }
  /** Writes to [rsi + r15 * 8 + disp * 8]. On ARM, `outs` has put the first part of that into x2 before. */
  private void outs() { if (ARM) arm.op(0, false, RDX, RSI, OUT, 3); }
  private void out(int r, int disp) { int op = 0x89; disp *= 8; if (ARM) { arm.store(r, RDX, disp); return; } put(0x4a | (r >> 3) << 2, op); if (disp == (byte) disp) put(0x44 | (r & 7) << 3, 0xfe, disp); else { put(0x84 | (r & 7) << 3, 0xfe); word(disp); } }
  /** The same with the place of a value. */
  private void with(int op, int r, int v) { int p = place[v]; if (p < 0) throw new IllegalStateException("a value without a place"); if (p < WORDS) rr(op, r, p); else mem(op, r, RDI, (p - WORDS) * 8); }
  /** A number into a processor register. The flags stay as they are. */
  private void number(int r, long k) {
    if (ARM) { arm.number(r, k); return; }
    if (k >= 0 && k <= 0xffffffffL) { if (r > 7) put(0x41); put(0xb8 | r & 7); word((int) k); return; }
    if (k == (int) k) { put(0x48 | r >> 3, 0xc7, 0xc0 | r & 7); word((int) k); return; }
    put(0x48 | r >> 3, 0xb8 | r & 7); word((int) k); word((int) (k >>> 32));
  }
  /** A value into a processor register. The flags stay as they are. */
  private void load(int r, int v) { if (ARM) { arm.move(r, in(v, r)); return; } Long k = consts.get(v); if (k != null) number(r, k); else if (place[v] != r) with(0x8b, r, v); }
  /** The processor register that an instruction writes its result to, and what brings it to its place. */
  private int target(int v) { int p = place[v]; if (p < 0) throw new IllegalStateException("a result without a place"); return p < WORDS ? p : RAX; }
  private void save(int r, int v) { if (place[v] >= WORDS) write(r, RDI, (place[v] - WORDS) * 8); else if (place[v] != r) copy(place[v], r); }
  /** r = r op v, or the flags of r - v; `k` is the number of the operation: 0 +, 1 |, 4 &, 5 -, 6 ^, 7 compare. */
  private void alu(int k, int r, int v) {
    Long c = consts.get(v); if (ARM) { if (k != 7) throw new IllegalStateException("operation " + k); if (c != null) compareNumber(r, c); else compare(r, in(v, RCX)); return; }
    if (c == null) { with(k << 3 | 3, r, v); return; }
    if (c == (byte) (long) c) { put(0x48 | r >> 3, 0x83, 0xc0 | k << 3 | r & 7, (int) (long) c); return; }
    if (c == (int) (long) c) { put(0x48 | r >> 3, 0x81, 0xc0 | k << 3 | r & 7); word((int) (long) c); return; }
    number(RCX, c); rr(k << 3 | 3, r, RCX);
  }
  /** Compares with the place of a value or with a number. */
  private void with3b(int r, int v) { alu(7, r, v); }
  private void back(int to) { if (ARM) { arm.jump(); aim(n, to); } else { put(0xe9); word(to - n - 4); } }
  /** The same with [r14 + base * 8 + disp], where the base is rcx. */
  private void table(int op, int r, int disp) { put(0x49 | (r >> 3) << 2, op, 0x44 | (r & 7) << 3, 0xce, disp); }
  /**
   * Looks for the answer: first at the place that the hash says, then at those behind it, until there is an empty one. It is the same hash as `Terms.hash`. rcx has the place in words.
   */
  private void look(Code.Ins i) {
    int start = n; if (ARM) { look(i, start); return; }
    // rax = (a ^ k * C) * MIX
    load(RAX, i.a); number(RCX, i.k * 0xff51afd7ed558ccdL); rr(0x33, RAX, RCX); number(RCX, Terms.MIX); rr(0x0faf, RAX, RCX);
    // rax = (rax ^ rax >>> 32 ^ b) * MIX
    rr(0x8b, RDX, RAX); put(0x48, 0xc1, 0xea, 32); rr(0x33, RAX, RDX); load(RDX, i.b); rr(0x33, RAX, RDX); rr(0x0faf, RAX, RCX);
    rr(0x8b, RCX, RAX); put(0x48, 0xc1, 0xe9, 32); rr(0x33, RCX, RAX);
    int again = n; put(0x49, 0x23, 0x0e); // and rcx, [r14]
    put(0x48, 0xc1, 0xe1, 2); // shl rcx, 2
    // cmp qword [r14 + rcx * 8 + 48], k. This word comes first, because it is the last one that `Terms.ask` writes: another worker can fill this place just now, and its other words only count when this one is there.
    if (i.k == (byte) i.k) put(0x49, 0x83, 0x7c, 0xce, 48, (int) i.k); else { put(0x49, 0x81, 0x7c, 0xce, 48); word((int) i.k); }
    int other = jump(0x80 | NE);
    load(RAX, i.a); table(0x3b, RAX, 32); int other2 = jump(0x80 | NE);
    load(RAX, i.b); table(0x3b, RAX, 40); int other3 = jump(0x80 | NE);
    // Another place, or none, is for the end of the code.
    part.misses.add(new int[] {other, other2, other3, again, start, i.a, i.b, (int) i.k});
    int d = target(i.to); table(0x8b, d, 56); save(d, i.to);
  }
  /**
   * The same for ARM. x3 has the place in entries, x2 the address of the third word of the entry. That is the last one that `Terms.ask` writes, and it does so with a release (`Machine.answer`). It is read with an acquire here, before the others: if another worker has just filled this place, the number of the question is only there if
   * all other words of the entry are, and also the cells of the value that the answer stands for.
   */
  private void look(Code.Ins i, int start) {
    arm.opNumber(6, RAX, in(i.a, RAX), i.k * 0xff51afd7ed558ccdL); arm.number(RCX, Terms.MIX); arm.times(RAX, RAX, RCX);
    arm.fold(RAX, RAX, RAX, 32); arm.op(6, RAX, RAX, in(i.b, RDX)); arm.times(RAX, RAX, RCX); arm.fold(RCX, RAX, RAX, 32);
    int again = n; arm.load(T, TABLE, 0); arm.op(4, RCX, RCX, T); arm.op(0, false, RDX, TABLE, RCX, 5); arm.plus(RDX, RDX, 48); arm.acquire(T, RDX);
    if (i.k < 4096) compareNumber(T, i.k); else { arm.number(RAX, i.k); compare(T, RAX); } int other = jump(0x80 | NE);
    int a = in(i.a, RAX); arm.load(T, RDX, -16); compare(T, a); int other2 = jump(0x80 | NE);
    int b = in(i.b, RAX); arm.load(T, RDX, -8); compare(T, b); int other3 = jump(0x80 | NE);
    part.misses.add(new int[] {other, other2, other3, again, start, i.a, i.b, (int) i.k}); int d = target(i.to); arm.load(d, RDX, 8); save(d, i.to);
  }
  /**
   * What the questions of a part need where the answer does not stand at the first place: the next place, or, where that is empty, the end of this run. The question goes into the first frame, and the place where the code goes on, counted from its start.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: what is seldom needed stands behind the code, from src/code.blood.
   */
  private void missing(Part x, int where, List<Integer> saved) {
    part = x; consts = x.code.consts; place = x.place; life = x.life; List<Integer> ends = new ArrayList<>();
    for (int[] m : x.misses) {
      here(m[0]); if (ARM) full(T); else put(0x49, 0x83, 0x7c, 0xce, 48, 0); int none = jump(0x80 | E); // cmp qword [r14 + rcx * 8 + 48], 0
      here(m[1]); here(m[2]); if (ARM) arm.opNumber(0, RCX, RCX, 1); else put(0x48, 0xc1, 0xe9, 2, 0x48, 0xff, 0xc1); back(m[3]); here(none); // shr rcx, 2; inc rcx
      if (!once) {
        int top = RDI; if (calls) { top = RCX; first(RCX); }
        load(RAX, m[5]); write(RAX, top, ask * 8); load(RAX, m[6]); write(RAX, top, (ask + 1) * 8); number(RAX, m[7]); write(RAX, top, (ask + 2) * 8); number(RAX, m[4]);
      }
      ends.add(jump(0xe9));
    }
    for (int k : ends) here(k); if (once) { number(RAX, 3); end(saved, calls); return; }
    pause(x, where, saved, 3);
  }
  /** The end of the code for now: it goes on at the place in rax. */
  private void pause(Part x, int where, List<Integer> saved, int says) {
    put(x); if (calls) { copy(RCX, RDI); first(RDI); if (ARM) arm.op(5, RCX, RCX, RDI); else rr(0x2b, RCX, RDI); write(RCX, RDI, (where + 1) * 8); if (ARM) { later(RAX); reloads.add(new Object[] {n, x}); } else { reloads.add(new Object[] {n + 3, x}); put(0x48, 0xc7, 0xc0); word(0); } write(RAX, RDI, where * 8); } // mov rax, the place that brings back the registers
    number(RAX, says); end(saved, calls);
  }
  /**
   * Where there is no more room for a next state: somebody else takes all that are there, and then the code goes on.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `drain_when_full`, from src/drive.blood.
   */
  private void drained(Part x, int where, List<Integer> saved) {
    part = x; consts = x.code.consts; place = x.place; life = x.life; List<Integer> ends = new ArrayList<>();
    for (int[] m : emptied) { int on = n; read(OUT, RSI, 0); back(m[1]); here(m[0]); number(RAX, on); ends.add(jump(0xe9)); }
    for (int k : ends) here(k); write(OUT, RSI, 0); pause(x, where, saved, 2);
  }
  private final List<int[]> emptied = new ArrayList<>();
  /** Where the number of such a place goes, which is written later. */
  private final List<Object[]> reloads = new ArrayList<>();
  private int jump(int op) { if (ARM) { int c = op & 15; if (op == 0xe9) arm.jump(); else if (tested < 0) arm.jump(c); else if (c == E || c == NE) arm.jump(c == E, tested); else throw new IllegalStateException("only whether it is 0"); return n; } if (op == 0xe9) put(0xe9); else put(0x0f, op); word(0); return n; }
  private void here(int from) { flags = -1; aim(from, n); }

  // ---------------------------------------------------------------- instructions

  /** The conditions of the processor: equal, less, true for anything but 0; one more is the opposite. */
  private static final int E = 4, NE = 5, L = 12, G = 15;
  /** Compares, and answers under which condition the EQ or LT is 1. */
  private int compare(Code.Ins i) {
    int a = i.a, b = i.b, c = i.op == Code.EQ ? E : L; if (i.op == Code.EQ && (zero(b) && flags(a) || zero(a) && flags(b))) return E;
    if (consts.containsKey(a) && !consts.containsKey(b)) { int t = a; a = b; b = t; if (c == L) c = G; }
    int r = RAX; if (ARM) { r = in(a, RAX); if (c == E && zero(b)) { full(r); return E; } } else if (!consts.containsKey(a) && place[a] < WORDS) r = place[a]; else load(RAX, a);
    alu(7, r, b); return c;
  }
  /** The register whose value the flags of the processor tell something about, 0 or not, and the place in the text up to which that is so. */
  private int flags = -1, told;
  private boolean flags(int v) { return flags == v && told == n; }
  private boolean zero(int v) { Long k = consts.get(v); return k != null && k == 0; }
  /** Sets the flags by a value that is 0 or not. */
  private int test(int v) {
    if (ARM) { full(in(v, RAX)); return NE; }
    if (flags(v)) return NE;
    if (consts.containsKey(v)) { load(RAX, v); rr(0x85, RAX, RAX); } else if (place[v] < WORDS) rr(0x85, place[v], place[v]); else { mem(0x83, 7, RDI, (place[v] - WORDS) * 8); put(0); }
    return NE;
  }
  /** Whether only one instruction reads a value. If that stands right behind a comparison, nothing is written between the two, so what it compares is
   *  still there, and the flags are enough. */
  private boolean once(int v) { return life.uses[v] == 1 && !consts.containsKey(v); }
  private static boolean asks(Code.Ins i, int v) { return (i.op == Code.IF || i.op == Code.PICK) && i.a == v; }
  private boolean not(Code.Ins i, int v) { Long k = consts.get(i.b), j = consts.get(i.a); return i.op == Code.XOR && (i.a == v && k != null && k == 1 || i.b == v && j != null && j == 1); }

  private void list(Code.Text l) {
    for (Code.Ins i = l.first; i != null; i = i.next) {
      if ((i.op == Code.EQ || i.op == Code.LT) && once(i.to) && i.next != null) {
        Code.Ins x = i.next;
        if (asks(x, i.to)) { after(x, compare(i)); i = x; continue; }
        if (not(x, i.to) && once(x.to) && x.next != null) { Code.Ins y = x.next; if (asks(y, x.to)) { after(y, compare(i) ^ 1); i = y; continue; } }
      }
      ins(i); if (i.op == Code.ASK) return; // nothing reaches what stands behind it
    }
  }
  /** An IF or PICK when the flags are there: it takes the first way under the condition `c`. */
  private void after(Code.Ins i, int c) {
    if (i.op == Code.PICK) {
      int d = target(i.to); if (ARM) { if (tested >= 0) compareNumber(tested, 0); int yes = any(i.b, RAX), no = any(i.c, RCX); arm.choose(c, d, yes, no); save(d, i.to); return; } load(d, i.c);
      if (consts.containsKey(i.b)) { number(RCX, consts.get(i.b)); rr(0x0f40 | c, d, RCX); } else with(0x0f40 | c, d, i.b);
      save(d, i.to); return;
    }
    Code.Ins a = only(i.yes), b = only(i.no); if (a != null) { stub(a).add(jump(0x80 | c)); if (i.no != null) list(i.no); return; } if (b != null) { stub(b).add(jump(0x80 | c ^ 1)); if (i.yes != null) list(i.yes); return; }
    int no = jump(0x80 | c ^ 1);
    if (i.yes != null) list(i.yes);
    if (i.no != null) { int end = jump(0xe9); here(no); list(i.no); here(end); } else here(no);
  }
  /** Where nothing is done but to ask: that. */
  private static Code.Ins only(Code.Text l) { return l != null && l.first != null && l.first.op == Code.ASK ? l.first : null; }
  private void room() { if (ARM) { arm.load(T, RSI, 8); compare(OUT, T); } else mem(0x3b, OUT, RSI, 8); int k = jump(0x80 | L ^ 1); if (drains) emptied.add(new int[] {k, n}); else full.add(k); }
  private void ins(Code.Ins i) {
    if (ARM && other(i)) return;
    switch (i.op) {
      case Code.CONST: if (!consts.containsKey(i.to)) { int d = target(i.to); number(d, i.k); save(d, i.to); } return; // else it is written where it is used
      case Code.ADD: case Code.SUB: case Code.AND: case Code.OR: case Code.XOR: {
        int k = i.op == Code.ADD ? 0 : i.op == Code.SUB ? 5 : i.op == Code.AND ? 4 : i.op == Code.OR ? 1 : 6, a = i.a, b = i.b, d = target(i.to);
        if (i.op != Code.SUB && consts.containsKey(a)) { int t = a; a = b; b = t; }
        load(d, a); alu(k, d, b); save(d, i.to); flags = i.to; told = n; return;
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
        if (place[i.to] >= 0) save(OUT, i.to);
        Try outer = around, t = around = new Try(i); list(i.yes); t.end = n; flags = -1; around = outer; return;
      }
      case Code.LOOK: look(i); return;
      case Code.READ: {
        // mov d, [rax + rcx * 8 + k * 8]
        form(i.a);
        if (!consts.containsKey(i.b)) with(0x03, RCX, i.b); int d = target(i.to), disp = (int) i.k * 8; put(0x48 | (d >> 3) << 2, 0x8b); if (disp == (byte) disp) put(0x44 | (d & 7) << 3, 0xc8, disp); else { put(0x84 | (d & 7) << 3, 0xc8); word(disp); } save(d, i.to); return;
      }
      case Code.FIELD: field(i); return;
      // lea rax, [rip + the table]; mov d, [rax + rcx * 8]
      case Code.AT: { load(RCX, i.a); put(0x48, 0x8d, 0x05); word(0); tables.add(new int[] {n, (int) i.k}); int d = target(i.to); put(0x48 | (d >> 3) << 2, 0x8b, 0x04 | (d & 7) << 3, 0xc8); save(d, i.to); return; }
      case Code.CALL: {
        int to = 0; while (parts.get(to).f != i.f) to++; int next = part.frame, late = 0; Function f = i.f;
        if (part.f == null) number(RAX, 1); else { mem(0x8b, RAX, RDI, 0); put(0x48, 0xff, 0xc0, 0x48, 0x3d); word(Function.DEEP); late = jump(0x80 | L ^ 1); } // inc rax; cmp rax, DEEP
        mem(0x89, RAX, RDI, next * 8); for (int k = 0; k < f.args; k++) { int v = i.in[k], r = RAX; if (!consts.containsKey(v) && place[v] < WORDS) r = place[v]; else load(RAX, v); mem(0x89, r, RDI, (next + Function.HEAD + k) * 8); }
        for (int k = 0; k < part.held.size(); k++) mem(0x89, part.held.get(k), RDI, (part.hold + 1 + k) * 8);
        put(0x48, 0x8d, 0x05); word(0); int back = n; mem(0x89, RAX, RDI, (next + 1) * 8); put(0x48, 0x81, 0xc7); word(next * 8); jumps.add(new int[] {jump(0xe9), to}); here(back); // lea rax, [where it goes on]; add rdi, the frame
        put(0x48, 0x81, 0xef); word(next * 8); reload(part);
        mem(0x8b, RAX, RDI, next * 8); if (late != 0) { int done = jump(0xe9); here(late); put(0x31, 0xc0); here(done); } save(RAX, i.to);
        for (int k = 0; k < f.results; k++) { int r = target(i.a + k); mem(0x8b, r, RDI, (next + Function.HEAD + f.args + k) * 8); save(r, i.a + k); } return;
      }
      case Code.RETURN: {
        for (int k = 0; k < i.in.length; k++) write(any(i.in[k], RAX), RDI, (i.a + k) * 8);
        leave(1); return;
      }
      case Code.LOOP: {
        // The number of rounds is looked at again before each of them: nothing in the loop writes it.
        put(0x31, 0xc0); save(RAX, i.to); int top = n; load(RAX, i.to); with3b(RAX, i.a); int end = jump(0x80 | L ^ 1);
        list(i.yes); int early = i.b > 0 ? jump(0x80 | test(i.b)) : 0;
        load(RAX, i.to); put(0x48, 0xff, 0xc0); save(RAX, i.to); back(top); here(end); if (early > 0) here(early); return;
      }
      case Code.ASK: stub(i).add(jump(0xe9)); return;
      case Code.RESULT: write(any(i.a, RAX), RDI, 0); return;
      case Code.EMIT: {
        int[] r = i.words();
        room(); if (i.member == 0) { put(0x4a, 0xc7, 0x04, 0xfe); word((int) i.k); } // mov qword [rsi + r15 * 8], the number
        else { load(RAX, i.member); put(0x48, 0xc1, 0xe0, 32); put(0x48, 0x0d); word((int) i.k); out(RAX, 0); } // shl rax, 32; or rax, the number
        for (int k = 0; k < r.length; k++) out(any(r[k], RAX), k + 1);
        if (fetch) { load(RAX, r[r.length - 1]); mem(0x8b, RCX, RDI, fetched * 8); put(0x48, 0xd3, 0xe8); mem(0x8b, RCX, RDI, (fetched + 1) * 8); put(0x0f, 0x18, 0x0c, 0xc1); } // shr rax, cl; prefetcht0 [rcx + rax * 8]
        put(0x49, 0x81, 0xc7); word(r.length + 1);
        if (states.set((int) i.k, r) != null) throw new IllegalStateException("two next states have the same number"); shown.set((int) i.k, i.state); return;
      }
      default: throw new IllegalStateException("instruction " + i.op);
    }
  }
  /** rcx = the place of a value, from the upper half of its word; rax = where all cells stand. */
  private void form(int v) {
    Long w = consts.get(v); if (ARM) { if (w != null) arm.number(RCX, Terms.form(w)); else arm.shr(RCX, in(v, RCX), 32); arm.load(RAX, TABLE, 8); return; }
    if (w != null) number(RCX, Terms.form(w)); else if (place[v] >= WORDS) { int m = (place[v] - WORDS) * 8 + 4; put(0x8b); if (m == (byte) m) put(0x4f, m); else { put(0x8f); word(m); } } else { load(RCX, v); put(0x48, 0xc1, 0xe9, 32); } // mov ecx, [rdi + m]; shr rcx, 32
    put(0x49, 0x8b, 0x46, 8); // mov rax, [r14 + 8]
  }
  /** Looks for a name among those of a record, from the last one on. rcx has the address of the record, rdx that of its domain, rax the number of the field. */
  private void field(Code.Ins i) {
    form(i.a); int top, none, next;
    if (ARM) {
      arm.op(0, false, RCX, RAX, RCX, 3); arm.load32(RDX, RCX, 20); arm.op(0, false, RDX, RAX, RDX, 3); arm.load32(RAX, RCX, 8); arm.number(T, i.k); tested = -1;
      top = n; arm.opNumber(5, true, RAX, RAX, 1); none = jump(0x80 | Asm.NEG); arm.place(RDX, RAX, 3); arm.load32(Arm.AT, Arm.AT, 16); arm.compare(Arm.AT, T); next = jump(0x80 | NE);
    } else {
      put(0x48, 0x8d, 0x0c, 0xc8, 0x8b, 0x51, 20, 0x48, 0x8d, 0x14, 0xd0, 0x8b, 0x41, 8); // lea rcx, [rax + rcx * 8]; mov edx, [rcx + 20]; lea rdx, [rax + rdx * 8]; mov eax, [rcx + 8]
      top = n; put(0x48, 0xff, 0xc8); none = jump(0x80 | Asm.NEG); put(0x81, 0x7c, 0xc2, 16); word((int) i.k); next = jump(0x80 | NE); // dec rax; cmp dword [rdx + rax * 8 + 16], k
    }
    aim(next, top); if (ARM) { arm.place(RCX, RAX, 3); arm.load(RAX, Arm.AT, 24); } else put(0x48, 0x8b, 0x44, 0xc1, 24); // mov rax, [rcx + rax * 8 + 24]
    int end = jump(0xe9); here(none); if (ARM) arm.number(RAX, 0); else put(0x31, 0xc0); here(end); save(RAX, i.to); // xor eax, eax
  }
  /** The instructions that are others on ARM. False if it is none of them. */
  private boolean other(Code.Ins i) {
    switch (i.op) {
      case Code.ADD: case Code.SUB: case Code.AND: case Code.OR: case Code.XOR: case Code.MUL: {
        int k = i.op == Code.ADD ? 0 : i.op == Code.SUB ? 5 : i.op == Code.AND ? 4 : i.op == Code.OR ? 1 : 6, a = i.a, b = i.b, d = target(i.to); if (i.op != Code.SUB && consts.containsKey(a)) { int t = a; a = b; b = t; }
        Long c = consts.get(b); int x = in(a, RAX); if (i.op == Code.MUL) { if (c != null) arm.timesNumber(d, x, c); else arm.times(d, x, in(b, RCX)); } else if (c != null) arm.opNumber(k, d, x, c); else arm.op(k, d, x, in(b, RCX)); save(d, i.to); return true;
      }
      case Code.EQ: case Code.LT: { int c = compare(i), d = target(i.to); if (tested >= 0) compareNumber(tested, 0); arm.truth(c, d); save(d, i.to); return true; }
      case Code.SHL: case Code.SHR: {
        int d = target(i.to), x = in(i.a, RAX); boolean left = i.op == Code.SHL; Long c = consts.get(i.b); if (c == null) arm.shift(left, d, x, in(i.b, RCX)); else if (left) arm.shl(d, x, (int) (c & 63)); else arm.shr(d, x, (int) (c & 63)); save(d, i.to); return true;
      }
      case Code.COUNT: { int d = target(i.to); arm.count(d, in(i.a, RAX)); save(d, i.to); return true; }
      // By 0, the result is 0 here and an end of the program on x86-64. The code never does that: it has looked before, see `Compiler.quotient`.
      case Code.DIV: case Code.REM: { int d = target(i.to), x = in(i.a, RAX), y = in(i.b, RCX); if (i.op == Code.DIV) arm.divide(d, x, y); else { arm.divide(T, x, y); arm.rest(d, x, T, y); } save(d, i.to); return true; }
      case Code.READ: { form(i.a); if (!consts.containsKey(i.b)) arm.op(0, RCX, RCX, in(i.b, RDX)); int d = target(i.to); arm.place(RAX, RCX, 3); arm.load(d, Arm.AT, (int) i.k * 8); save(d, i.to); return true; }
      case Code.FIELD: field(i); return true;
      case Code.AT: { int x = in(i.a, RCX), d = target(i.to); if (arm.far) { later(RAX); tables.add(new int[] {n, (int) i.k}); arm.address(T, 0); arm.op(0, RAX, RAX, T); } else { arm.address(RAX); tables.add(new int[] {n, (int) i.k}); } arm.load8(d, RAX, x); save(d, i.to); return true; }
      case Code.CALL: {
        int to = 0; while (parts.get(to).f != i.f) to++; int next = part.frame, late = 0; Function f = i.f;
        if (part.f == null) arm.number(RAX, 1); else { arm.load(RAX, RDI, 0); arm.opNumber(0, RAX, RAX, 1); compareNumber(RAX, Function.DEEP); late = jump(0x80 | L ^ 1); }
        write(RAX, RDI, next * 8); for (int k = 0; k < f.args; k++) write(any(i.in[k], RAX), RDI, (next + Function.HEAD + k) * 8); for (int k = 0; k < part.held.size(); k++) write(part.held.get(k), RDI, (part.hold + 1 + k) * 8);
        arm.address(RAX); int from = n; write(RAX, RDI, (next + 1) * 8); arm.plus(RDI, RDI, next * 8); jumps.add(new int[] {jump(0xe9), to}); aim(from, n); arm.plus(RDI, RDI, -next * 8); reload(part);
        read(RAX, RDI, next * 8); if (late != 0) { int done = jump(0xe9); here(late); arm.number(RAX, 0); here(done); } save(RAX, i.to);
        for (int k = 0; k < f.results; k++) { int r = target(i.a + k); read(r, RDI, (next + Function.HEAD + f.args + k) * 8); save(r, i.a + k); } return true;
      }
      case Code.LOOP: {
        arm.number(RAX, 0); save(RAX, i.to); int top = n; alu(7, in(i.to, RAX), i.a); int end = jump(0x80 | L ^ 1); list(i.yes); int early = i.b > 0 ? jump(0x80 | test(i.b)) : 0, r = in(i.to, RAX); arm.opNumber(0, r, r, 1); save(r, i.to); back(top); here(end); if (early > 0) here(early); return true;
      }
      case Code.EMIT: {
        int[] r = i.words(); room(); outs(); if (i.member == 0) { if (i.k != 0) arm.number(RAX, i.k); out(i.k == 0 ? Arm.ZERO : RAX, 0); } else { arm.shl(RAX, in(i.member, RAX), 32); arm.opNumber(1, RAX, RAX, i.k); out(RAX, 0); }
        // Two words at once, where they stand side by side and the distance fits into the instruction.
        int k = 0; for (; k + 1 < r.length && k < 62; k += 2) { int x = any(r[k], RAX), y = any(r[k + 1], RCX); arm.store2(x, y, RDX, (k + 1) * 8); } for (; k < r.length; k++) out(any(r[k], RAX), k + 1);
        if (fetch) { int x = in(r[r.length - 1], RAX); read(RCX, RDI, fetched * 8); arm.shift(false, RAX, x, RCX); read(RCX, RDI, (fetched + 1) * 8); arm.fetch8(RCX, RAX); } arm.opNumber(0, OUT, OUT, r.length + 1);
        if (states.set((int) i.k, r) != null) throw new IllegalStateException("two next states have the same number"); shown.set((int) i.k, i.state); return true;
      }
      default: return false;
    }
  }
  /** Back to the caller. */
  private void leave(int good) { number(RAX, good); write(RAX, RDI, 0); if (ARM) { arm.load(T, RDI, 8); arm.go(T); } else put(0xff, 0x67, 0x08); } // jmp [rdi + 8]
  /** Where the address of a table is needed, and which one. They stand behind the code, each of them once. */
  private final List<int[]> tables = new ArrayList<>();
  private void tables() {
    Map<Integer, Integer> at = new HashMap<>(); for (int[] x : tables) {
      Integer q = at.get(x[1]); if (q == null) { at.put(x[1], q = n); for (long k : Code.table(x[1])) { word((int) k); word((int) (k >>> 32)); } }
      if (ARM && arm.far) fill(x[0], q); else aim(x[0], q);
    }
  }
  byte[] code() { return Arrays.copyOf(b, n); }
}
