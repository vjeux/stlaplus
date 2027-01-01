package java.lang;

import java.io.Raw;
import java.lang.UserClass.*;

/**
 * Runs the methods of classes that the user brings. A frame is two arrays with a place for each local variable and each
 * place of the operand stack: references are in one, the bits of all other values in the other. `long` and `double` take two
 * places, like in Java, and use the first. A call finds its arguments on the caller's stack and leaves its result there.
 */
final class Interpreter {
  /** Name and types of a method that classes of the user can override, by the number that the program uses. */
  @Fx("gc") static native String selector(int i);

  /** The runtime comes here for a call from the program. */
  static void fromProgram(int selector, Object[] r, long[] p) { invoke(r[0].getClass().user.bySelector(selector), true, r, p, 0); }

  /** `direct`: do not look for a method that overrides this one. */
  static void invoke(Meth m, boolean direct, Object[] r, long[] p, int base) {
    if (!direct && !m.isStatic() && !m.isPrivate()) {
      if (r[base] == null) throw new NullPointerException();
      UserClass c = r[base].getClass().user;
      if (c != null) m = c.find(m.name + m.desc);
    }
    if (m.kind != UserClass.BYTECODE) { Calls.other(m, direct, r, p, base); return; }
    if (m.code == null) throw m.isAbstract() ? new AbstractMethodError(m.toString()) : new UnsatisfiedLinkError(m.toString());
    if ((m.flags & 0x20) == 0) { run(m, r, p, base); return; }
    synchronized (m.isStatic() ? m.owner : r[base]) { run(m, r, p, base); }
  }

  static long bits(char kind, Object v) {
    if (v instanceof Character) { char c = (Character) v; return kind == 'F' ? Float.floatToRawIntBits(c) : kind == 'D' ? Double.doubleToRawLongBits(c) : c; }
    if (v instanceof Boolean) return (Boolean) v ? 1 : 0;
    if (v == null) throw new NullPointerException();
    Number n = (Number) v;
    return kind == 'F' ? Float.floatToRawIntBits(n.floatValue()) : kind == 'D' ? Double.doubleToRawLongBits(n.doubleValue()) : n.longValue();
  }
  static Object box(char kind, long v) {
    switch (kind) {
      case 'I': return (int) v;
      case 'J': return v;
      case 'Z': return (v & 1) != 0;
      case 'C': return (char) v;
      case 'B': return (byte) v;
      case 'S': return (short) v;
      case 'F': return Float.intBitsToFloat((int) v);
      default: return Double.longBitsToDouble(v);
    }
  }
  /** An int cut to the type of a field or an array. */
  private static int cut(char kind, int v) { return kind == 'Z' ? v & 1 : kind == 'B' ? (byte) v : kind == 'C' ? (char) v : kind == 'S' ? (short) v : v; }

  private static int u2(byte[] c, int i) { return (c[i] & 255) << 8 | c[i + 1] & 255; }
  private static int s2(byte[] c, int i) { return (short) (c[i] << 8 | c[i + 1] & 255); }
  private static int i4(byte[] c, int i) { return u2(c, i) << 16 | u2(c, i + 2); }
  private static float f(long v) { return Float.intBitsToFloat((int) v); }
  private static double d(long v) { return Double.longBitsToDouble(v); }
  private static long f(float v) { return Float.floatToRawIntBits(v); }
  private static long d(double v) { return Double.doubleToRawLongBits(v); }

  private static void run(Meth m, Object[] from, long[] prims, int base) {
    int locals = m.locals, sp = locals, pc = 0, at = 0;
    Object[] r = new Object[locals + m.stack + 1];
    long[] p = new long[locals + m.stack + 1];
    System.arraycopy(from, base, r, 0, m.slots);
    System.arraycopy(prims, base, p, 0, m.slots);
    byte[] c = m.code;
    ClassReader k = m.owner.user.file;
    while (true) {
      try {
        while (true) {
          at = pc;
          int op = c[pc++] & 255;
          switch (op) {
            case 0: break;
            case 1: r[sp++] = null; break;
            case 2: case 3: case 4: case 5: case 6: case 7: case 8: p[sp++] = op - 3; break;
            case 9: case 10: p[sp] = op - 9; sp += 2; break;
            case 11: case 12: case 13: p[sp++] = f((float) (op - 11)); break;
            case 14: case 15: p[sp] = d((double) (op - 14)); sp += 2; break;
            case 16: p[sp++] = c[pc++]; break;
            case 17: p[sp++] = s2(c, pc); pc += 2; break;
            case 18: case 19: case 20: {
              int i = op == 18 ? c[pc] & 255 : u2(c, pc);
              pc += op == 18 ? 1 : 2;
              Object o = k.constant(i);
              if (op == 20) { p[sp] = bits(o instanceof Double ? 'D' : 'J', o); sp += 2; } else if (o instanceof Integer) p[sp++] = (Integer) o; else if (o instanceof Float) p[sp++] = f((float) (Float) o); else r[sp++] = o;
              break;
            }
            case 21: case 23: p[sp++] = p[c[pc++] & 255]; break;
            case 22: case 24: p[sp] = p[c[pc++] & 255]; sp += 2; break;
            case 25: r[sp++] = r[c[pc++] & 255]; break;
            case 26: case 27: case 28: case 29: p[sp++] = p[op - 26]; break;
            case 30: case 31: case 32: case 33: p[sp] = p[op - 30]; sp += 2; break;
            case 34: case 35: case 36: case 37: p[sp++] = p[op - 34]; break;
            case 38: case 39: case 40: case 41: p[sp] = p[op - 38]; sp += 2; break;
            case 42: case 43: case 44: case 45: r[sp++] = r[op - 42]; break;
            case 46: sp--; p[sp - 1] = ((int[]) r[sp - 1])[(int) p[sp]]; break;
            case 47: p[sp - 2] = ((long[]) r[sp - 2])[(int) p[sp - 1]]; break;
            case 48: sp--; p[sp - 1] = f(((float[]) r[sp - 1])[(int) p[sp]]); break;
            case 49: p[sp - 2] = d(((double[]) r[sp - 2])[(int) p[sp - 1]]); break;
            case 50: sp--; r[sp - 1] = ((Object[]) r[sp - 1])[(int) p[sp]]; break;
            case 51: { sp--; Object a = r[sp - 1]; int i = (int) p[sp]; p[sp - 1] = a instanceof boolean[] ? (((boolean[]) a)[i] ? 1 : 0) : ((byte[]) a)[i]; break; }
            case 52: sp--; p[sp - 1] = ((char[]) r[sp - 1])[(int) p[sp]]; break;
            case 53: sp--; p[sp - 1] = ((short[]) r[sp - 1])[(int) p[sp]]; break;
            case 54: case 56: p[c[pc++] & 255] = p[--sp]; break;
            case 55: case 57: sp -= 2; p[c[pc++] & 255] = p[sp]; break;
            case 58: r[c[pc++] & 255] = r[--sp]; break;
            case 59: case 60: case 61: case 62: p[op - 59] = p[--sp]; break;
            case 63: case 64: case 65: case 66: sp -= 2; p[op - 63] = p[sp]; break;
            case 67: case 68: case 69: case 70: p[op - 67] = p[--sp]; break;
            case 71: case 72: case 73: case 74: sp -= 2; p[op - 71] = p[sp]; break;
            case 75: case 76: case 77: case 78: r[op - 75] = r[--sp]; break;
            case 79: sp -= 3; ((int[]) r[sp])[(int) p[sp + 1]] = (int) p[sp + 2]; break;
            case 80: sp -= 4; ((long[]) r[sp])[(int) p[sp + 1]] = p[sp + 2]; break;
            case 81: sp -= 3; ((float[]) r[sp])[(int) p[sp + 1]] = f(p[sp + 2]); break;
            case 82: sp -= 4; ((double[]) r[sp])[(int) p[sp + 1]] = d(p[sp + 2]); break;
            case 83: sp -= 3; ((Object[]) r[sp])[(int) p[sp + 1]] = r[sp + 2]; break;
            case 84: { sp -= 3; Object a = r[sp]; int i = (int) p[sp + 1]; if (a instanceof boolean[]) ((boolean[]) a)[i] = (p[sp + 2] & 1) != 0; else ((byte[]) a)[i] = (byte) p[sp + 2]; break; }
            case 85: sp -= 3; ((char[]) r[sp])[(int) p[sp + 1]] = (char) p[sp + 2]; break;
            case 86: sp -= 3; ((short[]) r[sp])[(int) p[sp + 1]] = (short) p[sp + 2]; break;
            case 87: sp--; break;
            case 88: sp -= 2; break;
            case 89: r[sp] = r[sp - 1]; p[sp] = p[sp - 1]; sp++; break;
            case 90: case 91: case 92: case 93: case 94: sp = dup(op, r, p, sp); break;
            case 95: { Object o = r[sp - 1]; long v = p[sp - 1]; r[sp - 1] = r[sp - 2]; p[sp - 1] = p[sp - 2]; r[sp - 2] = o; p[sp - 2] = v; break; }
            case 96: sp--; p[sp - 1] = (int) p[sp - 1] + (int) p[sp]; break;
            case 97: sp -= 2; p[sp - 2] += p[sp]; break;
            case 100: sp--; p[sp - 1] = (int) p[sp - 1] - (int) p[sp]; break;
            case 101: sp -= 2; p[sp - 2] -= p[sp]; break;
            case 104: sp--; p[sp - 1] = (int) p[sp - 1] * (int) p[sp]; break;
            case 105: sp -= 2; p[sp - 2] *= p[sp]; break;
            case 108: sp--; p[sp - 1] = (int) p[sp - 1] / (int) p[sp]; break;
            case 109: sp -= 2; p[sp - 2] /= p[sp]; break;
            case 112: sp--; p[sp - 1] = (int) p[sp - 1] % (int) p[sp]; break;
            case 113: sp -= 2; p[sp - 2] %= p[sp]; break;
            case 98: case 102: case 106: case 110: case 114: sp--; p[sp - 1] = f(floats(op, f(p[sp - 1]), f(p[sp]))); break;
            case 99: case 103: case 107: case 111: case 115: sp -= 2; p[sp - 2] = d(doubles(op, d(p[sp - 2]), d(p[sp]))); break;
            case 116: p[sp - 1] = -(int) p[sp - 1]; break;
            case 117: p[sp - 2] = -p[sp - 2]; break;
            case 118: p[sp - 1] = f(-f(p[sp - 1])); break;
            case 119: p[sp - 2] = d(-d(p[sp - 2])); break;
            case 120: sp--; p[sp - 1] = (int) p[sp - 1] << (int) p[sp]; break;
            case 121: sp--; p[sp - 2] <<= (int) p[sp]; break;
            case 122: sp--; p[sp - 1] = (int) p[sp - 1] >> (int) p[sp]; break;
            case 123: sp--; p[sp - 2] >>= (int) p[sp]; break;
            case 124: sp--; p[sp - 1] = (int) p[sp - 1] >>> (int) p[sp]; break;
            case 125: sp--; p[sp - 2] >>>= (int) p[sp]; break;
            case 126: sp--; p[sp - 1] = (int) p[sp - 1] & (int) p[sp]; break;
            case 127: sp -= 2; p[sp - 2] &= p[sp]; break;
            case 128: sp--; p[sp - 1] = (int) p[sp - 1] | (int) p[sp]; break;
            case 129: sp -= 2; p[sp - 2] |= p[sp]; break;
            case 130: sp--; p[sp - 1] = (int) p[sp - 1] ^ (int) p[sp]; break;
            case 131: sp -= 2; p[sp - 2] ^= p[sp]; break;
            case 132: { int i = c[pc] & 255; p[i] = (int) p[i] + c[pc + 1]; pc += 2; break; }
            case 133: p[sp - 1] = (int) p[sp - 1]; sp++; break;
            case 134: p[sp - 1] = f((float) (int) p[sp - 1]); break;
            case 135: p[sp - 1] = d((double) (int) p[sp - 1]); sp++; break;
            case 136: sp--; p[sp - 1] = (int) p[sp - 1]; break;
            case 137: sp--; p[sp - 1] = f((float) p[sp - 1]); break;
            case 138: p[sp - 2] = d((double) p[sp - 2]); break;
            case 139: p[sp - 1] = (int) f(p[sp - 1]); break;
            case 140: p[sp - 1] = (long) f(p[sp - 1]); sp++; break;
            case 141: p[sp - 1] = d((double) f(p[sp - 1])); sp++; break;
            case 142: sp--; p[sp - 1] = (int) d(p[sp - 1]); break;
            case 143: p[sp - 2] = (long) d(p[sp - 2]); break;
            case 144: sp--; p[sp - 1] = f((float) d(p[sp - 1])); break;
            case 145: p[sp - 1] = (byte) p[sp - 1]; break;
            case 146: p[sp - 1] = (char) p[sp - 1]; break;
            case 147: p[sp - 1] = (short) p[sp - 1]; break;
            case 148: { sp -= 3; long a = p[sp - 1], b = p[sp + 1]; p[sp - 1] = a < b ? -1 : a == b ? 0 : 1; break; }
            case 149: case 150: { sp--; float a = f(p[sp - 1]), b = f(p[sp]); p[sp - 1] = a < b ? -1 : a == b ? 0 : a > b ? 1 : op == 149 ? -1 : 1; break; }
            case 151: case 152: { sp -= 3; double a = d(p[sp - 1]), b = d(p[sp + 1]); p[sp - 1] = a < b ? -1 : a == b ? 0 : a > b ? 1 : op == 151 ? -1 : 1; break; }
            case 153: case 154: case 155: case 156: case 157: case 158: { int v = (int) p[--sp]; pc = holds(op - 153, v, 0) ? at + s2(c, pc) : pc + 2; break; }
            case 159: case 160: case 161: case 162: case 163: case 164: { sp -= 2; pc = holds(op - 159, (int) p[sp], (int) p[sp + 1]) ? at + s2(c, pc) : pc + 2; break; }
            case 165: sp -= 2; pc = r[sp] == r[sp + 1] ? at + s2(c, pc) : pc + 2; break;
            case 166: sp -= 2; pc = r[sp] != r[sp + 1] ? at + s2(c, pc) : pc + 2; break;
            case 167: pc = at + s2(c, pc); break;
            case 170: case 171: pc = at + target(c, op, at, (int) p[--sp]); break;
            case 172: case 174: prims[base] = p[sp - 1]; return;
            case 173: case 175: prims[base] = p[sp - 2]; return;
            case 176: from[base] = r[sp - 1]; return;
            case 177: return;
            case 178: { Fld v = (Fld) k.constant(u2(c, pc)); pc += 2; get(v, null, r, p, sp); sp += v.kind == 'J' || v.kind == 'D' ? 2 : 1; break; }
            case 179: { Fld v = (Fld) k.constant(u2(c, pc)); pc += 2; sp -= v.kind == 'J' || v.kind == 'D' ? 2 : 1; put(v, null, r, p, sp); break; }
            case 180: { Fld v = (Fld) k.constant(u2(c, pc)); pc += 2; Object o = r[--sp]; if (o == null) throw k.nullAt(m, at); get(v, o, r, p, sp); sp += v.kind == 'J' || v.kind == 'D' ? 2 : 1; break; }
            case 181: { Fld v = (Fld) k.constant(u2(c, pc)); pc += 2; sp -= v.kind == 'J' || v.kind == 'D' ? 3 : 2; Object o = r[sp]; if (o == null) throw k.nullAt(m, at); put(v, o, r, p, sp + 1); break; }
            case 182: case 183: case 184: case 185: {
              Meth t = (Meth) k.constant(u2(c, pc));
              pc += op == 185 ? 4 : 2;
              sp -= t.slots;
              if (op == 184) { if (t.kind == UserClass.BYTECODE) UserClass.start(t.owner); Calls.byClass(t, m, r, p, sp); }
              else if (op == 183 && t.name.equals("<init>")) Calls.construct(t, r, p, sp);
              else { if (r[sp] == null) throw k.nullAt(m, at); if (t.asks) Calls.asking(t, op == 183, m.owner, r, p, sp); else invoke(t, op == 183, r, p, sp); }
              sp += t.ret == 'V' ? 0 : t.ret == 'J' || t.ret == 'D' ? 2 : 1;
              break;
            }
            case 186: { int i = u2(c, pc); pc += 4; sp -= Calls.dynamic(k, i, r, p, sp) - 1; break; }
            case 187: r[sp++] = Calls.allocate((Class<?>) k.constant(u2(c, pc))); pc += 2; break;
            case 188: r[sp - 1] = java.lang.reflect.Array.newInstance(Class.primitive("ZCFDBSIJ".charAt(c[pc] - 4) == 'I' ? 0 : "IJBCSZDF".indexOf("ZCFDBSIJ".charAt(c[pc] - 4))), (int) p[sp - 1]); pc++; break;
            case 189: r[sp - 1] = java.lang.reflect.Array.newInstance((Class<?>) k.constant(u2(c, pc)), (int) p[sp - 1]); pc += 2; break;
            case 190: p[sp - 1] = Raw.length(r[sp - 1]); break;
            case 191: { Throwable t = (Throwable) r[sp - 1]; if (t == null) throw k.nullAt(m, at); throw Reflection.<RuntimeException>sneak(t); }
            case 192: { Object o = r[sp - 1]; if (o != null) { Class<?> t = (Class<?>) k.constant(u2(c, pc)); if (!t.isInstance(o)) throw Calls.badCast(o, t); } pc += 2; break; }
            case 193: { Object o = r[sp - 1]; p[sp - 1] = o != null && ((Class<?>) k.constant(u2(c, pc))).isInstance(o) ? 1 : 0; pc += 2; break; }
            case 194: { Object o = r[--sp]; if (o == null) throw k.nullAt(m, at); Raw.enter(o); break; }
            case 195: Raw.exit(r[--sp]); break;
            case 196: {
              int w = c[pc] & 255, i = u2(c, pc + 1);
              pc += 3;
              if (w == 132) { p[i] = (int) p[i] + s2(c, pc); pc += 2; }
              else if (w == 21 || w == 23) p[sp++] = p[i]; else if (w == 22 || w == 24) { p[sp] = p[i]; sp += 2; } else if (w == 25) r[sp++] = r[i];
              else if (w == 54 || w == 56) p[i] = p[--sp]; else if (w == 55 || w == 57) { sp -= 2; p[i] = p[sp]; } else r[i] = r[--sp];
              break;
            }
            case 197: { int n = c[pc + 2] & 255; sp -= n; r[sp] = Calls.arrays((Class<?>) k.constant(u2(c, pc)), p, sp, n); sp++; pc += 3; break; }
            case 198: pc = r[--sp] == null ? at + s2(c, pc) : pc + 2; break;
            case 199: pc = r[--sp] != null ? at + s2(c, pc) : pc + 2; break;
            case 200: pc = at + i4(c, pc); break;
            default: throw new VerifyError("instruction " + op + " in " + m);
          }
        }
      } catch (Throwable e) {
        int op = c[at] & 255, to = -1;
        // The array instructions leave the check to the code above.
        Throwable t = e instanceof NullPointerException && (op >= 46 && op <= 53 || op >= 79 && op <= 86 || op == 190) ? k.nullAt(m, at) : e;
        int[] h = m.handlers;
        for (int i = 0; i < h.length && to < 0; i += 4) if (at >= h[i] && at < h[i + 1] && (h[i + 3] == 0 || ((Class<?>) k.constant(h[i + 3])).isInstance(t))) to = h[i + 2];
        if (to < 0) throw Reflection.<RuntimeException>sneak(t);
        sp = locals;
        r[sp++] = t;
        pc = to;
      }
    }
  }

  private static boolean holds(int k, int a, int b) { return k == 0 ? a == b : k == 1 ? a != b : k == 2 ? a < b : k == 3 ? a >= b : k == 4 ? a > b : a <= b; }
  private static float floats(int op, float a, float b) { return op == 98 ? a + b : op == 102 ? a - b : op == 106 ? a * b : op == 110 ? a / b : a % b; }
  private static double doubles(int op, double a, double b) { return op == 99 ? a + b : op == 103 ? a - b : op == 107 ? a * b : op == 111 ? a / b : a % b; }

  /** dup_x1, dup_x2, dup2, dup2_x1, dup2_x2: copies the top `n` places below the `under` ones that follow. */
  private static int dup(int op, Object[] r, long[] p, int sp) {
    int n = op < 92 ? 1 : 2, under = op == 92 ? 0 : op == 90 || op == 93 ? 1 : 2, from = sp - n - under;
    System.arraycopy(r, from, r, from + n, n + under);
    System.arraycopy(p, from, p, from + n, n + under);
    System.arraycopy(r, sp, r, from, n);
    System.arraycopy(p, sp, p, from, n);
    return sp + n;
  }

  /** tableswitch and lookupswitch. */
  private static int target(byte[] c, int op, int at, int v) {
    int i = (at + 4) & -4, dflt = i4(c, i);
    if (op == 170) { int lo = i4(c, i + 4), hi = i4(c, i + 8); return v < lo || v > hi ? dflt : i4(c, i + 12 + 4 * (v - lo)); }
    int a = 0, b = i4(c, i + 4) - 1;
    while (a <= b) {
      int mid = (a + b) >>> 1, x = i4(c, i + 8 + 8 * mid);
      if (x == v) return i4(c, i + 12 + 8 * mid);
      if (x < v) a = mid + 1; else b = mid - 1;
    }
    return dflt;
  }

  // Fields of classes that are part of the program are words of the heap: of the object, or for static ones of no object.
  static void get(Fld v, Object o, Object[] r, long[] p, int to) {
    if (o == null) {
      UserClass.start(v.owner);
      if (v.user != null) { boolean vol = v.isVolatile(); if (v.kind == 'L') r[to] = vol ? Raw.getObjectV(v.user.values, 3 + v.at) : v.user.values[v.at]; else p[to] = vol ? Raw.getLongV(v.user.prims, 2 + 2 * v.at) : v.user.prims[v.at]; return; }
      if (v.at < 0) { Object x = Reflection.invokeDirect(v.number, null, null); if (v.kind == 'L') r[to] = x; else p[to] = bits(v.kind, x); return; }
    }
    if (v.kind == 'L') r[to] = v.isVolatile() ? Raw.getObjectV(o, v.at) : Raw.getObject(o, v.at);
    else if (v.kind == 'J' || v.kind == 'D') p[to] = v.isVolatile() ? Raw.getLongV(o, v.at) : Raw.getLong(o, v.at);
    else p[to] = v.isVolatile() ? Raw.getIntV(o, v.at) : Raw.getInt(o, v.at);
  }
  static void put(Fld v, Object o, Object[] r, long[] p, int from) {
    boolean vol = v.isVolatile(), wide = v.kind == 'J' || v.kind == 'D';
    long x = v.kind == 'L' || wide ? p[from] : cut(v.kind, (int) p[from]);
    if (o == null) {
      UserClass.start(v.owner);
      if (v.user != null) { if (v.kind == 'L') { if (vol) Raw.putObjectV(v.user.values, 3 + v.at, r[from]); else v.user.values[v.at] = r[from]; } else if (vol) Raw.putLongV(v.user.prims, 2 + 2 * v.at, x); else v.user.prims[v.at] = x; return; }
    }
    if (v.kind == 'L') { if (vol) Raw.putObjectV(o, v.at, r[from]); else Raw.putObject(o, v.at, r[from]); }
    else if (wide) { if (vol) Raw.putLongV(o, v.at, x); else Raw.putLong(o, v.at, x); }
    else if (vol) Raw.putIntV(o, v.at, (int) x); else Raw.putInt(o, v.at, (int) x);
  }
}
