// What several workers do beside each other in `Terms.enter` and `Terms.write`, as a program of its own for a real machine, which needs no Java there: `beside SECONDS [THREADS [plain|early|both]]`, see also `BesideT.java`. It ends with 1 if something was wrong.
//
// All threads make the same values at the same moment, each from the ones before it, and write the same answers. A thread looks for a value without waiting. Where it finds none, it takes the lock, looks again, and puts it in: first its cells, then its class, then its number into the table. An answer takes its place by one instruction,
// from empty to taken, then come its words, and the number of the question last. So whoever finds a number has to see all that it stands for, every value has to have one number for all threads, and every question one answer.
//
// The mistakes: with `plain`, what is written last is written without a release, and read without an acquire. Only a processor that shows its writes in another order can make something wrong of it, such as ARM, and it need not. With `early`, the number comes before the rest: that has to be wrong on every machine.
// With `both`, a value that isn't found is put in without looking again: then it has two numbers.
#include <pthread.h>
#include <sched.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>
typedef uint64_t u64; typedef uint32_t u32;
enum { STEPS = 96, PLACES = 1 << 10, CELLS = 5, MOST = 64, TAKEN = 0x7fffffff };
/// The values, a table with their numbers, their hashes, and the answers: a, b, the question, the answer. With `both`, each thread can make every value once.
static u64 cells[8 + STEPS * CELLS * MOST] __attribute__((aligned(64))), runs[STEPS * MOST] __attribute__((aligned(64))), answers[4 * PLACES * 8] __attribute__((aligned(64))); static u32 forms[PLACES * 8] __attribute__((aligned(64))); static int end, n, places = PLACES;
static int threads, plain, early, twice, stop; static double seconds; static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER; static u32 found[MOST][STEPS]; static struct { u64 rounds, wrong, two, locks, pad[12]; } said[MOST];
static double now(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec + t.tv_nsec * 1e-9; }
static int arrived, phase;
/// Everybody waits for the last one, so they go on at nearly the same moment.
static void gather(void) { int p = __atomic_load_n(&phase, __ATOMIC_SEQ_CST); if (__atomic_add_fetch(&arrived, 1, __ATOMIC_SEQ_CST) == threads) { __atomic_store_n(&arrived, 0, __ATOMIC_SEQ_CST); __atomic_store_n(&phase, p + 1, __ATOMIC_SEQ_CST); } else for (int k = 0; __atomic_load_n(&phase, __ATOMIC_SEQ_CST) == p; ) if (++k > 2000) sched_yield(); }
#define meet() do { gather(); __asm__ volatile("" : : : "memory"); } while (0)
#define GET(p) __atomic_load_n(p, __ATOMIC_RELAXED)
#define PUT(p, v) __atomic_store_n(p, v, __ATOMIC_RELAXED)
static void pause_(void) { for (int i = 0; i < 200; i++) __asm__ volatile("" : : : "memory"); }
static u32 shown(u32 *p) { return plain ? __atomic_load_n(p, __ATOMIC_RELAXED) : __atomic_load_n(p, __ATOMIC_ACQUIRE); }
static void show(u32 *p, u32 v) { if (plain) __atomic_store_n(p, v, __ATOMIC_RELAXED); else __atomic_store_n(p, v, __ATOMIC_RELEASE); }
static u64 mixed(u64 a, u64 b) { u64 h = (a ^ b * 0xff51afd7ed558ccdull) * 0x9E3779B97F4A7C15ull; return h ^ h >> 32; }
/// The number of the value with these two words, or 0. A value has its class, the two words, and the number under which a hash of its words stands.
static u32 find(u64 a, u64 b, int quiet) { for (u32 q = mixed(a, b) & (places - 1), f; (f = quiet ? GET(&forms[q]) : shown(&forms[q])) != 0; q = (q + 1) & (places - 1)) if (GET(&cells[f + 1]) == a && GET(&cells[f + 2]) == b) return f; return 0; }
static u32 enter(int me, u64 a, u64 b) {
  u32 f = find(a, b, 0); if (f) return f; pthread_mutex_lock(&lock); said[me].locks++; if (!twice && (f = find(a, b, 1))) { pthread_mutex_unlock(&lock); return f; }
  f = end; end += CELLS; int k = n++; u32 q = mixed(a, b) & (places - 1); while (GET(&forms[q])) q = (q + 1) & (places - 1);
  if (early) { PUT(&cells[f + 1], a); PUT(&cells[f + 2], b); show(&forms[q], f); pause_(); } PUT(&cells[f + 1], a); PUT(&cells[f + 2], b); PUT(&cells[f + 3], (u64) k); PUT(&runs[k], mixed(b, a)); PUT(&cells[f], f); if (!early) show(&forms[q], f); pthread_mutex_unlock(&lock); return f;
}
/// The place of an answer: its number, or less than 0 for an empty one. A place that is taken is waited for.
static int look(u64 k, u64 a, u64 b) {
  for (u32 i = mixed(a ^ k, b) & (places - 1); ; i = (i + 1) & (places - 1)) { u32 *p = (u32 *) &answers[4 * i + 2], q; for (int z = 0; (q = shown(p)) == TAKEN; ) if (++z > 100) sched_yield(); if (q == 0) return -1 - (int) i; if (q == k && GET(&answers[4 * i]) == a && GET(&answers[4 * i + 1]) == b) return i; }
}
static void write_(u64 k, u64 a, u64 b, u64 v) {
  int i; u32 none; do { if ((i = look(k, a, b)) >= 0) return; none = 0; } while (!__atomic_compare_exchange_n((u32 *) &answers[4 * (-1 - i) + 2], &none, TAKEN, 0, __ATOMIC_SEQ_CST, __ATOMIC_SEQ_CST)); i = -1 - i;
  if (early) { PUT(&answers[4 * i], a); PUT(&answers[4 * i + 1], b); show((u32 *) &answers[4 * i + 2], k); pause_(); } PUT(&answers[4 * i], a); PUT(&answers[4 * i + 1], b); PUT(&answers[4 * i + 3], v); if (!early) show((u32 *) &answers[4 * i + 2], k);
}
static void *work(void *x) {
  int me = (int) (intptr_t) x; double last = now() + seconds; u64 seen = 0;
  for (u64 r = 1; ; r++) {
    meet(); if (me == 0) { memset(cells, 0, sizeof cells); memset(runs, 0, sizeof runs); memset(answers, 0, 32 * places); memset(forms, 0, 4 * places); end = 8; n = 0; __atomic_store_n(&stop, now() > last, __ATOMIC_RELAXED); } meet(); if (__atomic_load_n(&stop, __ATOMIC_RELAXED)) break;
    // The lines come into the cache of this processor before anybody writes them: then it has old values at hand.
    for (int i = 0; i < 8 + STEPS * CELLS; i += 4) seen += GET(&cells[i]); for (int i = 0; i < 4 * PLACES; i += 8) seen += GET(&answers[i]); for (int i = 0; i < STEPS; i += 4) seen += GET(&runs[i]); meet();
    u32 f = 0, g = 0; u64 h = 0; int bad = 0;
    for (int i = 0; i < STEPS; i++) {
      u64 a = f, b = (r + i) * 2654435761u ^ g; u32 v = enter(me, a, b); if (GET(&cells[v]) != v || GET(&cells[v + 1]) != a || GET(&cells[v + 2]) != b) bad = 1; else { u64 k = GET(&cells[v + 3]); if (k >= STEPS * MOST || GET(&runs[k]) != mixed(b, a)) bad = 1; }
      write_(1 + i % 3, v, i, (u64) v << 32 | 1); int p = look(1 + i % 3, v, i); if (p < 0 || GET(&answers[4 * p + 3]) != ((u64) v << 32 | 1)) bad = 1; found[me][i] = v; h ^= v; g = i & 1 ? f : v; f = v;
    }
    said[me].wrong += bad; said[me].rounds++; seen += h; meet();
    if (me == 0) { int two = n != STEPS; for (int t = 1; t < threads; t++) two |= memcmp(found[0], found[t], sizeof found[0]) != 0; int used = 0; for (int i = 0; i < places; i++) used += answers[4 * i + 2] != 0; said[0].two += two || used != STEPS; }
  }
  return (void *) (intptr_t) (seen & 1);
}
int main(int c, char **a) {
  if (c < 2) { fprintf(stderr, "beside SECONDS [THREADS [plain|early|both]]\n"); return 2; } seconds = atof(a[1]); threads = c > 2 ? atoi(a[2]) : (int) sysconf(_SC_NPROCESSORS_ONLN); if (threads > MOST) threads = MOST; if (threads < 1) threads = 1; if (c > 3) { plain = !strcmp(a[3], "plain"); early = !strcmp(a[3], "early"); twice = !strcmp(a[3], "both"); } if (twice) places *= 8;
  pthread_t t[MOST]; for (int i = 0; i < threads; i++) if (pthread_create(&t[i], 0, work, (void *) (intptr_t) i)) return 2; for (int i = 0; i < threads; i++) pthread_join(t[i], 0);
  u64 rounds = said[0].rounds, wrong = 0, locks = 0; for (int i = 0; i < threads; i++) { wrong += said[i].wrong; locks += said[i].locks; }
  printf("%d threads, %lu rounds of %d values and answers: %lu times something was missing behind a number, %lu rounds with two numbers for a value or two answers; %.0f%% of the values found without the lock\n", threads, (unsigned long) rounds, STEPS, (unsigned long) wrong, (unsigned long) said[0].two, 100 - 100.0 * locks / (rounds * STEPS * threads + 1)); return wrong || said[0].two;
}
