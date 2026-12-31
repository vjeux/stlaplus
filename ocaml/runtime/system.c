// The functions of the system that sys.blood names. On every system they take and give the numbers of Linux on x86-64: flags, errors, signals, and the places in structures. So nothing else in the program has to know
// where it runs. What the TLA+ tools need as well comes from their file, with names that begin with `stla_`; the others are here and begin with `oc_`.
#include "../../runtime/native/system.c"
#include <arpa/inet.h>
#include <sys/mman.h>
#include <sys/resource.h>
#include <sys/select.h>
#include <sys/time.h>
#if defined(__linux__)
#include <sys/xattr.h>
#endif
#if !defined(__APPLE__)
#include <sys/signalfd.h>
#endif

// ---------------------------------------------------------------- files

static int more_flags(int f) { return own_flags(f) | (f & 0x800 ? O_NONBLOCK : 0) | (f & 0x100 ? O_NOCTTY : 0); }
int oc_open(const char *path, int flags, uint32_t mode) { return (int) said(open(path, more_flags(flags), (mode_t) mode)); }
int oc_openat(int dir, const char *path, int flags, uint32_t mode) { return (int) said(openat(dir == -100 ? AT_FDCWD : dir, path, more_flags(flags), (mode_t) mode)); }
int oc_chdir(const char *path) { return (int) said(chdir(path)); }
/// Another descriptor (0, or 1030 if programs that are started do not get it), or the flags of this one (3 reads, 4 writes them).
/// `cp -p`: the same bytes, times, owner and mode, and the access list if there is one. 1 if that was possible. If the file can't be given to its owner, it must not have the bits that let it run as somebody else.
int oc_copy_file(const char *from, const char *to) {
  static _Thread_local char b[1 << 16];
  struct stat s, t;
  int ok = 0, o = -1, i = open(from, O_RDONLY | O_CLOEXEC);
  ssize_t n = -1;
  if (i < 0) return 0;
  // Under its own name nothing must happen to it.
  if (fstat(i, &s) || S_ISDIR(s.st_mode) || (!stat(to, &t) && t.st_dev == s.st_dev && t.st_ino == s.st_ino)) goto end;
  o = open(to, O_WRONLY | O_TRUNC | O_CLOEXEC);
  if (o < 0 && errno == ENOENT) o = open(to, O_WRONLY | O_CREAT | O_EXCL | O_CLOEXEC, s.st_mode & 0700);
  if (o < 0 || fstat(o, &t)) goto end;
  while ((n = read(i, b, sizeof b)) > 0)
    for (ssize_t k = 0, w; k < n; k += w) if ((w = write(o, b + k, (size_t) (n - k))) < 0) goto end;
  if (n < 0) goto end;
  mode_t m = s.st_mode & 07777;
  if ((t.st_uid != s.st_uid || t.st_gid != s.st_gid) && fchown(o, s.st_uid, s.st_gid)) { m &= 0777; if (fchown(o, (uid_t) -1, s.st_gid)) errno = 0; }
#if defined(__linux__)
  // Without its list, the bits of the group mean more than they did.
  static const char acl[] = "system.posix_acl_access";
  if ((n = fgetxattr(i, acl, b, sizeof b)) > 0 && fsetxattr(o, acl, b, (size_t) n, 0)) m &= ~(mode_t) 070;
  struct timespec when[2] = {s.st_atim, s.st_mtim};
#else
  struct timespec when[2] = {s.st_atimespec, s.st_mtimespec};
#endif
  ok = !futimens(o, when) & !fchmod(o, m);
end:
  if (o >= 0) close(o);
  close(i);
  return ok;
}
int oc_fcntl(int fd, int what, int x) {
  if (what == 0 || what == 1030) return (int) said(fcntl(fd, what ? F_DUPFD_CLOEXEC : F_DUPFD, x));
#if defined(__APPLE__)
  // The one flag that somebody looks at has another number here.
  if (what == 3) { int r = fcntl(fd, F_GETFL); return r < 0 ? (int) said(r) : (r & ~O_NONBLOCK) | (r & O_NONBLOCK ? 0x800 : 0); }
  return (int) said(fcntl(fd, F_SETFL, (x & ~0x800) | (x & 0x800 ? O_NONBLOCK : 0)));
#else
  return fcntl(fd, what == 3 ? F_GETFL : F_SETFL, x);
#endif
}
int oc_pipe(int *fds, int flags) {
#if defined(__APPLE__)
  if (stla_pipe2(fds, flags)) return -1;
  if (flags & 0x800) for (int k = 0; k < 2; k++) fcntl(fds[k], F_SETFL, fcntl(fds[k], F_GETFL) | O_NONBLOCK);
  return 0;
#else
  return pipe2(fds, flags);
#endif
}

// ---------------------------------------------------------------- waiting

#if defined(__APPLE__)
/// `poll` there knows no terminals and other devices, and `select` does.
static int ready(struct pollfd *p, uint64_t n, struct timeval *t) {
  fd_set r, w, x;
  struct timeval now = {0, 0};
  int top = -1, bad = 0;
  FD_ZERO(&r); FD_ZERO(&w); FD_ZERO(&x);
  for (uint64_t i = 0; i < n; i++) if (p[i].fd >= FD_SETSIZE) return (int) said(poll(p, (nfds_t) n, t ? (int) (t->tv_sec * 1000 + (t->tv_usec + 999) / 1000) : -1));
  for (uint64_t i = 0; i < n; i++) {
    int fd = p[i].fd;
    p[i].revents = 0;
    if (fd < 0) continue;
    if (fcntl(fd, F_GETFD) < 0) { p[i].revents = POLLNVAL; bad++; continue; }
    if (p[i].events & POLLIN) FD_SET(fd, &r);
    if (p[i].events & POLLOUT) FD_SET(fd, &w);
    if (p[i].events & POLLPRI) FD_SET(fd, &x);
    if (fd > top) top = fd;
  }
  int k = select(top + 1, &r, &w, &x, bad ? &now : t);
  if (k < 0) return (int) said(k);
  k = bad;
  for (uint64_t i = 0; i < n; i++) {
    int fd = p[i].fd;
    if (fd < 0 || p[i].revents) continue;
    p[i].revents = (short) ((p[i].events & POLLIN && FD_ISSET(fd, &r) ? POLLIN : 0) | (p[i].events & POLLOUT && FD_ISSET(fd, &w) ? POLLOUT : 0) | (p[i].events & POLLPRI && FD_ISSET(fd, &x) ? POLLPRI : 0));
    if (p[i].revents) k++;
  }
  return k;
}
#endif
int oc_poll(struct pollfd *p, uint64_t n, int ms) {
#if defined(__APPLE__)
  struct timeval t = {ms / 1000, ms % 1000 * 1000};
  return ready(p, n, ms < 0 ? 0 : &t);
#else
  return poll(p, (nfds_t) n, ms);
#endif
}
int oc_ppoll(struct pollfd *p, uint64_t n, const struct timespec *t) {
#if defined(__APPLE__)
  struct timeval u = {t->tv_sec, (int) ((t->tv_nsec + 999) / 1000)};
  if (u.tv_usec == 1000000) { u.tv_sec++; u.tv_usec = 0; }
  if (u.tv_sec > 100000000) u.tv_sec = 100000000;
  return ready(p, n, &u);
#else
  return ppoll(p, (nfds_t) n, t, 0);
#endif
}

// ---------------------------------------------------------------- signals

typedef struct { uint64_t w[16]; } Set;
/// `raw`: it came from here, so its handler and its flags are those of this system.
typedef struct { uint64_t handler; Set mask; int32_t flags, raw; uint64_t restorer; } Action;
#if defined(__APPLE__)
static sigset_t own_set(const Set *s) { sigset_t r; sigemptyset(&r); for (int i = 1; i < 32; i++) if (s->w[0] >> (i - 1) & 1) { int k = own_signal(i); if (k) sigaddset(&r, k); } return r; }
static void linux_set(Set *o, const sigset_t *s) { memset(o, 0, sizeof *o); for (int i = 1; i < 32; i++) if (sigismember(s, i) == 1 && i != SIGEMT && i != SIGINFO) o->w[0] |= 1ull << (stla_linux_signal(i) - 1); }
#endif
int oc_sigprocmask(int how, const Set *s, Set *old) {
#if defined(__APPLE__)
  sigset_t n = own_set(s), o;
  int r = pthread_sigmask(how == 0 ? SIG_BLOCK : how == 1 ? SIG_UNBLOCK : SIG_SETMASK, &n, &o);
  if (r) { errno = linux_error(r); return -1; }
  linux_set(old, &o);
  return 0;
#else
  _Static_assert(sizeof(Set) == sizeof(sigset_t), "SignalSet in unix.blood");
  return sigprocmask(how, (const sigset_t *) s, (sigset_t *) old);
#endif
}
int oc_sigaction(int sig, const Action *a, Action *old) {
#if defined(__APPLE__)
  struct sigaction n, o;
  int s = own_signal(sig);
  if (!s) { errno = 22; return -1; }
  memset(&n, 0, sizeof n);
  if (a->raw) { n.sa_handler = (void (*)(int)) (uintptr_t) a->handler; n.sa_mask = (sigset_t) a->mask.w[0]; n.sa_flags = a->flags; } else n.sa_handler = a->handler == 1 ? SIG_IGN : SIG_DFL;
  if (sigaction(s, &n, &o)) return (int) said(-1);
  memset(old, 0, sizeof *old);
  old->handler = (uint64_t) (uintptr_t) o.sa_handler; old->mask.w[0] = o.sa_mask; old->flags = o.sa_flags; old->raw = 1;
  return 0;
#else
  _Static_assert(sizeof(Action) == sizeof(struct sigaction), "SignalAction in unix.blood");
  return sigaction(sig, (const struct sigaction *) a, (struct sigaction *) old);
#endif
}
#if defined(__APPLE__)
/// There is no `signalfd` there. A thread waits for the signals, which all others block, and writes the number of each into a pipe. SIGINFO tells it that it is to wait for others from now on.
static int notes[2] = {-1, -1};
static pthread_t taker;
static pthread_mutex_t taking = PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t taken = PTHREAD_COND_INITIALIZER;
static sigset_t awaited;
static unsigned asked, heard;
static void nothing(int s) { }
/// A signal that does nothing by itself, such as SIGCHLD, is thrown away before anybody can wait for it, unless there is a handler.
static void with_handler(int s) { struct sigaction a; if (sigaction(s, 0, &a) || a.sa_handler != SIG_DFL) return; memset(&a, 0, sizeof a); a.sa_handler = nothing; a.sa_flags = SA_RESTART; sigaction(s, &a, 0); }
static void *take(void *x) {
  for (;;) {
    int s;
    pthread_mutex_lock(&taking);
    sigset_t all = awaited;
    heard = asked;
    pthread_cond_broadcast(&taken);
    pthread_mutex_unlock(&taking);
    if (sigwait(&all, &s) || s == SIGINFO) continue;
    uint8_t b = (uint8_t) stla_linux_signal(s);
    ssize_t n = write(notes[1], &b, 1);
    (void) n;
  }
  return 0;
}
#endif
int oc_signalfd(int fd, const Set *set, int flags) {
#if defined(__APPLE__)
  sigset_t s = own_set(set), all, old;
  for (int i = 1; i < 32; i++) if (sigismember(&s, i) == 1) with_handler(i);
  pthread_mutex_lock(&taking);
  awaited = s;
  sigaddset(&awaited, SIGINFO);
  asked++;
  if (notes[0] < 0) {
    if (oc_pipe(notes, 0x80800)) { pthread_mutex_unlock(&taking); return -1; }
    with_handler(SIGINFO);
    sigfillset(&all);
    pthread_sigmask(SIG_SETMASK, &all, &old);
    int e = pthread_create(&taker, 0, take, 0);
    pthread_sigmask(SIG_SETMASK, &old, 0);
    if (e) { pthread_mutex_unlock(&taking); errno = linux_error(e); return -1; }
  } else pthread_kill(taker, SIGINFO);
  while (heard != asked) pthread_cond_wait(&taken, &taking);
  pthread_mutex_unlock(&taking);
  return notes[0];
#else
  return signalfd(fd, (const sigset_t *) set, flags);
#endif
}
/// What a `signalfd` gives: 128 bytes that begin with the number of the signal.
int64_t oc_read_signal(int fd, uint32_t *info, uint64_t n) {
#if defined(__APPLE__)
  uint8_t b;
  ssize_t r = read(fd, &b, 1);
  if (r != 1) return said(r);
  memset(info, 0, 128);
  info[0] = b;
  return 128;
#else
  return read(fd, info, n);
#endif
}

// ---------------------------------------------------------------- other programs

int oc_spawn(int *pid, const char *path, void *actions, void *attributes, char *const *args, char *const *env) { pid_t p = 0; int e = posix_spawn(&p, path, actions, attributes, args, env); *pid = p; return linux_error(e); }
int oc_spawnp(int *pid, const char *path, void *actions, void *attributes, char *const *args, char *const *env) { pid_t p = 0; int e = posix_spawnp(&p, path, actions, attributes, args, env); *pid = p; return linux_error(e); }
_Static_assert(sizeof(posix_spawn_file_actions_t) <= 80 && sizeof(posix_spawnattr_t) <= 336, "SpawnFiles and SpawnAttrs in unix.blood");
int oc_files_init(void *a) { return posix_spawn_file_actions_init(a); }
int oc_files_dup(void *a, int from, int to) {
#if defined(__APPLE__)
  // If both are the same, the new program gets the descriptor. On Linux this is a part of what `dup2` does here.
  if (from == to) return posix_spawn_file_actions_addinherit_np(a, to);
#endif
  return posix_spawn_file_actions_adddup2(a, from, to);
}
int oc_files_close(void *a, int fd) { return posix_spawn_file_actions_addclose(a, fd); }
int oc_files_chdir(void *a, const char *path) { return posix_spawn_file_actions_addchdir_np(a, path); }
int oc_files_fchdir(void *a, int fd) { return posix_spawn_file_actions_addfchdir_np(a, fd); }
int oc_files_free(void *a) { return posix_spawn_file_actions_destroy(a); }
int oc_attrs_init(void *a) { return posix_spawnattr_init(a); }
/// The signals of `oc_attrs_default` do what they do by themselves (4), and those of `oc_attrs_mask` are blocked (8).
int oc_attrs_flags(void *a, int16_t f) { return posix_spawnattr_setflags(a, (short) ((f & 4 ? POSIX_SPAWN_SETSIGDEF : 0) | (f & 8 ? POSIX_SPAWN_SETSIGMASK : 0))); }
#if defined(__APPLE__)
int oc_attrs_mask(void *a, const Set *s) { sigset_t t = own_set(s); return posix_spawnattr_setsigmask(a, &t); }
int oc_attrs_default(void *a, const Set *s) { sigset_t t = own_set(s); return posix_spawnattr_setsigdefault(a, &t); }
#else
int oc_attrs_mask(void *a, const Set *s) { return posix_spawnattr_setsigmask(a, (const sigset_t *) s); }
int oc_attrs_default(void *a, const Set *s) { return posix_spawnattr_setsigdefault(a, (const sigset_t *) s); }
#endif
int oc_attrs_free(void *a) { return posix_spawnattr_destroy(a); }
int oc_waitpid(int pid, int *status, int flags) {
  int r = (int) said(waitpid(pid, status, (flags & 1 ? WNOHANG : 0) | (flags & 2 ? WUNTRACED : 0)));
#if defined(__APPLE__)
  // Which signal ended or stopped it.
  int s = *status;
  if (r > 0 && WIFSTOPPED(s)) *status = (s & 0xff) | stla_linux_signal(WSTOPSIG(s)) << 8;
  else if (r > 0 && WIFSIGNALED(s)) *status = (s & ~0x7f) | stla_linux_signal(WTERMSIG(s));
#endif
  return r;
}

// ---------------------------------------------------------------- the process and its machine

int oc_strerror(int e, char *b, size_t n) {
#if defined(__APPLE__)
  return strerror_r(own_error(e), b, n);
#else
  extern int __xpg_strerror_r(int, char *, size_t);
  return __xpg_strerror_r(e, b, n);
#endif
}
/// Seconds and microseconds of the program (0) or of those that it has started (-1): in the program and in the system.
int oc_getrusage(int who, int64_t *o) {
  struct rusage u;
  int r = getrusage(who == 0 ? RUSAGE_SELF : RUSAGE_CHILDREN, &u);
  if (r) return (int) said(r);
  o[0] = u.ru_utime.tv_sec; o[1] = u.ru_utime.tv_usec; o[2] = u.ru_stime.tv_sec; o[3] = u.ru_stime.tv_usec;
  return 0;
}
/// The limit for addresses (9) or for files (7); all ones if there is none.
int oc_getrlimit(int what, uint64_t *o) {
  struct rlimit l;
  int r = getrlimit(what == 9 ? RLIMIT_AS : RLIMIT_NOFILE, &l);
  if (r) return (int) said(r);
  o[0] = l.rlim_cur == RLIM_INFINITY ? ~0ull : (uint64_t) l.rlim_cur;
  o[1] = l.rlim_max == RLIM_INFINITY ? ~0ull : (uint64_t) l.rlim_max;
  return 0;
}
/// As `stla_sysconf`, and how many files a program can have open (4).
int64_t oc_sysconf(int name) { return name == 4 ? sysconf(_SC_OPEN_MAX) : stla_sysconf(name); }
int oc_setitimer(int which, const int64_t *n, int64_t *old) {
  struct itimerval a, o;
  a.it_interval.tv_sec = n[0]; a.it_interval.tv_usec = (int) n[1]; a.it_value.tv_sec = n[2]; a.it_value.tv_usec = (int) n[3];
  int r = setitimer(which == 0 ? ITIMER_REAL : which == 1 ? ITIMER_VIRTUAL : ITIMER_PROF, &a, &o);
  if (r) return (int) said(r);
  old[0] = o.it_interval.tv_sec; old[1] = o.it_interval.tv_usec; old[2] = o.it_value.tv_sec; old[3] = o.it_value.tv_usec;
  return 0;
}
_Static_assert(sizeof(struct tm) == 56, "Tm in unix.blood");
struct tm *oc_localtime(const int64_t *t, struct tm *o) { time_t x = (time_t) *t; return localtime_r(&x, o); }
struct tm *oc_gmtime(const int64_t *t, struct tm *o) { time_t x = (time_t) *t; return gmtime_r(&x, o); }
int64_t oc_mktime(struct tm *t) { return mktime(t); }

// ---------------------------------------------------------------- stacks

/// Memory for a stack of n bytes. Its lowest part cannot be used, so that its end is an error and not other memory. 0 if there is no room.
uint64_t oc_stack(uint64_t n) {
  int f = MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE;
#if defined(MAP_STACK)
  f |= MAP_STACK;
#endif
  char *p = mmap(0, n, PROT_READ | PROT_WRITE, f, -1, 0);
  if (p == MAP_FAILED) return 0;
  return mprotect(p, 65536, PROT_NONE) ? 0 : (uint64_t) (uintptr_t) p;
}
/// Calls run(x) on the stack below `top`, and is back on its own after that.
int oc_on_stack(int (*run)(void *), uint64_t top, void *x);
#if defined(__APPLE__)
#define SYMBOL "_oc_on_stack"
#else
#define SYMBOL "oc_on_stack"
#endif
#if defined(__x86_64__)
__asm__(".text\n.p2align 4\n.globl " SYMBOL "\n" SYMBOL ":\n push %rbp\n mov %rsp, %rbp\n mov %rdi, %rax\n mov %rdx, %rdi\n and $-16, %rsi\n mov %rsi, %rsp\n call *%rax\n mov %rbp, %rsp\n pop %rbp\n ret\n");
#else
__asm__(".text\n.p2align 2\n.globl " SYMBOL "\n" SYMBOL ":\n stp x29, x30, [sp, #-16]!\n mov x29, sp\n mov x9, x0\n mov x0, x2\n and x1, x1, #0xfffffffffffffff0\n mov sp, x1\n blr x9\n mov sp, x29\n ldp x29, x30, [sp], #16\n ret\n");
#endif

// ---------------------------------------------------------------- sockets

int oc_setsockopt(int fd, int level, int name, const int *x, uint32_t n) {
#if defined(__APPLE__)
  static const int NAMES_OF[][2] = {{1, SO_DEBUG}, {6, SO_BROADCAST}, {2, SO_REUSEADDR}, {9, SO_KEEPALIVE}, {5, SO_DONTROUTE}, {10, SO_OOBINLINE}, {30, SO_ACCEPTCONN}, {15, SO_REUSEPORT}};
  for (size_t i = 0; i < sizeof NAMES_OF / sizeof NAMES_OF[0]; i++) if (NAMES_OF[i][0] == name) return (int) said(setsockopt(fd, SOL_SOCKET, NAMES_OF[i][1], x, n));
  errno = 92;
  return -1;
#else
  return setsockopt(fd, level, name, x, n);
#endif
}
int oc_accept(int fd, uint8_t *a, uint32_t *n, int flags) {
#if defined(__APPLE__)
  int r = stla_accept(fd, a, n);
  // It takes over whether it waits from the one that listens; on Linux it always waits at first.
  if (r >= 0) { fcntl(r, F_SETFL, fcntl(r, F_GETFL) & ~O_NONBLOCK); if (flags & 0x80000) fcntl(r, F_SETFD, FD_CLOEXEC); }
  return r;
#else
  return accept4(fd, (struct sockaddr *) a, n, flags);
#endif
}
static int own_message(int f) { return (f & 3) | (f & 0x40 ? MSG_DONTWAIT : 0); }
int64_t oc_send(int fd, const void *b, size_t n, int flags) { return said(send(fd, b, n, own_message(flags))); }
int64_t oc_sendto(int fd, const void *b, size_t n, int flags, const uint8_t *a, size_t k) { uint8_t t[28]; const struct sockaddr *p = own_address(t, a, &k); return said(sendto(fd, b, n, own_message(flags), p, (socklen_t) k)); }
int64_t oc_recvfrom(int fd, void *b, size_t n, int flags, uint8_t *a, uint32_t *k) { int64_t r = recvfrom(fd, b, n, own_message(flags), (struct sockaddr *) a, k); if (r >= 0 && *k >= 2) linux_address(a); return said(r); }
int oc_inet_pton(int family, const char *s, void *b) { return inet_pton(family == 10 ? AF_INET6 : AF_INET, s, b); }

// ---------------------------------------------------------------- the C library

/// A number as text. `format` has one of the ways to write it and nothing else.
int oc_strfromd(char *to, size_t n, const char *format, double x) {
#if defined(__APPLE__)
#pragma clang diagnostic ignored "-Wformat-nonliteral"
#pragma clang diagnostic ignored "-Wformat-security"
  return snprintf(to, n, format, x);
#else
  return strfromd(to, n, format, x);
#endif
}
double oc_strtod(const char *s) { return strtod(s, 0); }

// ---------------------------------------------------------------- provers that are a part of this program

#include <pthread.h>
#include <setjmp.h>
#if defined(__GLIBC__)
#include <malloc.h>
#endif

/// start.blood
void oc_question(const uint8_t *, size_t, const uint8_t *, size_t, const uint8_t *, size_t, const uint8_t *, size_t, uint64_t, uint64_t);
/// sml/runtime/system.c
char *isax_ask(const char *, const char *, size_t, const char *, size_t, const char *, size_t, uint32_t, int, int, void (*)(void *, void *), void *, size_t *, int *);
void isax_stop(void *);
/// cpp/ls4/library/ask.c
char *ls4x_ask(const uint8_t *, size_t, const char *, size_t, uint64_t, int, void (*)(void *, uint64_t *), void *, size_t *);

/// If this thread has a question for one of these three, that ends here, and they don't come back.
void z3x_over(void), ls4x_over(void), isax_over(void);

/// A question: Zenon, `ptl_to_trp` and LS4 behind it, or Isabelle. It has a thread of its own. Whoever asked gets a descriptor, out of which comes what the prover writes to its error output, and its end when the prover is done.
typedef struct Asked {
  pthread_mutex_t lock;
  /// How many still use this: the thread, and whoever asked.
  int users, stopped, out;
  /// The limit of LS4 while that runs, and Isabelle's question.
  uint64_t *ls4;
  void *isabelle;
  char *part[4];
  size_t n[4];
  uint64_t limit;
  size_t stack;
  char *said;
  size_t said_n, said_room;
  /// The exit code that a process would have.
  int code;
} Asked;
static _Thread_local Asked *question;
/// Where this thread goes on if a prover ends itself.
static _Thread_local sigjmp_buf *way_out;

// Threads for questions. One that is done waits for the next question. Blood keeps some memory for each thread on which its code has run, and doesn't know when one ends that it hasn't made itself: with a new thread for each question that
// would be lost each time. So there are only as many as there were questions at a time, and the next question begins sooner, too.
typedef struct Worker {
  struct Worker *next;
  pthread_cond_t call;
  void *(*run)(void *);
  void *x;
  /// How large its stack should be and is, and the lowest part of that which can be used.
  size_t wanted, stack;
  char *low;
} Worker;
static Worker *idle;
static pthread_mutex_t waiting = PTHREAD_MUTEX_INITIALIZER;
/// Something broke on this thread. Nobody uses it again.
static _Thread_local int spent;
/// Blood's own: gives back what its code had on this thread for things that don't live long. It does that itself when a function that C has called comes back, but a question can end in the middle of one. If it isn't there, no thread is used twice.
extern void __blood_arena_foreign_exit(void) __attribute__((weak));
/// With `ulimit -v`: no stack is larger than this.
static size_t largest = SIZE_MAX;
static void *worker(void *p) {
  Worker *w = p;
  char *here = __builtin_frame_address(0);
#if defined(__APPLE__)
  w->low = (char *) pthread_get_stackaddr_np(pthread_self()) - pthread_get_stacksize_np(pthread_self()) + 65536;
#else
  pthread_attr_t a;
  void *low = 0;
  size_t n;
  if (!pthread_getattr_np(pthread_self(), &a)) { if (pthread_attr_getstack(&a, &low, &n)) low = 0; pthread_attr_destroy(&a); }
  w->low = low ? (char *) low + 65536 : here;
#endif
  for (;;) {
    w->run(w->x);
    if (spent || !__blood_arena_foreign_exit) break;
    __blood_arena_foreign_exit();
    // What a deep recursion took of the stack goes back to the system, but for the last 256 KB.
    char *end = (char *) (((uintptr_t) here - (256 << 10)) & ~(uintptr_t) 65535), *from = (char *) (((uintptr_t) w->low + 65535) & ~(uintptr_t) 65535);
#if defined(__APPLE__)
    if (from < end) madvise(from, (size_t) (end - from), MADV_FREE);
#else
    if (from < end) madvise(from, (size_t) (end - from), MADV_DONTNEED);
#endif
    pthread_mutex_lock(&waiting);
    w->run = 0;
    w->next = idle;
    idle = w;
    while (!w->run) pthread_cond_wait(&w->call, &waiting);
    pthread_mutex_unlock(&waiting);
  }
  pthread_cond_destroy(&w->call);
  free(w);
  return 0;
}
/// Runs `run(x)` on a thread with so large a stack, or a smaller one if there is no room for it; `got` is set to its size before that. Answers whether it failed.
static int on_thread(void *(*run)(void *), void *x, size_t stack, size_t *got) {
  if (stack > largest) stack = largest;
  pthread_mutex_lock(&waiting);
  for (Worker **p = &idle; *p; p = &(*p)->next) {
    Worker *w = *p;
    if (w->wanted != stack) continue;
    *p = w->next;
    if (got) *got = w->stack;
    w->run = run;
    w->x = x;
    pthread_cond_signal(&w->call);
    pthread_mutex_unlock(&waiting);
    return 0;
  }
  pthread_mutex_unlock(&waiting);
  Worker *w = calloc(1, sizeof *w);
  if (!w) return 1;
  pthread_cond_init(&w->call, 0);
  w->run = run;
  w->x = x;
  w->wanted = stack;
  // Signals are for the threads of the program around this one. Those that a mistake of this thread brings come here all the same.
  sigset_t all, old;
  sigfillset(&all);
  int own[] = {SIGSEGV, SIGBUS, SIGFPE, SIGILL, SIGTRAP, SIGABRT};
  for (int i = 0; i < 6; i++) sigdelset(&all, own[i]);
  pthread_sigmask(SIG_BLOCK, &all, &old);
  pthread_attr_t t;
  pthread_attr_init(&t);
  pthread_attr_setdetachstate(&t, PTHREAD_CREATE_DETACHED);
  pthread_t id;
  int e = EAGAIN;
  for (; e && stack >= 8 << 20; stack /= 2) {
    w->stack = stack;
    if (got) *got = stack;
    if (!pthread_attr_setstacksize(&t, stack)) e = pthread_create(&id, &t, worker, w);
  }
  pthread_attr_destroy(&t);
  pthread_sigmask(SIG_SETMASK, &old, 0);
  if (e) { pthread_cond_destroy(&w->call); free(w); }
  return e != 0;
}

/// Runs something that may end itself: then this is not the end of the program.
int oc_guard(int (*run)(void *), void *x) {
  sigjmp_buf here, *before = way_out;
  int r = 1;
  if (!sigsetjmp(here, 0)) { way_out = &here; r = run(x); }
  way_out = before;
  return r;
}
/// Blood's runtime ends the program with this function when something happens that must not, after it has said what. In a question that is the end of the question only.
__attribute__((noreturn)) void _exit(int code) { spent = code == 101; if (way_out) siglongjmp(*way_out, 1); z3x_over(); ls4x_over(); isax_over(); _Exit(code); }
void oc_exit(int code) { _exit(code); }
int64_t oc_write(int fd, const void *b, size_t n) {
  Asked *q = question;
  if (!q || fd != 1) return said(write(q && fd == 2 ? q->out : fd, b, n));
  if (q->said_n + n + 1 > q->said_room) {
    char *s = realloc(q->said, 2 * (q->said_n + n) + 64);
    if (!s) return errno = ENOMEM, said(-1);
    q->said = s;
    q->said_room = 2 * (q->said_n + n) + 64;
  }
  memcpy(q->said + q->said_n, b, n);
  q->said_n += n;
  return (int64_t) n;
}
/// `ulimit -v` counts for the whole program, and the provers are parts of it. So with such a limit all questions have to fit into what the program itself leaves, each into the same share of that. If there is none, all ones: then each takes
/// what it may need.
static size_t share = SIZE_MAX;
void z3x_share(size_t), ls4x_share(size_t), isax_share(size_t);
/// They get their threads from here.
void z3x_threads(int (*)(void *(*)(void *), void *, size_t, size_t *)), isax_threads(int (*)(void *(*)(void *), void *, size_t, size_t *));
enum { MB = 1 << 20 };
/// What `ulimit -v` leaves of the addresses at this moment, but for the last 128 MB, and in `all` how many there may be. All ones if there is no limit.
static size_t left(size_t *all) {
  *all = SIZE_MAX;
#if defined(__linux__)
  struct rlimit l;
  if (getrlimit(RLIMIT_AS, &l) || l.rlim_cur == RLIM_INFINITY) return SIZE_MAX;
  // The first number there says how many pages of addresses are taken. `fscanf` and `strtoul` have new names in new headers, which older systems don't know.
  char b[64];
  int fd = open("/proc/self/statm", O_RDONLY | O_CLOEXEC);
  ssize_t k = fd < 0 ? 0 : read(fd, b, sizeof b);
  if (fd >= 0) close(fd);
  size_t pages = 0;
  for (ssize_t i = 0; i < k && b[i] >= '0' && b[i] <= '9'; i++) pages = pages * 10 + (size_t) (b[i] - '0');
  if (!pages) return SIZE_MAX;
  size_t used = pages * (size_t) sysconf(_SC_PAGESIZE) + 128 * (size_t) MB;
  *all = l.rlim_cur;
  return used < l.rlim_cur ? l.rlim_cur - used : 0;
#else
  return SIZE_MAX;
#endif
}
/// How many questions there can be at a time, if there were to be `n`. Each should have 4 GB, so that it ends in the same way as without a limit.
int64_t oc_most(int64_t n) {
  z3x_threads(on_thread);
  isax_threads(on_thread);
  // It stays as it was the first time: what the provers keep for the next question counts as used after that.
  static int64_t known;
  if (known) return known < n ? known : n;
  size_t all, rest = left(&all);
  if (all == SIZE_MAX) return n;
  int64_t most = (int64_t) (rest >> 32);
  if (n > most) n = most < 1 ? 1 : most;
  share = rest / (size_t) n;
  // A thread keeps its stack, whichever prover it had, and all of them ask for the largest one.
  largest = share / 8 & ~(size_t) 65535;
  z3x_share(share);
  ls4x_share(share);
  isax_share(share / 4 * 3);
#if defined(__GLIBC__)
  // Otherwise each thread takes 64 MB of addresses for its small pieces.
  mallopt(M_ARENA_MAX, 1);
#endif
  return known = n;
}
int oc_wanted(void) { return !question || !__atomic_load_n(&question->stopped, __ATOMIC_RELAXED); }
/// How many of `n` bytes there are addresses for. The heap takes them, and with what belongs to it that is a quarter more.
uint64_t oc_room(uint64_t n) {
  if (n > share / 2) n = share / 2;
  for (; n > 1 << 26; n /= 2) {
    size_t all = n + (n >> 2) + (n >> 5);
    void *p = mmap(0, all, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANON, -1, 0);
    if (p != MAP_FAILED) { munmap(p, all); break; }
  }
  return n;
}
static void drop(Asked *q) {
  pthread_mutex_lock(&q->lock);
  int n = --q->users;
  pthread_mutex_unlock(&q->lock);
  if (n) return;
  pthread_mutex_destroy(&q->lock);
  for (int i = 0; i < 4; i++) free(q->part[i]);
  free(q->said);
  free(q);
}
static void place(void *x, uint64_t *limit) {
  Asked *q = x;
  pthread_mutex_lock(&q->lock);
  q->ls4 = limit;
  if (limit && q->stopped) *limit = 1;
  pthread_mutex_unlock(&q->lock);
}
static void place_isabelle(void *x, void *question) {
  Asked *q = x;
  pthread_mutex_lock(&q->lock);
  q->isabelle = question;
  if (question && q->stopped) isax_stop(question);
  pthread_mutex_unlock(&q->lock);
}
/// Isabelle: the name of the theory's file without its folder, the theory, and the arguments and variables, each with a zero at its end and one more between them. With no name it reads a real file, has as many threads as it likes, and what
/// it prints comes at once and not at the end.
static void ask_isabelle(Asked *q) {
  const char *args = q->part[3], *vars = args;
  while (*vars) vars += strlen(vars) + 1;
  size_t n = (size_t) (vars - args);
  int real = !q->n[1];
  // With `-C` this is the last question, and the only one. It has up to eight threads of ML and some others, each with a 64th of all addresses for its stack (`sm_fork` in sml/runtime/system.c), and its memory gets the rest.
  size_t all, rest = left(&all);
  if (real && all != SIZE_MAX) isax_share(rest > all / 64 * 12 ? rest - all / 64 * 12 : 0);
  q->said = isax_ask(q->part[1], real ? 0 : q->part[2], q->n[2], args, n, vars + 1, q->n[3] - n - 1, real ? 0 : 1, q->out, real, place_isabelle, q, &q->said_n, &q->code);
}
static void *answer(void *x) {
  Asked *q = x;
  if (q->n[0] == 8 && !memcmp(q->part[0], "isabelle", 8)) {
    ask_isabelle(q);
    close(q->out);
    drop(q);
    return 0;
  }
  question = q;
#define PART(i) (const uint8_t *) q->part[i], q->n[i]
  oc_question(PART(0), PART(1), PART(2), PART(3), q->limit, q->stack);
  // The clauses for LS4 in tokens, see `trp_tokens`. If there is anything else, that is the answer. A thousandth of a second is 30,000 for LS4, see core/Main.cc there, and 110,000 here.
  uint32_t n;
  if (q->said_n > 8 && !memcmp(q->said, "TRP", 4) && (memcpy(&n, q->said + 4, 4), n <= q->said_n - 8) && oc_wanted()) {
    char *trp = q->said;
    size_t k = 0;
    question = 0;
    char *s = ls4x_ask((const uint8_t *) trp + 8, n, trp + 8 + n, q->said_n - 8 - n, q->limit / 11 * 3, q->out, place, q, &k);
    q->said = s;
    q->said_n = k;
    free(trp);
  }
  question = 0;
  close(q->out);
  drop(q);
  return 0;
}
/// Gives back 0 if there is no thread to be had.
Asked *oc_ask(const char *a, size_t an, const char *b, size_t bn, const char *c, size_t cn, const char *d, size_t dn, uint64_t limit, uint64_t stack, int *fd) {
#if defined(__GLIBC__)
  // The tables of a memory have some megabytes, and nearly nothing of them is used. From the system they come as zeros, and take no memory. But when the first of them is given back, `malloc` begins to keep such pieces, and then
  // it has to write the zeros itself. A size that is set stays as it is.
  static int set;
  if (!set++) mallopt(M_MMAP_THRESHOLD, 1 << 20);
#endif
  Asked *q = calloc(1, sizeof *q);
  const char *l[] = {a, b, c, d};
  size_t n[] = {an, bn, cn, dn};
  int p[2], e;
  if (!q) return 0;
  if (pipe(p)) return free(q), (Asked *) 0;
  fcntl(p[0], F_SETFD, FD_CLOEXEC);
  fcntl(p[1], F_SETFD, FD_CLOEXEC);
  pthread_mutex_init(&q->lock, 0);
  q->users = 2;
  q->limit = limit;
  q->out = p[1];
  for (int i = 0; i < 4; i++) { q->part[i] = malloc(n[i] + 1); memcpy(q->part[i], l[i], n[i]); q->part[i][n[i]] = 0; q->n[i] = n[i]; }
  // Isabelle makes its own threads. This one only waits for them.
  e = on_thread(answer, q, an == 8 && !memcmp(a, "isabelle", 8) ? 16 * (size_t) MB : stack, &q->stack);
  if (e) { close(p[0]); close(p[1]); q->users = 1; drop(q); return 0; }
  *fd = p[0];
  return q;
}
void oc_asked_stop(Asked *q) {
  pthread_mutex_lock(&q->lock);
  __atomic_store_n(&q->stopped, 1, __ATOMIC_RELAXED);
  if (q->ls4) __atomic_store_n(q->ls4, 1, __ATOMIC_RELAXED);
  if (q->isabelle) isax_stop(q->isabelle);
  pthread_mutex_unlock(&q->lock);
  drop(q);
}
int oc_asked_code(const Asked *q) { return q->code; }
size_t oc_asked_length(const Asked *q) { return q->said_n; }
void oc_asked_answer(Asked *q, char *to) { if (q->said_n) memcpy(to, q->said, q->said_n); drop(q); }
