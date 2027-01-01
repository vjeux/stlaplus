// The blocks of memory outside of the heap, and the heap's own pages, from several threads: runtime/native/memory.c as the program has it. On Linux: cc -O2 -pthread tests/room.c runtime/native/system.c -lm -o room && ./room. On Windows a block gets its memory when somebody touches it first, so all
// of them do that at the same moment here. With `beyond` as the argument it reads a place that nobody may use, and has to be ended by the system.
#define _CRT_SECURE_NO_WARNINGS
#define __USE_MINGW_ANSI_STDIO 0
#include <stdio.h>
#include <stdlib.h>
#include "../runtime/native/memory.c"
#if defined(_WIN32)
typedef HANDLE Thread;
#define RUNS DWORD WINAPI
#define START(t, f, x) t = CreateThread(0, 0, f, x, 0, 0)
#define JOIN(t) WaitForSingleObject(t, INFINITE)
#define SWAP() SwitchToThread()
#else
#include <sched.h>
typedef pthread_t Thread;
#define RUNS void *
#define START(t, f, x) pthread_create(&t, 0, f, x)
#define JOIN(t) pthread_join(t, 0)
#define SWAP() sched_yield()
#if defined(__APPLE__)
int stla_linux_signal(int s) { return s; }
int stla_own_signal(int s) { return s; }
#endif
#endif
enum { THREADS = 8, WORDS = 1 << 16 };
static long long wrong, uses;
static int here, round_;
static uint64_t *block_;
static size_t length;
static uint64_t next(uint64_t *s) { *s ^= *s << 13; *s ^= *s >> 7; *s ^= *s << 17; return *s; }
static void meet(void) { int r = __atomic_load_n(&round_, __ATOMIC_SEQ_CST); if (__atomic_add_fetch(&here, 1, __ATOMIC_SEQ_CST) == THREADS) { here = 0; __atomic_store_n(&round_, r + 1, __ATOMIC_SEQ_CST); } else while (__atomic_load_n(&round_, __ATOMIC_SEQ_CST) == r) SWAP(); }
/// Every thread has its own word in each line of eight, writes it into places all over the block, and finds it there again.
static RUNS work(void *x) {
  size_t me = (size_t) x; uint64_t s = 88172645463325252ull + me; long long bad = 0;
  for (int k = 0; k < 60; k++) {
    if (me == 0) { length = k % 3 == 0 ? (size_t) 8 << 30 : (size_t) 1 << (13 + next(&s) % 18); block_ = k == 59 ? (uint64_t *) stla_heap() : (uint64_t *) stla_block(length); if (k == 59) length = (size_t) 1 << 28; if (!block_) { printf("no block of %llu\n", (unsigned long long) length); exit(1); } }
    meet();
    size_t lines = length / 64; uint64_t t = s;
    for (int i = 0; i < 3000; i++) { uint64_t *p = block_ + (next(&t) >> 8) % lines * 8 + me; uint64_t v = __atomic_load_n(p, __ATOMIC_RELAXED); if (v != 0 && v != me + 1) bad++; __atomic_store_n(p, me + 1, __ATOMIC_RELAXED); }
    t = s; for (int i = 0; i < 3000; i++) { if (__atomic_load_n(block_ + (next(&t) >> 8) % lines * 8 + me, __ATOMIC_RELAXED) != me + 1) bad++; }
    s = t; meet();
    if (me == 0 && k != 59) stla_leave((size_t) block_, length);
    meet();
  }
  __atomic_add_fetch(&wrong, bad, __ATOMIC_SEQ_CST); __atomic_add_fetch(&uses, 60 * 6000, __ATOMIC_SEQ_CST); return 0;
}
/// Whether this place of the heap asks for large pages (1) or for small ones (0), as Linux says; -1 where nobody knows that, or where there are none.
static int asks(char *p) {
  int r = -1;
#if defined(__linux__)
  char l[400]; unsigned long from, to; int in = 0; FILE *f = fopen("/proc/self/smaps", "r");
  while (f && fgets(l, sizeof l, f)) if (sscanf(l, "%lx-%lx ", &from, &to) == 2) in = from <= (size_t) p && (size_t) p < to; else if (in && !strncmp(l, "VmFlags:", 8)) r = strstr(l, " hg") ? 1 : strstr(l, " nh") ? 0 : -1;
  if (f) fclose(f);
#endif
  return r;
}
int main(int n, char **a) {
  if (stla_reserve((size_t) 64 << 30, (size_t) 1 << 28) || stla_commit((size_t) 1 << 28)) { printf("no heap\n"); return 1; }
  char *h = (char *) stla_heap();
  // Pages behind the first part: usable once they are named, and clean again once they are given back.
  if (stla_extend((size_t) 10 << 30, 65536)) wrong++;
  h[((size_t) 10 << 30) + 65535] = 7; if (h[((size_t) 10 << 30) + 65535] != 7 || h[(size_t) 10 << 30]) wrong++;
  if (asks(h) == 0) wrong++;
  stla_give_back((size_t) 10 << 30, 65536); if (h[((size_t) 10 << 30) + 65535]) wrong++;
  if (asks(h) == 1) wrong++;
  size_t part = stla_block(1 << 20); for (int i = 0; i < 1 << 17; i++) stla_put64(part + i * 8, 5); stla_drop(part + 65536, 131072); for (int i = 0; i < 1 << 17; i++) if (stla_get64(part + i * 8) != (i < 8192 || i >= 24576 ? 5 : 0)) wrong++;
  stla_leave(part, 1 << 20);
  if (n > 1) { printf("reading a place that nobody may use\n"); fflush(stdout); printf("%d: this must not come\n", h[((size_t) 10 << 30) + 65536 + (1 << 20)]); return 0; }
  size_t many[1200]; for (int i = 0; i < 1200; i++) { many[i] = stla_block(100000 + i); if (!many[i]) wrong++; }
  for (int i = 0; i < 1200; i++) ((char *) many[i])[99999] = (char) i; for (int i = 0; i < 1200; i++) if (((char *) many[i])[99999] != (char) i || ((char *) many[i])[5]) wrong++;
  for (int i = 0; i < 1200; i += 2) stla_leave(many[i], 100000 + i); for (int i = 0; i < 1200; i += 2) { many[i] = stla_block(100000 + i); if (((char *) many[i])[99999]) wrong++; } for (int i = 0; i < 1200; i++) stla_leave(many[i], 100000 + i);
  Thread t[THREADS]; for (size_t i = 0; i < THREADS; i++) START(t[i], work, (void *) i); for (int i = 0; i < THREADS; i++) JOIN(t[i]);
  printf("%lld uses, %lld wrong\n", uses, wrong); return wrong != 0;
}
