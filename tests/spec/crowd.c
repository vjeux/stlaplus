// CrowdT without Java, for a real machine with an ARM processor: `crowd CODE SECONDS [THREADS [plain|early]]`. CODE comes from `stla.spec.CrowdT write CODE`, here or on another machine with -Dstla.compile.processor=arm.
//
// All threads run that code at the same moment. It asks questions that nobody has asked before, always the same ones. One thread answers and writes the answer into the table like `Terms.ask` and `Machine.answer`, while the others read the table without a lock. No answer is 0, so a word that somebody
// reads before it was written gives a wrong result. The table is where the program has it: its first word 8 bytes behind a large multiple of 2. With `plain`, the number of a question is written without a release: a mistake on purpose, to see whether this machine shows such a thing at all. With `early` it is written before the answer: that has to show on every machine, or this test sees nothing.
#include <pthread.h>
#include <sched.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <time.h>
#include <unistd.h>
#if defined(__APPLE__)
#include <libkern/OSCacheControl.h>
#endif
typedef uint64_t u64;
enum { ENTRIES = 1 << 12, MOST = 64 };
static u64 *table; static unsigned char *code; static int regs, ask, room, each, threads, plain, early, stop; static double seconds; static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static int arrived, phase; static struct { u64 rounds, asked, wrong, none, pad[12]; } said[MOST];
static double now(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec + t.tv_nsec * 1e-9; }
/// Everybody waits for the last one, so they go on at nearly the same moment.
static void gather(void) { int p = __atomic_load_n(&phase, __ATOMIC_SEQ_CST); if (__atomic_add_fetch(&arrived, 1, __ATOMIC_SEQ_CST) == threads) { __atomic_store_n(&arrived, 0, __ATOMIC_SEQ_CST); __atomic_store_n(&phase, p + 1, __ATOMIC_SEQ_CST); return; } for (int i = 0; __atomic_load_n(&phase, __ATOMIC_SEQ_CST) == p; i++) if (i > 20000) { sched_yield(); i = 0; } }
/// And nothing from behind it may be read before it: a compiler that sees that `gather` doesn't write a variable can think so.
#define meet() do { gather(); __asm__ volatile("" : : : "memory"); } while (0)
static u64 answer(u64 a, u64 b) { return ((a * 31 + b * 1000003) ^ 0x5DEECE66Dull) | 1; }
/// `Terms.hash` and `Terms.find`: the entry of a question, or the empty one where it belongs.
static u64 *find(u64 k, u64 a, u64 b) { const u64 mix = 0x9E3779B97F4A7C15ull; u64 h = (a ^ k * 0xff51afd7ed558ccdull) * mix; h = (h ^ h >> 32 ^ b) * mix; h ^= h >> 32; for (u64 i = h & table[0]; ; i = (i + 1) & table[0]) { u64 *e = table + 4 + 4 * i; if (e[2] == 0 || (e[2] == k && e[0] == a && e[1] == b)) return e; } }
static void tell(u64 k, u64 a, u64 b) {
  pthread_mutex_lock(&lock); u64 *e = find(k, a, b);
  if (e[2] == 0) { e[0] = a; e[1] = b; if (early) { __atomic_store_n(e + 2, k, __ATOMIC_SEQ_CST); for (int i = 0; i < 100; i++) __asm__ volatile("" : : : "memory"); } e[3] = answer(a, b); if (early) ; else if (plain) { __asm__ volatile("" : : : "memory"); __atomic_store_n((uint32_t *) (e + 2), (uint32_t) k, __ATOMIC_RELAXED); } else __atomic_store_n((uint32_t *) (e + 2), (uint32_t) k, __ATOMIC_RELEASE); }
  pthread_mutex_unlock(&lock);
}
static int run(u64 *g, u64 *o) {
#if defined(__aarch64__)
  __asm__ volatile("isb" : : : "memory");
#endif
  return (int) ((u64 (*)(u64 *, u64 *, u64 *)) code)(g, o, table);
}
static void *work(void *x) {
  int me = (int) (intptr_t) x, full = ENTRIES / 2 / each; u64 *g = malloc(regs * 8), *o = malloc(room * 8), seen = 0; double end = now() + seconds;
  for (u64 i = 0; ; i++) {
    meet(); if (me == 0) { if (i % full == 0) memset(table + 4, 0, ENTRIES * 32); __atomic_store_n(&stop, now() > end, __ATOMIC_RELAXED); } meet(); if (__atomic_load_n(&stop, __ATOMIC_RELAXED)) break;
    // The lines with the answers come into the cache of this processor before anybody writes them: then it has an old value at hand.
    u64 s = i + 1, want = 0; for (int j = 0; j < each; j++) { want = want * 31 + answer(j, s); seen += find(1, j, s)[3]; }
    memset(g, 0, regs * 8); g[1] = s; o[0] = 2; o[1] = room - 1; meet(); int k;
    while ((k = run(g, o)) == 3) { said[me].asked++; tell(g[ask + 2], g[ask], g[ask + 1]); }
    if (k != 1 || o[3] != want) said[me].wrong++;
    said[me].none += o[4]; said[me].rounds++;
  }
  free(g); free(o); return (void *) (intptr_t) (seen & 1);
}
int main(int n, char **a) {
  if (n < 3) { fprintf(stderr, "crowd CODE SECONDS [THREADS [plain|early]]\n"); return 2; } FILE *f = fopen(a[1], "rb"); int32_t h[5]; if (!f || fread(h, 4, 5, f) != 5) { fprintf(stderr, "no code in %s\n", a[1]); return 2; }
  int size = h[0]; regs = h[1]; ask = h[2]; room = h[3]; each = h[4]; seconds = atof(a[2]); threads = n > 3 ? atoi(a[3]) : (int) sysconf(_SC_NPROCESSORS_ONLN); if (threads > MOST) threads = MOST; plain = n > 4 && !strcmp(a[4], "plain"); early = n > 4 && !strcmp(a[4], "early"); unsigned char *t = malloc(size); if ((int) fread(t, 1, size, f) != size) return 2;
#if defined(__APPLE__)
  code = mmap(0, size, PROT_READ | PROT_WRITE | PROT_EXEC, MAP_PRIVATE | MAP_ANONYMOUS | MAP_JIT, -1, 0); if (code == MAP_FAILED) return 2; pthread_jit_write_protect_np(0); memcpy(code, t, size); pthread_jit_write_protect_np(1); sys_icache_invalidate(code, size);
#else
  code = mmap(0, size, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0); if (code == MAP_FAILED) return 2; memcpy(code, t, size); __builtin___clear_cache((char *) code, (char *) code + size); if (mprotect(code, size, PROT_READ | PROT_EXEC)) return 2;
#endif
  void *m; if (posix_memalign(&m, 32768, ENTRIES * 32 + 64)) return 2; memset(m, 0, ENTRIES * 32 + 64); table = (u64 *) m + 1; table[0] = ENTRIES - 1; pthread_t l[MOST]; double begin = now(); for (int i = 0; i < threads; i++) if (pthread_create(&l[i], 0, work, (void *) (intptr_t) i)) return 2;
  u64 asked = 0, wrong = 0, none = 0; for (int i = 0; i < threads; i++) { pthread_join(l[i], 0); asked += said[i].asked; wrong += said[i].wrong; none += said[i].none; }
  printf("%d threads, %llu rounds in %.0f s: %llu questions asked, %llu were new; %llu wrong results, %llu answers that nobody had written yet\n", threads, (unsigned long long) said[0].rounds, now() - begin, (unsigned long long) asked, (unsigned long long) said[0].rounds * each, (unsigned long long) wrong, (unsigned long long) none); return wrong != 0;
}
