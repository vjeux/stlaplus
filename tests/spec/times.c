// Where the program spends its time, for Linux on x86-64: a library that is loaded in front of it and takes samples by processor time.
//
//   cc -O2 -fno-omit-frame-pointer -shared -fPIC -o times.so tests/spec/times.c
//   TIMES=FILE LD_PRELOAD=./times.so ./stla tlc2.TLC MODEL      (TIMES_EVERY=N: a sample every N microseconds, else 1,000)
//
// FILE gets addresses and nothing else, so nothing of the model. `Times.java` makes a table by kind of work of it. That one needs the names of the functions, so the program has to be built with `--symbols`.
// A sample is a line with all callers from the inside out, by the frame pointers. Code that the program has made itself and the C library have none: there the first address behind a call on the stack counts.
// For each piece of code that the program makes, a line says how many samples there were before it, where it is, and who has made it.
#define _GNU_SOURCE
#include <errno.h>
#include <link.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/syscall.h>
#include <sys/time.h>
#include <sys/uio.h>
#include <time.h>
#include <ucontext.h>
#include <unistd.h>
typedef unsigned long W;
enum { DEEP = 330, MOST = 3000000, PIECES = 20000, MAKERS = 14 };
/// The callers of each sample, and how many there are in the last word.
static W (*samples)[DEEP + 1]; static volatile long taken; static struct { long before; W from, to, by[MAKERS]; int n; } piece[PIECES]; static volatile int pieces;
/// Where the code of the program itself is, and its number, for `copy`.
static W lo, hi; static pid_t me;
/// Reads memory that may not be there.
static int copy(W from, void *to, size_t n) { struct iovec a = {to, n}, b = {(void *) from, n}; long k = syscall(SYS_process_vm_readv, me, &a, 1, &b, 1, 0); return k < 0 ? 0 : (int) k; }
/// Whether an address in the program stands behind a call: one with a distance, or through a register or memory.
static int called(W v) {
  if (v < lo + 8 || v >= hi) return 0;
  const unsigned char *p = (const unsigned char *) v;
  if (p[-5] == 0xe8 || (p[-2] == 0xff && (p[-1] & 0xf8) == 0xd0)) return 1;
  for (int n = 2; n <= 7; n++) if (p[-n] == 0xff && (p[1 - n] & 0x38) == 0x10) { int mod = p[1 - n] >> 6, far = mod == 1 ? 1 : mod == 2 ? 4 : mod == 0 && (p[1 - n] & 7) == 5 ? 4 : 0; if (mod < 3 && 2 + ((p[1 - n] & 7) == 4) + far == n) return 1; }
  return 0;
}
/// Whether a frame begins here: the frame of its caller, and an address behind a call.
static int frame(W bp, W from) { W f[2]; return bp > from && bp - from <= 1ul << 24 && !(bp & 7) && copy(bp, f, 16) == 16 && called(f[1]); }
static int walk(W *r, int n, int most, W bp) { while (n < most) { W f[2]; if ((bp & 7) || copy(bp, f, 16) != 16) break; r[n++] = f[1]; if (f[0] <= bp || f[0] - bp > 1ul << 26) break; bp = f[0]; } return n; }
/// The callers of something without frames, whose stack begins at `sp`: the first address behind a call, and from its frame on all others.
static int search(W *r, int n, int most, W sp, W *w, size_t size) {
  int z = copy(sp, w, size) / 8, j = 0; while (j < z && !called(w[j])) j++;
  if (j == z) return n;
  r[n++] = w[j];
  for (int q = j - 1; q >= 0 && q >= j - 40; q--) if (frame(w[q], sp + 8ul * j)) return walk(r, n, most, w[q]);
  return n;
}
static void hit(int s, siginfo_t *i, void *c) {
  int saved = errno; long k = __sync_fetch_and_add(&taken, 1); if (k >= MOST) return; ucontext_t *u = c; W *r = samples[k], ip = u->uc_mcontext.gregs[REG_RIP], sp = u->uc_mcontext.gregs[REG_RSP], bp = u->uc_mcontext.gregs[REG_RBP]; int n = 0; r[n++] = ip;
  static __thread W w[2048]; if (ip >= lo && ip < hi && frame(bp, sp - 1)) n = walk(r, n, DEEP, bp); else { int m = search(r, n, DEEP, sp, w, sizeof w); if (m == n + 1 && frame(bp, sp)) m = walk(r, m, DEEP, bp); n = m; } r[DEEP] = n; errno = saved;
}
/// The program calls this when it has written a piece of code.
__attribute__((noinline)) int mprotect(void *p, size_t n, int a) {
  int r = (int) syscall(SYS_mprotect, p, n, a), q; if (r || !(a & PROT_EXEC) || !samples || (q = __sync_fetch_and_add(&pieces, 1)) >= PIECES) return r; W w[256];
  piece[q].before = taken; piece[q].from = (W) p; piece[q].to = (W) p + n; piece[q].n = search(piece[q].by, 0, MAKERS, (W) __builtin_frame_address(0), w, sizeof w); return r;
}
static int own(struct dl_phdr_info *i, size_t z, void *d) { for (int k = 0; k < i->dlpi_phnum; k++) if (i->dlpi_phdr[k].p_type == PT_LOAD && (i->dlpi_phdr[k].p_flags & PF_X)) { lo = i->dlpi_addr + i->dlpi_phdr[k].p_vaddr; hi = lo + i->dlpi_phdr[k].p_memsz; } return 1; }
static void done(void) {
  static int once;
  if (once++ || !samples) return;
  struct itimerval none = {{0, 0}, {0, 0}}; setitimer(ITIMER_PROF, &none, 0); struct timespec t; clock_gettime(CLOCK_PROCESS_CPUTIME_ID, &t); FILE *f = fopen(getenv("TIMES"), "w"); if (!f) return;
  fprintf(f, "T %ld.%03ld %ld\n", (long) t.tv_sec, t.tv_nsec / 1000000, taken); for (int q = 0; q < pieces && q < PIECES; q++) { fprintf(f, "C %ld %lx %lx", piece[q].before, piece[q].from, piece[q].to); for (int j = 0; j < piece[q].n; j++) fprintf(f, " %lx", piece[q].by[j]); fputc('\n', f); }
  for (long k = 0; k < taken && k < MOST; k++) { for (W j = 0; j < samples[k][DEEP]; j++) fprintf(f, "%lx ", samples[k][j]); fputc('\n', f); } fclose(f);
}
/// The program ends with this one, and not with `exit`.
void _exit(int c) { done(); syscall(SYS_exit_group, c); for (;;); }
__attribute__((constructor)) static void begin(void) {
  if (!getenv("TIMES")) return;
  me = getpid(); dl_iterate_phdr(own, 0); void *p = mmap(0, MOST * sizeof *samples, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE, -1, 0); if (p == MAP_FAILED) return; samples = p; char *e = getenv("TIMES_EVERY"); long us = e ? atol(e) : 1000;
  struct sigaction a; memset(&a, 0, sizeof a); a.sa_sigaction = hit; a.sa_flags = SA_SIGINFO | SA_RESTART | SA_ONSTACK; sigaction(SIGPROF, &a, 0); struct itimerval t = {{0, us}, {0, us}}; setitimer(ITIMER_PROF, &t, 0); atexit(done);
}
