// The code for ARM processors on another machine: an interpreter for the instructions that `Arm.java` writes, and for no others. With it, all tests of the compiler in Java can run that code:
// gcc -O2 -shared -fPIC -I$JAVA_HOME/include -I$JAVA_HOME/include/linux -o libarm.so arm.c, and then this library in the place of the one from machine.c. `macht.c` uses it, too; there QEMU can run the same code, and both have to agree.
//
// It is stricter than a processor: registers have no useful value at the begin, those that belong to the caller have to come back, a swap fails for no reason at times, and an instruction that `Arm.java` does not write ends the program.
//
// ARM processors order memory less strictly than x86-64. With ARM_WEAK=N in the environment, a read gets an older value in one of N cases if nothing says that this thread has seen the newer one. It has if it wrote it itself, if it has read it before, if it was there when the code
// began, or if the thread that wrote it has done a release after that, and this one has found what the release wrote with an acquire. So a missing acquire or release can show, and not only on a real machine. That is not exactly what ARM does:
// - ARM keeps two reads in their order if the address of the second one comes from the first one. Here the second one can still be older. So what is wrong here need not be wrong on a real machine: the number in the table of states says where the row stands, and yet a plain read of that number is a mistake here.
// - ARM can do a read after a later write. That never happens here.
// - What Java writes itself is seen by everybody at once here, but for the answers to questions.
#include <pthread.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
typedef uint64_t u64; typedef uint32_t u32; typedef int64_t i64;
static void stops(u64 at, u32 i, const char *why) { fprintf(stderr, "ARM code %08x at %lx: %s\n", i, (long) at, why); fflush(stderr); abort(); }

// ---------------------------------------------------------------- memory

/// How many writes of each thread somebody has seen.
enum { THREADS = 64 }; typedef struct { u32 of[THREADS]; } View;
// The last writes: the place, what was there before, whose write it is and the how manieth of that thread, the number of the release if it was one, and the write before of the same bucket. And what the threads had seen at the last releases.
enum { KEPT = 1 << 20, BUCKETS = 1 << 18, RELEASES = 1 << 14, PLACES = 1 << 16 };
static struct Write { u64 at, old; long number, before, release; int by; u32 nth; } *kept; static long *last, writes, releases, older; static View all, *views; static int weak = -1, threads; static pthread_mutex_t guard = PTHREAD_MUTEX_INITIALIZER;
/// The write whose value this thread has got at a place, if it has not seen all that this one's thread had written: it never gets an older one there. Of a place that isn't in the list any more, it has seen all up to `floor_`.
static __thread struct { u64 at; long write; } known[PLACES]; static __thread long floor_; static __thread u64 luck; static __thread int me; static __thread View view;
static u64 dice(void) { luck = luck * 6364136223846793005u + 1442695040888963407u; return luck >> 33; }
static u64 mixed(u64 at) { return at * 0x9E3779B97F4A7C15u; }
/// This thread writes the word at `at`, which was `old`. It has the lock.
static void wrote(u64 at, u64 old, int release) { long k = ++writes; int b = mixed(at) >> 46; struct Write *e = &kept[k % KEPT]; e->at = at; e->old = old; e->number = k; e->before = last[b]; last[b] = k; e->by = me; e->nth = view.of[me] = ++all.of[me]; e->release = 0; if (release) { e->release = ++releases; views[releases % RELEASES] = view; } }
/// What a read may give where `now` stands.
static u64 reads(u64 at, u64 now, int acquire) {
  int stop = dice() % weak != 0, b = mixed(at) >> 48, first = 1; long have = known[b].at == at ? known[b].write : floor_, top = 0; u64 v = now; struct Write *from = 0;
  for (long k = last[mixed(at) >> 46]; k > 0 && k > writes - KEPT; k = kept[k % KEPT].before) {
    struct Write *e = &kept[k % KEPT]; if (e->number != k) break; if (e->at != at) continue;
    if (e->by == me || e->nth <= view.of[e->by]) { from = e; if (first) top = 0; else top = k; break; } // everything before it is seen, too
    if (stop || k <= have) { from = e; top = k; break; }
    v = e->old; top = k - 1; first = 0; older++; stop = dice() & 1;
  }
  if (top > have) { if (known[b].at != at) { if (known[b].write > floor_) floor_ = known[b].write; known[b].at = at; } known[b].write = top; }
  if (acquire && from && from->release) { View *w = from->release > releases - RELEASES ? &views[from->release % RELEASES] : &all; for (int i = 0; i < THREADS; i++) if (w->of[i] > view.of[i]) view.of[i] = w->of[i]; }
  return v;
}
static void begins(u64 seed) { if (weak < 0) { pthread_mutex_lock(&guard); if (weak < 0) { kept = calloc(KEPT, sizeof *kept); last = calloc(BUCKETS, sizeof *last); views = calloc(RELEASES, sizeof *views); weak = getenv("ARM_WEAK") ? atoi(getenv("ARM_WEAK")) : 0; } pthread_mutex_unlock(&guard); } if (!luck) luck = seed ^ 0x5DEECE66Dull; if (weak <= 0) return; pthread_mutex_lock(&guard); if (!me && (me = ++threads) >= THREADS) { fprintf(stderr, "ARM code: too many threads\n"); abort(); } view = all; pthread_mutex_unlock(&guard); }
/// The stack of the thread itself is nobody else's.
static __thread u64 own, end; static int apart(u64 at) { return at >= own && at < end; }
static u64 load(u64 at, int bytes) {
  if (weak <= 0 || apart(at)) return bytes == 8 ? __atomic_load_n((u64 *) at, __ATOMIC_RELAXED) : __atomic_load_n((u32 *) at, __ATOMIC_RELAXED);
  pthread_mutex_lock(&guard); u64 w = at & -8, v = reads(w, *(volatile u64 *) w, 0); pthread_mutex_unlock(&guard); return bytes == 8 ? v : (u32) (v >> (at & 4) * 8);
}
static void store(u64 at, u64 v, int bytes) {
  int w = weak > 0 && !apart(at); if (w) { pthread_mutex_lock(&guard); wrote(at & -8, *(volatile u64 *) (at & -8), 0); }
  if (bytes == 8) __atomic_store_n((u64 *) at, v, __ATOMIC_RELAXED); else __atomic_store_n((u32 *) at, (u32) v, __ATOMIC_RELAXED);
  if (w) pthread_mutex_unlock(&guard);
}
/// With `newest`, it is the first half of a swap, which always looks at what is there now.
static u64 acquire(u64 at, int newest) { if (weak <= 0) return __atomic_load_n((u64 *) at, __ATOMIC_ACQUIRE); pthread_mutex_lock(&guard); int w = weak; if (newest) weak = 1 << 30; u64 v = reads(at, *(volatile u64 *) at, 1); weak = w; pthread_mutex_unlock(&guard); return v; }
static int swap(u64 at, u64 old, u64 v) { if (dice() % 16 == 0) return 0; if (weak > 0) pthread_mutex_lock(&guard); int k = __atomic_compare_exchange_n((u64 *) at, &old, v, 0, __ATOMIC_SEQ_CST, __ATOMIC_SEQ_CST); if (weak > 0) { if (k) wrote(at, old, 1); pthread_mutex_unlock(&guard); } return k; }

// ---------------------------------------------------------------- instructions

static u64 ones(int n) { return n == 64 ? -1ull : (1ull << n) - 1; }
/// The number of AND, OR and XOR: ones, turned and repeated.
static u64 mask(u32 i) {
  int n = i >> 22 & 1, r = i >> 16 & 63, s = i >> 10 & 63, size = n ? 64 : 32; if (!n) while (size > 1 && (s & size)) size /= 2; if (size < 2) return 0;
  int k = (s & (size - 1)) + 1; r &= size - 1; if (k == size) return 0; u64 x = ones(k), y = r ? (x >> r | x << (size - r)) & ones(size) : x; for (int z = size; z < 64; z *= 2) y |= y << z; return y;
}
static i64 far_(u32 i, int from, int bits) { return (i64) ((u64) (i >> from) << (64 - bits)) >> (64 - bits); }
/// Runs the function at `at` with these arguments.
static u64 emulate(u64 at, u64 a, u64 b, u64 c) {
  enum { END = 16 }; // where the code goes back to
  u64 stack[128], x[31], v[32], sp = (u64) (stack + 128) & -16, top = sp, open = 0, had = 0; int N = 0, Z = 0, C = 0, V = 0; begins((u64) stack); own = (u64) stack; end = own + sizeof stack;
  for (int i = 0; i < 31; i++) x[i] = 0xdead000000000000ull + i * 0x1111; x[0] = a; x[1] = b; x[2] = c; x[30] = END;
#define R(k) ((k) == 31 ? 0 : x[k])
#define W(k, y) do { u64 y_ = (y); if ((k) != 31) x[k] = y_; } while (0)
#define S(k) ((k) == 31 ? sp : x[k])
#define FLAGS(y) do { N = (y) >> 63; Z = (y) == 0; C = V = 0; } while (0)
  for (u64 p = at, next; p != END; p = next) {
    u32 i = *(u32 *) p; int d = i & 31, s = i >> 5 & 31, m = i >> 16 & 31; next = p + 4;
    if ((i & 0xfc000000) == 0x14000000) next = p + 4 * far_(i, 0, 26);
    else if ((i & 0xff000010) == 0x54000000 || (i & 0xffe00800) == 0x9A800000) {
      int k = (i >> 24) == 0x54 ? i & 15 : i >> 12 & 15, t;
      switch (k >> 1) { case 0: t = Z; break; case 1: t = C; break; case 2: t = N; break; case 3: t = V; break; case 5: t = N == V; break; case 6: t = !Z && N == V; break; default: t = 0; stops(p, i, "a condition"); } if (k & 1) t = !t;
      if ((i >> 24) == 0x54) { if (t) next = p + 4 * far_(i, 5, 19); } else W(d, t ? R(s) : R(m) + (i >> 10 & 1));
    }
    else if ((i & 0x7e000000) == 0x34000000) { u64 y = i >> 31 ? R(d) : (u32) R(d); if ((y == 0) != (int) (i >> 24 & 1)) next = p + 4 * far_(i, 5, 19); }
    else if ((i & 0x9f000000) == 0x10000000) W(d, p + (far_(i, 5, 19) * 4 + (i >> 29 & 3)));
    else if ((i & 0x9f000000) == 0x90000000) W(d, (p & -4096) + (far_(i, 5, 19) * 4 + (i >> 29 & 3)) * 4096);
    else if ((i & 0xfffffc1f) == 0xD61F0000) next = R(s);
    else if ((i & 0xfffffc1f) == 0xD63F0000) { u64 t = R(s); x[30] = next; next = t; if (sp & 15) stops(p, i, "the stack is no multiple of 16"); }
    else if (i == 0xD65F03C0) next = x[30];
    else if ((i & 0x9f800000) == 0x92800000) { int o = i >> 29 & 3, w = (i >> 21 & 3) * 16; u64 k = (u64) (i >> 5 & 0xffff) << w; if (o == 1) stops(p, i, "a number"); W(d, o == 0 ? ~k : o == 2 ? k : (R(d) & ~(0xffffull << w)) | k); }
    else if ((i & 0x9f800000) == 0x92000000) { u64 k = mask(i), y; int o = i >> 29 & 3; if (!k) stops(p, i, "a mask"); y = o == 1 ? R(s) | k : o == 2 ? R(s) ^ k : R(s) & k; if (o == 3) { FLAGS(y); W(d, y); } else if (d == 31) sp = y; else x[d] = y; }
    else if ((i & 0x9f800000) == 0x91000000 || (i & 0x9fe00000) == 0x8B000000) {
      int k = (i >> 24 & 31) == 0x11; u64 l = k ? S(s) : R(s), q = k ? (u64) (i >> 10 & 4095) << ((i >> 22 & 1) * 12) : R(m) << (i >> 10 & 63), y = i >> 30 & 1 ? l - q : l + q;
      if (i >> 29 & 1) { N = y >> 63; Z = y == 0; if (i >> 30 & 1) { C = l >= q; V = ((l ^ q) & (l ^ y)) >> 63; } else { C = y < l; V = (~(l ^ q) & (l ^ y)) >> 63; } W(d, y); } else if (k && d == 31) sp = y; else W(d, y);
    }
    else if ((i & 0x9f200000) == 0x8A000000) { int k = i >> 10 & 63, t = i >> 22 & 3, o = i >> 29 & 3; u64 q = R(m); if (t > 1) stops(p, i, "a shift"); q = t ? q >> k : q << k; u64 y = o == 1 ? R(s) | q : o == 2 ? R(s) ^ q : R(s) & q; if (o == 3) FLAGS(y); W(d, y); }
    else if ((i & 0xffe0ffe0) == 0x2A0003E0) W(d, (u32) R(m));
    else if ((i & 0xffc00000) == 0xD3400000) { int r = i >> 16 & 63, k = i >> 10 & 63; u64 y = R(s); if (k == 63) W(d, y >> r); else if (k == r - 1) W(d, y << (64 - r)); else stops(p, i, "bits"); }
    else if ((i & 0xffe0fc00) == 0x9AC02000) W(d, R(s) << (R(m) & 63));
    else if ((i & 0xffe0fc00) == 0x9AC02400) W(d, R(s) >> (R(m) & 63));
    else if ((i & 0xffe0fc00) == 0x9AC00C00) { i64 y = R(s), z = R(m); W(d, z == 0 ? 0 : z == -1 ? -(u64) y : (u64) (y / z)); }
    else if ((i & 0xffe08000) == 0x9B000000) W(d, R(i >> 10 & 31) + R(s) * R(m));
    else if ((i & 0xffe08000) == 0x9B008000) W(d, R(i >> 10 & 31) - R(s) * R(m));
    else if ((i & 0xfffffc00) == 0x9E670000) v[d] = R(s);
    else if ((i & 0xfffffc00) == 0x0E205800) { u64 y = 0; for (int k = 0; k < 64; k += 8) y |= (u64) __builtin_popcount(v[s] >> k & 255) << k; v[d] = y; }
    else if ((i & 0xfffffc00) == 0x0E31B800) { u64 y = 0; for (int k = 0; k < 64; k += 8) y += v[s] >> k & 255; v[d] = y & 255; }
    else if ((i & 0xfffffc00) == 0x1E260000) W(d, (u32) v[s]);
    else if ((i & 0xffc00000) == 0xF9400000) W(d, load(S(s) + (i >> 10 & 4095) * 8, 8));
    else if ((i & 0xffc00000) == 0xF9000000) store(S(s) + (i >> 10 & 4095) * 8, R(d), 8);
    else if ((i & 0xffc00000) == 0xB9400000) W(d, load(S(s) + (i >> 10 & 4095) * 4, 4));
    else if ((i & 0xffc00000) == 0xB9000000) store(S(s) + (i >> 10 & 4095) * 4, R(d), 4);
    else if ((i & 0xffe00c00) == 0xF8400000) W(d, load(S(s) + far_(i, 12, 9), 8));
    else if ((i & 0xffe00c00) == 0xF8000000) store(S(s) + far_(i, 12, 9), R(d), 8);
    else if ((i & 0xffe00c00) == 0xB8400000) W(d, load(S(s) + far_(i, 12, 9), 4));
    else if ((i & 0xffe00c00) == 0xB8000000) store(S(s) + far_(i, 12, 9), R(d), 4);
    else if ((i & 0xffe0fc00) == 0xF8607800) W(d, load(S(s) + R(m) * 8, 8));
    else if ((i & 0xffc0001f) == 0xF9800000 || (i & 0xffe0fc1f) == 0xF8A07800) { } // that a place is needed soon
    else if ((i & 0xffc00000) == 0xA9000000) { u64 to = S(s) + far_(i, 15, 7) * 8; store(to, R(d), 8); store(to + 8, R(i >> 10 & 31), 8); }
    else if ((i & 0xffc00000) == 0xA9400000) { u64 to = S(s) + far_(i, 15, 7) * 8, y = load(to, 8), z = load(to + 8, 8); W(d, y); W(i >> 10 & 31, z); }
    else if ((i & 0xfffffc00) == 0xC8DFFC00 || (i & 0xfffffc00) == 0xC85FFC00) { u64 to = S(s), y; if (to & 7) stops(p, i, "a place between two words"); y = acquire(to, !(i >> 23 & 1)); if (!(i >> 23 & 1)) { open = to; had = y; } W(d, y); }
    else if ((i & 0xffe0fc00) == 0xC800FC00) { u64 to = S(s); if (to & 7 || to != open) stops(p, i, "a place that nobody has looked at"); W(m, swap(to, had, R(d)) ? 0 : 1); open = 0; }
    else stops(p, i, "an instruction that Arm.java doesn't write");
  }
  for (int i = 18; i < 30; i++) if (x[i] != 0xdead000000000000ull + i * 0x1111) stops(at, i, "a register of the caller has changed"); if (sp != top) stops(at, 0, "the stack is another one"); return x[0];
}

#ifndef NO_JAVA
#define KIND 2
#define ENTER(at, a, b, c) ((jint) emulate(at, (u64) (a), (u64) (b), (u64) (c)))
/// The answer to a question: Java has just written the three other words, and other threads need not see them yet.
#define ANSWERS(t, at) do { begins((u64) (t)); if (weak > 0) { pthread_mutex_lock(&guard); for (int i = -2; i < 2; i++) if (i) wrote((u64) ((t) + (at) + i), 0, 0); wrote((u64) ((t) + (at)), 0, 1); pthread_mutex_unlock(&guard); } } while (0)
#include "machine.c"
#endif
