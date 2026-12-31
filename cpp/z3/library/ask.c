// Z3 as a part of another program. A question comes as tokens (see scan_told in smt2scanner.cpp), not as a text in a file, and no process is started for it: it runs on a thread of its own.
//
//   z3x_start   begins with a question. It gives back the question, and a descriptor: out of that comes what Z3 writes to its error output, and its end when Z3 is done.
//   z3x_answer  what Z3 has written to its standard output, when it is done. The question is over then.
//   z3x_stop    nobody wants the answer. Z3 ends as soon as it counts its work the next time, see g_work_limit. The question is over at once.
//
// All that Z3 knows lies in one piece of memory, which every function of the port gets. So each question has a Z3 of its own, and they share nothing. What Z3 does before it reads the first declaration is the same for each
// question. It is done once, and each question gets a copy of that memory. There are no addresses in it that would be wrong in the copy, only places in the memory.
//
// If nobody has asked a question on this thread, this is the program `z3`, and what stands under "the system" does what its name says.
#if !defined(_GNU_SOURCE)
#define _GNU_SOURCE
#endif
#include <errno.h>
#include <fcntl.h>
#include <pthread.h>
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
void z3x_open(uint8_t *, size_t, uint64_t);
void z3x_begin(uint8_t *, size_t);
void z3x_ask(uint8_t *, size_t, uint64_t, uint64_t, int32_t);
uint64_t z3x_limit(uint8_t *, size_t);

/// Nothing lies below this place, see mem.blood. Two words of the C library and of library.blood: where the heap ends, and where the stack begins.
enum { LOW = 16384, HEAP_END = LOW + 96, STACK = LOW + 120 };
static size_t least(size_t a, size_t b) { return a < b ? a : b; }
/// If the program has a limit for its addresses (`ulimit -v`): as many of them as one question may have. If not, all ones.
static size_t share = SIZE_MAX;
/// The place for locals that have an address. As much as in the program `z3`, but it only takes memory for what is used. It is the same for all questions, because each begins with a copy of the same memory.
static size_t room = 256 << 20;
void z3x_share(size_t n) {
  if (share == SIZE_MAX) room = least(room, n / 16 & ~(size_t) 65535);
  share = n;
}
/// The thread's own stack. C++ gets by with 8 MB. The frames here are larger. The C library keeps the one of the thread that ended last for a while, so there can be two for each question.
static size_t frames(void) { return least((size_t) 1 << 30, share / 8 & ~(size_t) 65535); }

typedef struct Question {
  pthread_mutex_t lock;
  /// The variable g_work_limit in the memory of this question, while it has one.
  uint64_t *limit;
  /// How many still use this: the thread, and whoever asked.
  int users, stopped, statistics, out;
  uint64_t work;
  uint8_t *tokens;
  char *names;
  size_t tokens_n, names_n;
  char *said;
  size_t said_n, said_room;
  uint8_t *mem;
  size_t size;
  int getting;
  sigjmp_buf end;
} Question;
static __thread Question *mine;

static void drop(Question *q) {
  pthread_mutex_lock(&q->lock);
  int n = --q->users;
  pthread_mutex_unlock(&q->lock);
  if (n) return;
  pthread_mutex_destroy(&q->lock);
  free(q->tokens);
  free(q->names);
  free(q->said);
  free(q);
}

// ---------------------------------------------------------------- the system, as Z3 sees it

int64_t z3x_write(int32_t fd, const uint8_t *b, size_t n) {
  Question *q = mine;
  if (!q || fd != 1) return write(q && fd == 2 ? q->out : fd, b, n);
  if (q->said_n + n + 1 > q->said_room) {
    char *s = realloc(q->said, 2 * (q->said_n + n) + 64);
    if (!s) return errno = ENOSPC, -1;
    q->said = s;
    q->said_room = 2 * (q->said_n + n) + 64;
  }
  memcpy(q->said + q->said_n, b, n);
  q->said_n += n;
  return (int64_t) n;
}
/// If this thread has a question, that is over. The program around this one can call it, too, when something happens that must not.
void z3x_over(void) { if (mine) siglongjmp(mine->end, 1); }
void z3x_exit(int32_t code) { z3x_over(); _exit(code); }
void z3x_abort(void) { z3x_over(); abort(); }
uint64_t z3x_signal(int32_t n, uint64_t handler) { return mine ? 0 : (uint64_t) (uintptr_t) signal(n, (void (*)(int)) (uintptr_t) handler); }

// ---------------------------------------------------------------- memory

static size_t machine(void) {
#if defined(__APPLE__)
  return (size_t) sysconf(200) * (size_t) sysconf(_SC_PAGESIZE);
#else
  return (size_t) sysconf(_SC_PHYS_PAGES) * (size_t) sysconf(_SC_PAGESIZE);
#endif
}
/// Addresses for three quarters of the machine's memory, or for as much as there is. The first page is forbidden, so an access through a null pointer ends the program.
static uint8_t *addresses(size_t *size) {
  for (size_t n = least(machine() / 4 * 3, share / 8 * 5) >> 20 << 20; n > 2 * room; n = n / 2 >> 20 << 20) {
    uint8_t *m = mmap(0, n, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE, -1, 0);
    if (m == MAP_FAILED) continue;
    if (sysconf(_SC_PAGESIZE) <= LOW) mprotect(m, LOW, PROT_NONE); // pages can be larger, 64 KB on some machines with ARM
#if defined(MADV_DONTDUMP)
    madvise(m, n, MADV_DONTDUMP);
#endif
    *size = n;
    return m;
  }
  return 0;
}
static uint64_t word(const uint8_t *m, size_t at) { uint64_t v; memcpy(&v, m + at, 8); return v; }

/// A Z3 that is ready for a question: the parts of its memory that are not zero. `at` and `n` say where each goes, `bytes` has them one behind the other.
typedef struct Ready { struct Part { size_t at, n; } *parts; int count; uint8_t *bytes; int state; } Ready;
/// Before the first command, and behind `(set-logic UFNIA)`.
static Ready ready[2];
static pthread_mutex_t getting = PTHREAD_MUTEX_INITIALIZER;
enum { PIECE = 4096 };
static int zero(const uint8_t *p, size_t n) { for (size_t i = 0; i < n; i += 8) if (word(p, i)) return 0; return 1; }
static void add(Ready *r, const uint8_t *m, size_t from, size_t end, size_t *total) {
  for (size_t p = from; p < end; ) {
    size_t e = p;
    while (e < end && !zero(m + e, PIECE)) e += PIECE;
    if (e > p) { r->parts = realloc(r->parts, (size_t) (r->count + 1) * sizeof *r->parts); r->parts[r->count++] = (struct Part) {p, e - p}; *total += e - p; }
    p = e + PIECE;
  }
}
/// Puts bytes above the stack of the next call, which begins below them.
static uint64_t hand(uint8_t *m, const void *from, size_t n) {
  uint64_t at = (word(m, STACK) - n) & ~15ull;
  memcpy(m + at, from, n);
  memcpy(m + STACK, &at, 8);
  return at;
}
/// The tokens of `(set-logic UFNIA)`, with which nearly all questions begin, and its names.
static const uint8_t LOGIC[] = {0, 1, 5, 4};
static const char LOGIC_NAMES[] = "set-logic\0UFNIA";

static void get_ready(uint8_t *m, size_t size, int with_logic) {
  z3x_open(m, size, room);
  uint64_t top = word(m, STACK);
  z3x_begin(m, size);
  if (with_logic) {
    uint8_t t[sizeof LOGIC + 1];
    memcpy(t, LOGIC, sizeof LOGIC);
    t[sizeof LOGIC] = 8;
    uint64_t a = hand(m, t, sizeof t), b = hand(m, LOGIC_NAMES, sizeof LOGIC_NAMES);
    z3x_ask(m, size, a, b, 1);
    memcpy(m + STACK, &top, 8);
  }
  Ready *r = ready + with_logic;
  size_t total = 0, end = word(m, HEAP_END);
  add(r, m, LOW, ((top - room) | (PIECE - 1)) + 1, &total);
  add(r, m, top & ~(size_t) (PIECE - 1), (end | (PIECE - 1)) + 1, &total);
  r->bytes = malloc(total);
  size_t k = 0;
  for (int i = 0; i < r->count; i++) { memcpy(r->bytes + k, m + r->parts[i].at, r->parts[i].n); k += r->parts[i].n; }
}

// ---------------------------------------------------------------- a question

/// Everything that can end in the middle, by `exit`.
static void ask(Question *q) {
  int logic = q->tokens_n > sizeof LOGIC && !memcmp(q->tokens, LOGIC, sizeof LOGIC) && q->names_n >= sizeof LOGIC_NAMES && !memcmp(q->names, LOGIC_NAMES, sizeof LOGIC_NAMES);
  Ready *r = ready + logic;
  pthread_mutex_lock(&getting);
  q->getting = 1;
  if (!r->state && (q->mem = addresses(&q->size))) {
    get_ready(q->mem, q->size, logic);
    munmap(q->mem, q->size);
    r->state = 1;
  }
  q->getting = 0;
  pthread_mutex_unlock(&getting);
  uint8_t *m = q->mem = r->state ? addresses(&q->size) : 0;
  if (!m) { static const char s[] = "(error \"out of memory\")\n"; z3x_write(1, (const uint8_t *) s, sizeof s - 1); return; }
  const uint8_t *b = r->bytes;
  for (int i = 0; i < r->count; b += r->parts[i++].n) memcpy(m + r->parts[i].at, b, r->parts[i].n);
  uint64_t *limit = (uint64_t *) (m + z3x_limit(m, q->size));
  if (q->work) *limit = q->work;
  pthread_mutex_lock(&q->lock);
  if (q->stopped) *limit = 0;
  q->limit = limit;
  pthread_mutex_unlock(&q->lock);
  // The first command was already done.
  size_t skip = logic ? sizeof LOGIC : 0;
  uint64_t t = hand(m, q->tokens + skip, q->tokens_n - skip), n = hand(m, q->names, q->names_n);
  z3x_ask(m, q->size, t, n, q->statistics ? 2 : 0);
}
static void *run(void *a) {
  Question *q = a;
  mine = q;
  if (!sigsetjmp(q->end, 0)) ask(q);
  mine = 0;
  if (q->getting) pthread_mutex_unlock(&getting);
  pthread_mutex_lock(&q->lock);
  q->limit = 0;
  pthread_mutex_unlock(&q->lock);
  if (q->mem) munmap(q->mem, q->size);
  close(q->out);
  drop(q);
  return 0;
}

/// The program around this one has threads for questions, which it uses again and again: a function that runs something on one of them, and answers whether that failed.
static int (*threads)(void *(*)(void *), void *, size_t, size_t *);
void z3x_threads(int (*f)(void *(*)(void *), void *, size_t, size_t *)) { threads = f; }
/// Without that, each question has a new one.
static int own_thread(Question *q) {
  // Signals are for the threads of the program around this one. Those that a mistake of this thread brings come here all the same.
  sigset_t all, old;
  sigfillset(&all);
  sigdelset(&all, SIGSEGV);
  sigdelset(&all, SIGBUS);
  sigdelset(&all, SIGFPE);
  sigdelset(&all, SIGILL);
  sigdelset(&all, SIGTRAP);
  sigdelset(&all, SIGABRT);
  pthread_sigmask(SIG_BLOCK, &all, &old);
  pthread_attr_t a;
  pthread_attr_init(&a);
  pthread_attr_setdetachstate(&a, PTHREAD_CREATE_DETACHED);
  pthread_t t;
  int e = EAGAIN;
  for (size_t n = frames(); e && n >= 8 << 20; n /= 2) if (!pthread_attr_setstacksize(&a, n)) e = pthread_create(&t, &a, run, q);
  pthread_attr_destroy(&a);
  pthread_sigmask(SIG_SETMASK, &old, 0);
  return e;
}
/// `work` is the limit in units of g_work, 0 for none. Gives back 0 if there is no thread to be had.
Question *z3x_start(const uint8_t *tokens, size_t tokens_n, const char *names, size_t names_n, uint64_t work, int32_t statistics, int32_t *fd) {
  Question *q = calloc(1, sizeof *q);
  int p[2];
  if (!q) return 0;
#if defined(__linux__)
  if (pipe2(p, O_CLOEXEC)) return free(q), (Question *) 0;
#else
  if (pipe(p)) return free(q), (Question *) 0;
  fcntl(p[0], F_SETFD, FD_CLOEXEC);
  fcntl(p[1], F_SETFD, FD_CLOEXEC);
#endif
  pthread_mutex_init(&q->lock, 0);
  q->users = 2;
  q->work = work;
  q->statistics = statistics;
  q->out = p[1];
  q->tokens = malloc(q->tokens_n = tokens_n);
  q->names = malloc(q->names_n = names_n);
  memcpy(q->tokens, tokens, tokens_n);
  memcpy(q->names, names, names_n);
  int e = threads ? threads(run, q, frames(), 0) : own_thread(q);
  if (e) {
    close(p[0]);
    close(p[1]);
    q->users = 1;
    drop(q);
    return 0;
  }
  *fd = p[0];
  return q;
}
void z3x_stop(Question *q) {
  pthread_mutex_lock(&q->lock);
  q->stopped = 1;
  if (q->limit) __atomic_store_n(q->limit, 0, __ATOMIC_RELAXED);
  pthread_mutex_unlock(&q->lock);
  drop(q);
}
/// Its length; `to` gets as much of it as fits.
size_t z3x_length(const Question *q) { return q->said_n; }
void z3x_answer(Question *q, char *to) { if (q->said_n) memcpy(to, q->said, q->said_n); drop(q); }
