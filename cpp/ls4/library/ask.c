// LS4 as a part of another program. A question comes as tokens (see nextTold in Trp2Spec.cc), not as a text, and no process is started for it. It runs on the thread that asks.
//
// All that LS4 knows lies in one piece of memory, which every function of the port gets. So questions on several threads share nothing.
//
// Outside of a question this is the program `ls4`, and what stands under "the system" does what its name says.
#if !defined(_GNU_SOURCE)
#define _GNU_SOURCE
#endif
#include <errno.h>
#include <setjmp.h>
#include <signal.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <sys/mman.h>
#include <unistd.h>
#if !defined(MAP_NORESERVE)
#define MAP_NORESERVE 0
#endif

// runtime/exports.blood: the memory and its length come first.
void ls4x_open(uint8_t *, size_t, uint64_t);
void ls4x_run(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t ls4x_limit(uint8_t *, size_t);

/// Nothing lies below this place, see mem.blood. A word of library.blood: where the stack begins.
enum { LOW = 16384, STACK = LOW + 120 };
/// If the program has a limit for its addresses (`ulimit -v`): as many of them as one question may have. If not, all ones.
static size_t share = SIZE_MAX;
void ls4x_share(size_t n) { share = n; }
static size_t least(size_t a, size_t b) { return a < b ? a : b; }
/// The place for locals that have an address.
static size_t room(void) { return least((size_t) 256 << 20, share / 16 & ~(size_t) 65535); }

/// What has been printed, and where to go when LS4 ends itself.
typedef struct Asked { char *said; size_t n, room; int errors; sigjmp_buf end; } Asked;
static __thread Asked *mine;

// ---------------------------------------------------------------- the system, as LS4 sees it

int64_t ls4x_write(int32_t fd, const uint8_t *b, size_t n) {
  Asked *q = mine;
  if (!q || fd != 1) return write(q && fd == 2 ? q->errors : fd, b, n);
  if (q->n + n + 1 > q->room) {
    char *s = realloc(q->said, 2 * (q->n + n) + 64);
    if (!s) return errno = ENOSPC, -1;
    q->said = s;
    q->room = 2 * (q->n + n) + 64;
  }
  memcpy(q->said + q->n, b, n);
  q->n += n;
  return (int64_t) n;
}
/// If this thread has a question, that is over. The program around this one can call it, too, when something happens that must not.
void ls4x_over(void) { if (mine) siglongjmp(mine->end, 1); }
void ls4x_exit(int32_t code) { ls4x_over(); _exit(code); }
void ls4x_abort(void) { ls4x_over(); abort(); }
uint64_t ls4x_signal(int32_t n, uint64_t handler) { return mine ? 0 : (uint64_t) (uintptr_t) signal(n, (void (*)(int)) (uintptr_t) handler); }

// ---------------------------------------------------------------- a question

static size_t machine(void) {
#if defined(__APPLE__)
  return (size_t) sysconf(200) * (size_t) sysconf(_SC_PAGESIZE);
#else
  return (size_t) sysconf(_SC_PHYS_PAGES) * (size_t) sysconf(_SC_PAGESIZE);
#endif
}
/// Puts bytes above the stack of the next call, which begins below them.
static uint64_t hand(uint8_t *m, const void *from, size_t n) {
  uint64_t at;
  memcpy(&at, m + STACK, 8);
  at = (at - n) & ~15ull;
  memcpy(m + at, from, n);
  memcpy(m + STACK, &at, 8);
  return at;
}

/// Gives back what LS4 prints, to be freed, and its length in `n`. `errors` is the descriptor for its error output. `limit` is the one of `work_limit`, 0 for none. `place` is told where that lies while LS4 runs, and 0 when it doesn't any more: whoever writes 1 there
/// from another thread makes LS4 give up.
char *ls4x_ask(const uint8_t *tokens, size_t tokens_n, const char *names, size_t names_n, uint64_t limit, int errors, void (*place)(void *, uint64_t *), void *who, size_t *n) {
  static const char none[] = "ls4: out of memory\n";
  Asked q = {.errors = errors};
  uint8_t *volatile m = 0;
  size_t size = least(machine() / 4 * 3, share / 8 * 5) >> 20 << 20;
  for (; size > 2 * room(); size = size / 2 >> 20 << 20) {
    uint8_t *p = mmap(0, size, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE, -1, 0);
    if (p != MAP_FAILED) { m = p; break; }
  }
  mine = &q;
  if (!m) ls4x_write(1, (const uint8_t *) none, sizeof none - 1);
  else {
    // The first page is forbidden, so an access through a null pointer ends the program. Pages can be larger, 64 KB on some machines with ARM.
    if (sysconf(_SC_PAGESIZE) <= LOW) mprotect(m, LOW, PROT_NONE);
#if defined(MADV_DONTDUMP)
    madvise(m, size, MADV_DONTDUMP);
#endif
    if (!sigsetjmp(q.end, 0)) {
      ls4x_open(m, size, room());
      uint64_t t = hand(m, tokens, tokens_n), k = hand(m, names, names_n);
      uint64_t *l = (uint64_t *) (m + ls4x_limit(m, size));
      *l = limit;
      if (place) place(who, l);
      ls4x_run(m, size, t, k);
    }
    if (place) place(who, 0);
    munmap(m, size);
  }
  mine = 0;
  *n = q.n;
  return q.said;
}
