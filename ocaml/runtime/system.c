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
