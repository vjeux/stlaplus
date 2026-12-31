// The functions of the system that sys.blood names. On every system they take and give the numbers of Linux on x86-64: flags, errors, and the places in structures. So nothing else in the program has to know where it
// runs. What the TLA+ tools need as well comes from their file, with names that begin with `stla_`; the others are here and begin with `sm_`.
#if __has_include("../../runtime/native/system.c")
#include "../../runtime/native/system.c"
#else
// A part of another program, which has that file already.
#define _GNU_SOURCE
#include <errno.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>
#if defined(__APPLE__)
#include <sys/sysctl.h>
#endif
typedef struct { uint64_t dev, ino, nlink; uint32_t mode, uid, gid, pad; uint64_t rdev; int64_t size, blksize, blocks; struct timespec atime, mtime, ctime; int64_t rest[3]; } Stat;
int stla_open(const char *, int, uint32_t), stla_close(int), stla_stat(const char *, Stat *), stla_lstat(const char *, Stat *), stla_fstat(int, Stat *), stla_access(const char *, int);
int64_t stla_read(int, void *, size_t), stla_write(int, const void *, size_t), stla_lseek(int, int64_t, int);
#define said(r) (r)
#endif
#include <pthread.h>
#if defined(__linux__)
#include <malloc.h>
#endif
#include <setjmp.h>
#include <sys/mman.h>
#include <sys/resource.h>
#if defined(__linux__)
#include <sys/sendfile.h>
#endif
#include <sys/stat.h>

// ---------------------------------------------------------------- a question of the program around this one

// Isabelle can be a part of another program, which gives it a theory as a text in memory. Then no process is started and no file is read, but for the saved state the first time.
//
//   isax_ask    answers a question on the thread that calls. It gives back what Isabelle prints, to be freed
//   isax_stop   nobody wants to know any more: `isax_ask` comes back soon
//   isax_over   is for the program around this one, when Blood's runtime wants to end it: if that comes from a thread of a question, only the question ends, and this doesn't come back
//
// Outside of a question this is a program of its own, and all of these functions do what their names say.

/// All threads of a program, or of a question. `run` is called on each with its number; -1 is the thread that called `sm_threads`, and with -2 all others are told to end.
typedef struct Crew {
  int (*run)(int, void *);
  void *with;
  pthread_mutex_t lock;
  pthread_cond_t ended;
  int alive;
  struct Asked *asked;
} Crew;
/// What all threads of a question share.
typedef struct Asked {
  /// For what is written, and for the last two. A thread can wait in the first for whoever reads what is shown, and stopping it must not wait for that.
  pthread_mutex_t lock, gate;
  /// The theory, and the name of the file, without its folder, that Isabelle believes it reads. Without a text it really is one.
  const char *file, *text;
  size_t text_n;
  /// How far it is read. There is one stream for it at a time, with this number.
  size_t at;
  char *said;
  size_t said_n, said_room;
  /// Where errors go, and everything else, too, if somebody wants to see it as it comes.
  int errors, shown;
  int code, over, stopped;
  /// Something happened in it that must not.
  int broken;
  Crew *crew;
  /// Its memory, as the system gave it, the first word that is used, and whether another question can have it.
  void *memory;
  size_t memory_n;
  uint32_t *words;
  int clean;
} Asked;
/// A number that no file has, and that ML can hold: it has 31 bits for a number, with the sign.
enum { TEXT = 1 << 29 };
static _Thread_local Asked *asked;
/// Where this thread goes on when it has to end in the middle of something, and whether that is because something broke.
static _Thread_local sigjmp_buf *way_out;
static _Thread_local int broken;

/// An address and a length, as Blood has them in a view of memory. The caller reads it at once.
typedef struct { void *at; size_t n; } View;
/// The memory of the program, or of this question, begins at such an address: then it can have large pages.
enum { LARGE = 1 << 21 };
static _Thread_local uint32_t *words;
/// The same for a program of its own.
static uint32_t *own_words;
/// Memory of questions that are over, for the next ones: as many as were asked at a time, but not more than these.
enum { KEPT = 8 };
static struct { void *p; size_t n; } kept[KEPT];
static int kept_n;
static pthread_mutex_t keeping = PTHREAD_MUTEX_INITIALIZER;
static void *old_memory(size_t n) {
  void *p = 0;
  pthread_mutex_lock(&keeping);
  for (int i = kept_n; asked && !p && i-- > 0; ) if (kept[i].n == n) { p = kept[i].p; kept[i] = kept[--kept_n]; }
  pthread_mutex_unlock(&keeping);
  return p;
}
/// With `ulimit -v` the addresses are for others then.
static int keep_memory(void *p, size_t n) {
  struct rlimit l;
  if (getrlimit(RLIMIT_AS, &l) || l.rlim_cur != RLIM_INFINITY) return 0;
  pthread_mutex_lock(&keeping);
  int ok = kept_n < KEPT;
  if (ok) { kept[kept_n].p = p; kept[kept_n++].n = n; }
  pthread_mutex_unlock(&keeping);
  return ok;
}
/// With `ulimit -v`: how many bytes the memory of a question can have. The program around this one says it.
static size_t share = SIZE_MAX;
void isax_share(size_t n) { share = n; }
/// How many bytes of addresses there may be for the memory. If nobody has said it, a third of what the process can have is for the stacks.
uint64_t sm_room(void) {
  struct rlimit l;
  if (asked && share != SIZE_MAX) return share;
  if (getrlimit(RLIMIT_AS, &l) || l.rlim_cur == RLIM_INFINITY) return SIZE_MAX;
#if defined(__GLIBC__)
  // Otherwise each thread takes 64 MB of addresses for its small pieces.
  mallopt(M_ARENA_MAX, 1);
#endif
  return l.rlim_cur / 3 * 2;
}
int sm_memory(uint64_t n) {
  n += LARGE;
  char *p = old_memory(n);
  int is_new = !p;
  if (is_new) p = mmap(0, n, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE, -1, 0);
  if (p == MAP_FAILED) return 0;
  words = (uint32_t *) (((uintptr_t) p + LARGE - 1) & ~(uintptr_t) (LARGE - 1));
  if (asked) { asked->memory = p; asked->memory_n = n; asked->words = words; } else own_words = words;
#if defined(MADV_HUGEPAGE)
  if (is_new) madvise(words, n - LARGE, MADV_HUGEPAGE);
#endif
  return 1;
}
/// Zeros again. Answers whether that worked.
static int forget(uint32_t *from, uint32_t *to) {
  size_t n = (size_t) ((char *) to - (char *) from);
#if defined(__APPLE__)
  // `madvise` leaves the old words there.
  return mmap(from, n, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE | MAP_FIXED, -1, 0) != MAP_FAILED;
#else
  return !madvise(from, n, MADV_DONTNEED);
#endif
}
void sm_again(uint64_t from, uint64_t to, uint64_t rest) {
  if (!asked) return;
  uint32_t *w = asked->words;
  asked->clean = forget(w + from, w + to) && forget(w + rest, (uint32_t *) ((char *) asked->memory + asked->memory_n));
}
const View *sm_piece(uint64_t at, uint64_t n) { static _Thread_local View v; v = (View) {words + at, n}; return &v; }

/// The saved state, for all questions, and some numbers that belong to it. It is a file in memory, and each question sees its whole pages in its own memory: the system copies one when somebody writes into it, which happens to few of them.
/// Where there are no such files, each question gets a copy.
static _Atomic int has_state;
static int state_file = -1;
static char *state;
static uint32_t *tables;
static size_t state_n, tables_n;
enum { BEFORE = 65536 };
static size_t whole_pages(size_t n) { return n / 65536 * 65536; }
static int read_at(int fd, char *to, size_t n, off_t at) {
  while (n) {
    ssize_t k = pread(fd, to, n, at);
    if (k < 0 && errno == EINTR) continue;
    if (k <= 0) return 0;
    to += k; n -= (size_t) k; at += k;
  }
  return 1;
}
static pthread_mutex_t loading = PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t loaded = PTHREAD_COND_INITIALIZER;
static int loads;
/// Waits for the state if another question is reading it. Answers whether this one has to do that.
static int has_to_load(void) {
  if (has_state) return 0;
  pthread_mutex_lock(&loading);
  while (!has_state && loads) pthread_cond_wait(&loaded, &loading);
  int mine = !has_state;
  if (mine) loads = 1;
  pthread_mutex_unlock(&loading);
  return mine;
}
static void done_loading(void) {
  pthread_mutex_lock(&loading);
  loads = 0;
  pthread_cond_broadcast(&loaded);
  pthread_mutex_unlock(&loading);
}
/// All of the state, or what is behind the whole pages if these are in the file.
static int copy_state(int fd, size_t n) {
  size_t whole = 0;
#if defined(__linux__)
  int m = memfd_create("isabelle", MFD_CLOEXEC);
  off_t at = BEFORE;
  whole = whole_pages(n);
  for (size_t left = whole; m >= 0 && left; ) {
    ssize_t k = sendfile(m, fd, &at, left);
    if (k < 0 && errno == EINTR) continue;
    if (k <= 0) { close(m); m = -1; } else left -= (size_t) k;
  }
  if (m < 0) whole = 0;
  state_file = m;
#endif
  state = malloc(n - whole);
  if (state && read_at(fd, state, n - whole, (off_t) (BEFORE + whole))) { state_n = n; return 1; }
  if (state_file >= 0) close(state_file);
  state_file = -1;
  free(state);
  return 0;
}
void sm_place(void) {
  size_t whole = state_file < 0 ? 0 : whole_pages(state_n);
  char *to = (char *) asked->words;
  if (whole && mmap(to, whole, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_FIXED, state_file, 0) == MAP_FAILED && !read_at(state_file, to, whole, 0)) abort();
  memcpy(to + whole, state, state_n - whole);
}
int sm_load(int fd, uint64_t n) {
  struct stat s;
  if (fstat(fd, &s) || (uint64_t) s.st_size < BEFORE + n * 4) return 0;
  if (!asked) return read_at(fd, (char *) own_words, n * 4, BEFORE);
  if (!copy_state(fd, n * 4)) return 0;
  sm_place();
  return 1;
}
void sm_keep(const uint32_t *t, size_t n) {
  if (!asked) return;
  tables = malloc(n * 4);
  if (!tables) return;
  memcpy(tables, t, n * 4);
  tables_n = n;
  has_state = 1;
  done_loading();
}
/// The folder in which the program works is not for a question to change.
int sm_chdir(const char *path) { if (asked) return errno = 1, -1; return (int) said(chdir(path)); }

static int theory(const char *path) { const char *n = strrchr(path, '/'); return asked && asked->text && !strcmp(n ? n + 1 : path, asked->file); }
static int like(uint32_t mode, size_t size, Stat *o) { memset(o, 0, sizeof *o); o->nlink = 1; o->mode = mode; o->size = (int64_t) size; o->blksize = 4096; return 0; }
static int text_stat(Stat *o) { return like(0100600, asked->text_n, o); }
/// The streams of the program around this one are not for a question: its input is empty, and the others are like pipes.
static int own_stream(int fd) { return asked && fd >= 0 && fd <= 2; }
int sm_open(const char *path, int flags, uint32_t mode) { if (theory(path)) { asked->at = 0; return TEXT; } return stla_open(path, flags, mode); }
int sm_close(int fd) { return fd == TEXT ? 0 : stla_close(fd); }
int64_t sm_read(int fd, void *b, size_t n) {
  if (own_stream(fd)) return 0;
  if (fd != TEXT) return stla_read(fd, b, n);
  Asked *q = asked;
  if (n > q->text_n - q->at) n = q->text_n - q->at;
  memcpy(b, q->text + q->at, n);
  q->at += n;
  return (int64_t) n;
}
int64_t sm_lseek(int fd, int64_t at, int whence) {
  if (own_stream(fd)) return errno = 29, -1;
  if (fd != TEXT) return stla_lseek(fd, at, whence);
  int64_t to = at + (whence == 0 ? 0 : (int64_t) (whence == 1 ? asked->at : asked->text_n));
  if (to < 0 || to > (int64_t) asked->text_n) return errno = 22, -1;
  return (int64_t) (asked->at = (size_t) to);
}
int sm_stat(const char *path, Stat *o) { return theory(path) ? text_stat(o) : stla_stat(path, o); }
int sm_lstat(const char *path, Stat *o) { return theory(path) ? text_stat(o) : stla_lstat(path, o); }
int sm_fstat(int fd, Stat *o) { return own_stream(fd) ? like(0010600, 0, o) : fd == TEXT ? text_stat(o) : stla_fstat(fd, o); }
int sm_access(const char *path, int mode) { return theory(path) ? 0 : stla_access(path, mode); }
/// What Isabelle prints is the answer, in the order in which its threads print it. After its end nothing counts any more, as with a process.
int64_t sm_write(int fd, const void *b, size_t n) {
  Asked *q = asked;
  if (!q || (fd != 1 && fd != 2)) return stla_write(fd, b, n);
  pthread_mutex_lock(&q->lock);
  int64_t r = (int64_t) n;
  if (q->over) ;
  else if (fd == 2 || q->shown) r = stla_write(q->errors, b, n);
  else {
    if (q->said_n + n + 1 > q->said_room) {
      char *s = realloc(q->said, 2 * (q->said_n + n) + 64);
      if (s) { q->said = s; q->said_room = 2 * (q->said_n + n) + 64; } else { errno = 12; r = -1; }
    }
    if (r >= 0) { memcpy(q->said + q->said_n, b, n); q->said_n += n; }
  }
  pthread_mutex_unlock(&q->lock);
  return r;
}
/// The end of the process, or of the question: then this comes back, and the first one who calls it says how it ended.
void sm_exit(int code) {
  Asked *q = asked;
  if (!q) exit(code);
  pthread_mutex_lock(&q->lock);
  if (!q->over) { q->over = 1; q->code = code; }
  pthread_mutex_unlock(&q->lock);
}
/// Ends this thread, in the middle of whatever it does.
void sm_leave(void) { if (way_out) siglongjmp(*way_out, 1); }
void isax_over(void) { if (asked) { sm_exit(101); asked->broken = broken = 1; sm_leave(); } }
void isax_stop(void *question) {
  Asked *q = question;
  pthread_mutex_lock(&q->gate);
  q->stopped = 1;
  if (q->crew) q->crew->run(-2, q->crew->with);
  pthread_mutex_unlock(&q->gate);
}
/// start.blood
void isabelle_question(const uint32_t *tables, size_t tables_n, const uint8_t *args, size_t args_n, const uint8_t *vars, size_t vars_n, uint32_t threads);
/// `args` and `vars` are Isabelle's arguments and its environment, each with a zero at its end. The first question reads the state from the file that the arguments name, and others wait for that. `threads` is how many threads of ML there may be,
/// 0 for as many as the options say. What there is for `isax_stop` goes to `place`, together with `who`, and nothing when it is over.
char *isax_ask(const char *file, const char *text, size_t text_n, const char *args, size_t args_n, const char *vars, size_t vars_n, uint32_t threads, int errors, int shown, void (*place)(void *, void *), void *who, size_t *n, int *code) {
  Asked q = {.lock = PTHREAD_MUTEX_INITIALIZER, .gate = PTHREAD_MUTEX_INITIALIZER, .file = file, .text = text, .text_n = text_n, .errors = errors, .shown = shown, .code = 1};
  sigjmp_buf here;
  int load = has_to_load();
  asked = &q;
  if (place) place(who, &q);
  way_out = &here;
  if (!sigsetjmp(here, 0)) isabelle_question(tables, load ? 0 : tables_n, (const uint8_t *) args, args_n, (const uint8_t *) vars, vars_n, threads);
  way_out = 0;
  broken = 0;
  if (place) place(who, 0);
  asked = 0;
  if (load && !has_state) done_loading();
  if (q.memory && !(q.clean && !q.broken && keep_memory(q.memory, q.memory_n))) munmap(q.memory, q.memory_n);
  pthread_mutex_destroy(&q.lock);
  pthread_mutex_destroy(&q.gate);
  *n = q.said_n;
  *code = q.code;
  return q.said;
}
/// Seconds and microseconds of the program: its own and those of the system for it.
int sm_getrusage(int who, int64_t *o) {
  struct rusage u;
  // A question has one thread, and the others belong to other questions.
  if (asked && !asked->shown) {
    struct timespec t = {0, 0};
    clock_gettime(CLOCK_THREAD_CPUTIME_ID, &t);
    o[0] = t.tv_sec; o[1] = t.tv_nsec / 1000; o[2] = o[3] = 0;
    return 0;
  }
  int r = getrusage(RUSAGE_SELF, &u);
  if (r) return (int) said(r);
  o[0] = u.ru_utime.tv_sec; o[1] = u.ru_utime.tv_usec; o[2] = u.ru_stime.tv_sec; o[3] = u.ru_stime.tv_usec;
  return 0;
}
/// How many cores the machine has, if the system says so and not a file.
int sm_cores(void) {
#if defined(__APPLE__)
  int k = 0;
  size_t n = sizeof k;
  return sysctlbyname("hw.physicalcpu", &k, &n, 0, 0) ? 0 : k;
#else
  return 0;
#endif
}
/// Nobody needs what is between these two addresses any more: the system can have the memory back.
void sm_give_back(uint64_t from, uint64_t to) {
  uint64_t page = (uint64_t) sysconf(_SC_PAGESIZE);
  from = (from + page - 1) / page * page;
  to = to / page * page;
#if defined(__APPLE__)
  if (from < to) madvise((void *) (uintptr_t) from, to - from, MADV_FREE);
#else
  if (from < to) madvise((void *) (uintptr_t) from, to - from, MADV_DONTNEED);
#endif
}

// ---------------------------------------------------------------- stacks

// Code that was ML is deeply recursive: some theories need more than 40 MB. So the threads are made here and not by Blood, whose own have 8 MB each.

/// The lowest part of a stack cannot be used, so that its end is an error and not other memory.
enum { GUARD = 65536, THREADS = 64 };

static _Thread_local Crew *crew;
typedef struct Start { Crew *crew; int id; } Start;

static void work(Crew *c, int id) {
  sigjmp_buf here;
  crew = c;
  asked = c->asked;
  if (!sigsetjmp(here, 0)) { way_out = &here; c->run(id, c->with); }
  way_out = 0;
  // The others don't know it yet.
  if (broken) { broken = 0; c->run(-2, c->with); }
}
static void *begin(void *x) {
  Start s = *(Start *) x;
  free(x);
  work(s.crew, s.id);
  // The thread can go on with something else.
  asked = 0;
  crew = 0;
  pthread_mutex_lock(&s.crew->lock);
  s.crew->alive--;
  pthread_cond_broadcast(&s.crew->ended);
  pthread_mutex_unlock(&s.crew->lock);
  return 0;
}
/// The program around this one has threads for questions, which it uses again and again: a function that runs something on one of them, and answers whether that failed.
static int (*threads)(void *(*)(void *), void *, size_t, size_t *);
void isax_threads(int (*f)(void *(*)(void *), void *, size_t, size_t *)) { threads = f; }
enum { STACK = 1 << 30 };
/// Starts a thread; answers whether that failed. Its stack has 1 GiB of addresses, of which only the used part becomes memory, or a 64th of what the process may have (ulimit -v). For a small question the thread comes from the program around
/// this one.
int sm_fork(int id) {
  struct rlimit limit;
  size_t n = STACK;
  if (getrlimit(RLIMIT_AS, &limit) == 0) while (n > 8 << 20 && n > limit.rlim_cur / 64) n /= 2;
  Start *s = malloc(sizeof *s);
  pthread_attr_t a;
  pthread_t t;
  if (!s) return 1;
  *s = (Start) {crew, id};
  pthread_mutex_lock(&crew->lock);
  crew->alive++;
  pthread_mutex_unlock(&crew->lock);
  if (threads && asked && !asked->shown) { if (!threads(begin, s, STACK, 0)) return 0; n = 0; }
  for (; n >= 8 << 20; n /= 2) {
    pthread_attr_init(&a);
    pthread_attr_setdetachstate(&a, PTHREAD_CREATE_DETACHED);
    pthread_attr_setguardsize(&a, GUARD);
    int e = pthread_attr_setstacksize(&a, n) || pthread_create(&t, &a, begin, s);
    pthread_attr_destroy(&a);
    if (!e) return 0;
  }
  free(s);
  pthread_mutex_lock(&crew->lock);
  crew->alive--;
  pthread_mutex_unlock(&crew->lock);
  return 1;
}
static int put_crew(Crew *c) {
  if (!asked) return 0;
  pthread_mutex_lock(&asked->gate);
  asked->crew = c;
  int stopped = asked->stopped;
  pthread_mutex_unlock(&asked->gate);
  return stopped;
}
/// Calls `run` with -1 here, and with other numbers on the threads that `sm_fork` starts from there. Comes back when all of them have ended.
void sm_threads(int (*run)(int, void *), void *with) {
  Crew c = {.run = run, .with = with, .lock = PTHREAD_MUTEX_INITIALIZER, .ended = PTHREAD_COND_INITIALIZER, .asked = asked}, *before = crew;
  sigjmp_buf *out = way_out;
  if (!put_crew(&c)) work(&c, -1);
  pthread_mutex_lock(&c.lock);
  while (c.alive) pthread_cond_wait(&c.ended, &c.lock);
  pthread_mutex_unlock(&c.lock);
  put_crew(0);
  pthread_mutex_destroy(&c.lock);
  pthread_cond_destroy(&c.ended);
  crew = before;
  way_out = out;
}

/// How many bytes the thread that calls this has for its stack, from here on.
size_t sm_stack_left(void) {
  char *here = __builtin_frame_address(0);
  void *low;
#if defined(__APPLE__)
  low = (char *) pthread_get_stackaddr_np(pthread_self()) - pthread_get_stacksize_np(pthread_self());
#else
  pthread_attr_t attr;
  size_t n;
  if (pthread_getattr_np(pthread_self(), &attr) != 0) return 0;
  int e = pthread_attr_getstack(&attr, &low, &n);
  pthread_attr_destroy(&attr);
  if (e) return 0;
#endif
  size_t left = here < (char *) low + GUARD ? 0 : (size_t) (here - (char *) low) - GUARD;
  // The stack of another program's thread may be larger, but a recursion ends at the same place on every machine.
  return left < STACK ? left : STACK;
}
