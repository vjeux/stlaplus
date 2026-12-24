package stla.spec;

import java.util.*;

/**
 * Machine code for x86-64 from {@link Code}. The words of the state and of the work are in one array of numbers: rdi points at its first
 * element, and rsi at an array for the next states. Each register of the code has a place in the first one. Inside of a piece without a
 * branch, the values that were made last also stand in processor registers.
 * Result: 1 at the end, 0 for a question (its number is in place 0), 2 if there is no more room for next states.
 */
final class Mach {
  static final int RAX = 0, RCX = 1, RDX = 2, RSI = 6, RDI = 7, R8 = 8;
  /** Registers that hold values. rax, rcx and rdx are for the work of one instruction. */
  static final int[] POOL = {8, 9, 10, 11};
  byte[] b = new byte[4096]; int n;
  final Map<Integer, Long> consts;
  /** What stands in each register of the pool: a register of the code, or -1. */
  final int[] in = {-1, -1, -1, -1}; int turn;
  /** For each EMIT the places that make up the state, and how many words that is. */
  final List<int[]> states = new ArrayList<>();
  final List<V[]> shown = new ArrayList<>();
  /** Words of the array for next states that one of them takes: the number of its EMIT, and its registers. */
  int most;
  /** For each EMIT its fingerprint; null where that needs the state itself. */
  Print[] prints;
  Mach(Code c) {
    consts = c.consts;
    widest(c.all);
    list(c.all);
    number(RAX, 1); end();
    prints = new Print[shown.size()];
    for (int i = 0; i < prints.length; i++) try { prints[i] = new Print(shown.get(i)); } catch (Code.Ask x) { prints[i] = null; }
  }
  private void widest(List<Code.Ins> l) { for (Code.Ins i : l) { if (i.op == Code.EMIT) { int k = 1; for (V v : i.state) k += V2.registers(v, new ArrayList<>()).size(); most = Math.max(most, k); } if (i.yes != null) widest(i.yes); if (i.no != null) widest(i.no); } }

  void put(int... l) { if (n + l.length + 8 > b.length) b = Arrays.copyOf(b, b.length * 2); for (int x : l) b[n++] = (byte) x; }
  void word(int x) { put(x, x >> 8, x >> 16, x >> 24); }
  static int rex(int r, int m) { return 0x48 | (r >> 3) << 2 | m >> 3; }
  /** op r, m on two registers. */
  void rr(int op, int r, int m) { put(rex(r, m), op, 0xc0 | (r & 7) << 3 | m & 7); }
  void rr2(int op, int r, int m) { put(rex(r, m), 0x0f, op, 0xc0 | (r & 7) << 3 | m & 7); }
  /** op r, [base + disp] with rdi or rsi as base. */
  void mem(int op, int r, int base, int disp) { put(rex(r, base), op, 0x80 | (r & 7) << 3 | base & 7); word(disp); }
  void number(int r, long k) {
    if (k == 0) { put(0x40 | (r >> 3) << 2 | r >> 3, 0x31, 0xc0 | (r & 7) << 3 | r & 7); return; }
    if (k == (int) k) { put(0x48 | r >> 3, 0xc7, 0xc0 | r & 7); word((int) k); return; }
    put(0x48 | r >> 3, 0xb8 | r & 7); word((int) k); word((int) (k >>> 32));
  }
  void load(int r, int v) {
    Long k = consts.get(v);
    if (k != null) { number(r, k); return; }
    for (int i = 0; i < in.length; i++) if (in[i] == v) { rr(0x89, POOL[i], r); return; }
    mem(0x8b, r, RDI, v * 8);
  }
  /** The value is in `r`; it is also kept in a register of the pool. */
  void store(int r, int v) { mem(0x89, r, RDI, v * 8); drop(v); int i = turn; turn = (turn + 1) % POOL.length; in[i] = v; rr(0x89, r, POOL[i]); }
  void drop(int v) { for (int i = 0; i < in.length; i++) if (in[i] == v) in[i] = -1; }
  void forget() { Arrays.fill(in, -1); }
  void end() { put(0xc3); }
  /** rax = whether the condition holds. */
  void flag(int cc) { put(0x0f, 0x90 | cc, 0xc0); put(0x0f, 0xb6, 0xc0); }
  int jump(int op) { if (op == 0xe9) put(0xe9); else put(0x0f, op); word(0); return n; }
  void here(int from) { int d = n - from; b[from - 4] = (byte) d; b[from - 3] = (byte) (d >> 8); b[from - 2] = (byte) (d >> 16); b[from - 1] = (byte) (d >> 24); }

  void list(List<Code.Ins> l) { for (Code.Ins i : l) ins(i); }
  void ins(Code.Ins i) {
    switch (i.op) {
      case Code.CONST: return; // written where it is used
      case Code.ADD: case Code.SUB: case Code.AND: case Code.OR: case Code.XOR: {
        int op = i.op == Code.ADD ? 0x01 : i.op == Code.SUB ? 0x29 : i.op == Code.AND ? 0x21 : i.op == Code.OR ? 0x09 : 0x31;
        load(RAX, i.a); load(RCX, i.b); rr(op, RCX, RAX); store(RAX, i.to); return;
      }
      case Code.MUL: load(RAX, i.a); load(RCX, i.b); rr2(0xaf, RAX, RCX); store(RAX, i.to); return;
      case Code.EQ: case Code.LT: load(RAX, i.a); load(RCX, i.b); rr(0x39, RCX, RAX); flag(i.op == Code.EQ ? 4 : 12); store(RAX, i.to); return;
      case Code.SHL: case Code.SHR: load(RAX, i.a); load(RCX, i.b); put(0x48, 0xd3, i.op == Code.SHL ? 0xe0 : 0xe8); store(RAX, i.to); return;
      case Code.COUNT: load(RAX, i.a); put(0xf3); rr2(0xb8, RAX, RAX); store(RAX, i.to); return;
      case Code.DIV: case Code.REM: load(RAX, i.a); load(RCX, i.b); put(0x48, 0x99, 0x48, 0xf7, 0xf9); store(i.op == Code.DIV ? RAX : RDX, i.to); return;
      case Code.PICK: load(RAX, i.c); load(RCX, i.b); load(RDX, i.a); rr(0x85, RDX, RDX); rr2(0x45, RAX, RCX); store(RAX, i.to); return;
      case Code.MOVE: load(RAX, i.a); store(RAX, (int) i.k); return;
      case Code.ASK: number(RAX, i.k); mem(0x89, RAX, RDI, 0); number(RAX, 0); end(); return;
      case Code.RESULT: load(RAX, i.a); mem(0x89, RAX, RDI, 0); return;
      case Code.EMIT: {
        List<Integer> r = new ArrayList<>();
        for (V v : i.state) V2.registers(v, r);
        // [rsi + 0] is where the next one goes, in words from rsi; [rsi + 8] the first place where there is no room for the longest.
        mem(0x8b, RDX, RSI, 0); mem(0x3b, RDX, RSI, 8); int ok = jump(0x8c); number(RAX, 2); end(); here(ok);
        number(RAX, states.size()); indexed(RAX, 0);
        for (int k = 0; k < r.size(); k++) { load(RAX, r.get(k)); indexed(RAX, k + 1); }
        rr(0x89, RDX, RAX); put(0x48, 0x81, 0xc0); word(r.size() + 1); mem(0x89, RAX, RSI, 0);
        int[] p = new int[r.size()]; for (int k = 0; k < p.length; k++) p[k] = r.get(k);
        states.add(p); shown.add(i.state); return;
      }
      case Code.IF: {
        load(RAX, i.a); rr(0x85, RAX, RAX); int no = jump(0x84); int[] old = in.clone();
        if (i.yes != null) list(i.yes);
        if (i.no != null) { int end = jump(0xe9); here(no); System.arraycopy(old, 0, in, 0, in.length); list(i.no); here(end); } else here(no);
        forget(); return;
      }
      default: throw new IllegalStateException("instruction " + i.op);
    }
  }
  /** mov [rsi + rdx * 8 + disp * 8], r */
  void indexed(int r, int disp) { put(0x48 | (r >> 3) << 2, 0x89, 0x84 | (r & 7) << 3, 0xd6); word(disp * 8); }
  byte[] code() { return Arrays.copyOf(b, n); }
}
