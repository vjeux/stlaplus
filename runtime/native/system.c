// The system calls that os.blood names. On every system they take and give the numbers of Linux on x86-64: flags, errors, signals, kinds of addresses, and the places in `struct stat`. So nothing else in the program
// has to know where it runs. The names that start with /proc are answered here where there is no such folder.
#define _GNU_SOURCE
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <langinfo.h>
#include <locale.h>
#include <netdb.h>
#include <netinet/in.h>
#include <poll.h>
#include <pwd.h>
#include <signal.h>
#include <spawn.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <time.h>
#include <unistd.h>
#if defined(__APPLE__)
#include <mach-o/dyld.h>
#include <pthread.h>
#include <sys/sysctl.h>
#include <xlocale.h>
#else
#include <sched.h>
#include <sys/random.h>
#endif

// ---------------------------------------------------------------- numbers

#if defined(__APPLE__)
/// Errors that have another number here: ours, and the one of Linux.
static const int ERRORS[][2] = {{EDEADLK, 35}, {EAGAIN, 11}, {ENAMETOOLONG, 36}, {ENOLCK, 37}, {ENOSYS, 38}, {ENOTEMPTY, 39}, {ELOOP, 40}, {ENOMSG, 42}, {EIDRM, 43}, {EPROTO, 71}, {EBADMSG, 74}, {EOVERFLOW, 75}, {EILSEQ, 84},
  {EUSERS, 87}, {ENOTSOCK, 88}, {EDESTADDRREQ, 89}, {EMSGSIZE, 90}, {EPROTOTYPE, 91}, {ENOPROTOOPT, 92}, {EPROTONOSUPPORT, 93}, {ESOCKTNOSUPPORT, 94}, {EOPNOTSUPP, 95}, {ENOTSUP, 95}, {EPFNOSUPPORT, 96}, {EAFNOSUPPORT, 97},
  {EADDRINUSE, 98}, {EADDRNOTAVAIL, 99}, {ENETDOWN, 100}, {ENETUNREACH, 101}, {ENETRESET, 102}, {ECONNABORTED, 103}, {ECONNRESET, 104}, {ENOBUFS, 105}, {EISCONN, 106}, {ENOTCONN, 107}, {ESHUTDOWN, 108}, {ETOOMANYREFS, 109},
  {ETIMEDOUT, 110}, {ECONNREFUSED, 111}, {EHOSTDOWN, 112}, {EHOSTUNREACH, 113}, {EALREADY, 114}, {EINPROGRESS, 115}, {ESTALE, 116}, {EDQUOT, 122}, {ECANCELED, 125}};
static const int SIGNALS[][2] = {{SIGBUS, 7}, {SIGUSR1, 10}, {SIGUSR2, 12}, {SIGCHLD, 17}, {SIGCONT, 18}, {SIGSTOP, 19}, {SIGTSTP, 20}, {SIGURG, 23}, {SIGIO, 29}, {SIGSYS, 31}};
static const int NAMES[][2] = {{EAI_NONAME, -2}, {EAI_AGAIN, -3}, {EAI_FAIL, -4}, {EAI_FAMILY, -6}, {EAI_SOCKTYPE, -7}, {EAI_SERVICE, -8}, {EAI_MEMORY, -10}, {EAI_SYSTEM, -11}, {EAI_OVERFLOW, -12}, {EAI_BADFLAGS, -1}};
#define MAP(t, from, to, x) for (size_t i = 0; i < sizeof t / sizeof t[0]; i++) if (t[i][from] == (x)) return t[i][to]
static int linux_error(int e) { MAP(ERRORS, 0, 1, e); return e; }
static int own_error(int e) { MAP(ERRORS, 1, 0, e); return e; }
int stla_linux_signal(int s) { MAP(SIGNALS, 0, 1, s); return s; }
/// 0 if there is no such signal here: a number that belongs to another one must not reach it.
int stla_own_signal(int s) { MAP(SIGNALS, 1, 0, s); for (size_t i = 0; i < sizeof SIGNALS / sizeof SIGNALS[0]; i++) if (SIGNALS[i][0] == s) return 0; return s == 16 || s == 30 ? 0 : s; }
static int linux_name(int e) { MAP(NAMES, 0, 1, e); return e == 0 ? 0 : -4; }
static int own_name(int e) { MAP(NAMES, 1, 0, e); return EAI_FAIL; }
#else
static int linux_error(int e) { return e; }
static int own_signal(int s) { return s; }
static int own_name(int e) { return e; }
#endif
#if defined(__APPLE__)
#define own_signal stla_own_signal
#endif
/// An answer, with the number of the error as Linux has it.
static int64_t said(int64_t r) { if (r < 0) errno = linux_error(errno); return r; }

// ---------------------------------------------------------------- files

static int own_flags(int f) {
  return (f & 3) | (f & 0x40 ? O_CREAT : 0) | (f & 0x80 ? O_EXCL : 0) | (f & 0x200 ? O_TRUNC : 0) | (f & 0x400 ? O_APPEND : 0) | (f & 0x10000 ? O_DIRECTORY : 0) | (f & 0x80000 ? O_CLOEXEC : 0) | (f & 0x20000 ? O_NOFOLLOW : 0) | ((f & 0x101000) == 0x101000 ? O_SYNC : f & 0x1000 ? O_DSYNC : 0);
}
#if defined(__APPLE__)
/// A file that holds this text: what is written into a pipe can be read from its other end.
static int holds(const char *t) {
  int p[2];
  if (pipe(p)) return -1;
  fcntl(p[0], F_SETFD, FD_CLOEXEC);
  ssize_t n = write(p[1], t, strlen(t));
  (void) n;
  close(p[1]);
  return p[0];
}
/// Folders that are being read. The system gives their entries one after the other, and Linux as many as there is room for.
static struct { int fd; DIR *d; struct dirent *next; } folders[64];
static int reading;
static pthread_mutex_t folder = PTHREAD_MUTEX_INITIALIZER;
static void leave(int k) { closedir(folders[k].d); folders[k].d = 0; __atomic_sub_fetch(&reading, 1, __ATOMIC_SEQ_CST); }
#endif
int stla_open(const char *path, int flags, uint32_t mode) {
#if defined(__APPLE__)
  if (!strcmp(path, "/proc/sys/kernel/hostname")) { char h[256]; if (gethostname(h, sizeof h - 1)) return said(-1); h[255] = 0; return (int) said(holds(h)); }
#endif
  return (int) said(open(path, own_flags(flags), (mode_t) mode));
}
int stla_close(int fd) {
#if defined(__APPLE__)
  if (__atomic_load_n(&reading, __ATOMIC_SEQ_CST)) {
    pthread_mutex_lock(&folder);
    for (int k = 0; k < 64; k++) if (folders[k].d && folders[k].fd == fd) leave(k);
    pthread_mutex_unlock(&folder);
  }
#endif
  return (int) said(close(fd));
}
int64_t stla_read(int fd, void *b, size_t n) { return said(read(fd, b, n)); }
int64_t stla_write(int fd, const void *b, size_t n) { return said(write(fd, b, n)); }
int64_t stla_lseek(int fd, int64_t at, int whence) { return said(lseek(fd, at, whence)); }
int stla_ftruncate(int fd, int64_t n) { return (int) said(ftruncate(fd, n)); }
int stla_fsync(int fd) { return (int) said(fsync(fd)); }
/// As on Linux on x86-64, see StatBuf in runtime/sys.blood.
typedef struct { uint64_t dev, ino, nlink; uint32_t mode, uid, gid, pad; uint64_t rdev; int64_t size, blksize, blocks; struct timespec atime, mtime, ctime; int64_t rest[3]; } Stat;
_Static_assert(sizeof(Stat) == 144, "StatBuf in runtime/sys.blood has 144 bytes");
static int stat_as(int r, const struct stat *s, Stat *o) {
  if (r) return (int) said(r);
  memset(o, 0, sizeof *o);
  o->dev = (uint64_t) s->st_dev; o->ino = s->st_ino; o->nlink = s->st_nlink; o->mode = s->st_mode; o->uid = s->st_uid; o->gid = s->st_gid; o->rdev = (uint64_t) s->st_rdev;
  o->size = s->st_size; o->blksize = s->st_blksize; o->blocks = s->st_blocks;
#if defined(__APPLE__)
  o->atime = s->st_atimespec; o->mtime = s->st_mtimespec; o->ctime = s->st_ctimespec;
#else
  o->atime = s->st_atim; o->mtime = s->st_mtim; o->ctime = s->st_ctim;
#endif
  return 0;
}
int stla_stat(const char *path, Stat *o) { struct stat s; return stat_as(stat(path, &s), &s, o); }
int stla_lstat(const char *path, Stat *o) { struct stat s; return stat_as(lstat(path, &s), &s, o); }
int stla_fstat(int fd, Stat *o) { struct stat s; return stat_as(fstat(fd, &s), &s, o); }
int stla_access(const char *path, int mode) { return (int) said(access(path, mode)); }
int stla_unlink(const char *path) {
  int r = unlink(path);
#if defined(__APPLE__)
  // For a folder, Linux says so, and others that this is not allowed.
  if (r && errno == EPERM) { struct stat s; errno = !lstat(path, &s) && S_ISDIR(s.st_mode) ? EISDIR : EPERM; }
#endif
  return (int) said(r);
}
int stla_rmdir(const char *path) { return (int) said(rmdir(path)); }
int stla_mkdir(const char *path, uint32_t mode) { return (int) said(mkdir(path, (mode_t) mode)); }
int stla_rename(const char *a, const char *b) { return (int) said(rename(a, b)); }
int stla_replace(const char *a, const char *b) { return stla_rename(a, b); }
/// Only Windows has these names, see windows.c.
int64_t stla_named(int what, const char *path, char *b, size_t n) { errno = 38; return -1; }
int stla_chmod(const char *path, uint32_t mode) { return (int) said(chmod(path, (mode_t) mode)); }
/// Entries of a folder, each one with its number, a word that nobody reads, its length, its kind and its name.
int64_t stla_getdents64(int fd, uint8_t *b, size_t n) {
#if defined(__APPLE__)
  size_t at = 0;
  int k = 0;
  pthread_mutex_lock(&folder);
  while (k < 64 && !(folders[k].d && folders[k].fd == fd)) k++;
  if (k == 64) {
    for (k = 0; k < 64 && folders[k].d; k++);
    int c = k < 64 ? fcntl(fd, F_DUPFD_CLOEXEC, 3) : -1;
    DIR *d = c < 0 ? 0 : fdopendir(c);
    if (!d) { int e = k < 64 ? errno : EMFILE; if (c >= 0) close(c); pthread_mutex_unlock(&folder); errno = linux_error(e); return -1; }
    folders[k].fd = fd; folders[k].d = d; folders[k].next = readdir(d);
    __atomic_add_fetch(&reading, 1, __ATOMIC_SEQ_CST);
  }
  for (struct dirent *e; (e = folders[k].next); folders[k].next = readdir(folders[k].d)) {
    size_t l = strlen(e->d_name), size = (19 + l + 1 + 7) & ~(size_t) 7;
    if (at + size > n) break;
    memset(b + at, 0, size);
    uint64_t ino = e->d_ino;
    memcpy(b + at, &ino, 8);
    b[at + 16] = (uint8_t) size; b[at + 17] = (uint8_t) (size >> 8); b[at + 18] = e->d_type;
    memcpy(b + at + 19, e->d_name, l);
    at += size;
  }
  if (at == 0) leave(k);
  pthread_mutex_unlock(&folder);
  return (int64_t) at;
#else
  return getdents64(fd, b, n);
#endif
}
int64_t stla_readlink(const char *path, char *b, size_t n) {
#if defined(__APPLE__)
  char p[PATH_MAX], r[PATH_MAX];
  uint32_t size = sizeof p;
  const char *t = 0;
  if (!strcmp(path, "/proc/self/cwd")) { t = getcwd(p, sizeof p); if (!t) return said(-1); }
  if (!strcmp(path, "/proc/self/exe")) { if (_NSGetExecutablePath(p, &size)) { errno = 36; return -1; } t = realpath(p, r); if (!t) t = p; }
  if (t) { size_t l = strlen(t); if (l > n) l = n; memcpy(b, t, l); return (int64_t) l; }
#endif
  return said(readlink(path, b, n));
}
int stla_isatty(int fd) { return isatty(fd); }

// ---------------------------------------------------------------- the process and its machine

int stla_getpid(void) { return getpid(); }
void stla_exit(int code) { _exit(code); }
/// The time of day (0), or since some moment (1).
int stla_clock_gettime(int id, struct timespec *t) {
#if defined(__APPLE__)
  return clock_gettime(id == 0 ? CLOCK_REALTIME : CLOCK_UPTIME_RAW, t);
#else
  return clock_gettime(id, t);
#endif
}
int stla_nanosleep(const struct timespec *t, struct timespec *rest) { return nanosleep(t, rest); }
/// Bytes of a page (30), processors (84), and pages of the machine's memory (85).
int64_t stla_sysconf(int name) {
#if defined(__APPLE__)
  if (name == 85) { uint64_t m = 0; size_t n = sizeof m; if (sysctlbyname("hw.memsize", &m, &n, 0, 0)) return -1; return (int64_t) (m / (uint64_t) sysconf(_SC_PAGESIZE)); }
#endif
  return sysconf(name == 30 ? _SC_PAGESIZE : name == 84 ? _SC_NPROCESSORS_ONLN :
#if defined(__APPLE__)
    -1
#else
    name == 85 ? _SC_PHYS_PAGES : name
#endif
  );
}
int stla_affinity(int pid, size_t n, void *mask) {
#if defined(__APPLE__)
  return -1;
#else
  return sched_getaffinity(pid, n, mask);
#endif
}
int64_t stla_getrandom(void *b, size_t n, uint32_t flags) {
#if defined(__APPLE__)
  arc4random_buf(b, n);
  return (int64_t) n;
#else
  return getrandom(b, n, flags);
#endif
}
/// What Java says about the system, where that is not what the program says anyway (Linux, amd64, /tmp): its name (0), its version (1), the processor (2), the folder for temporary files (3), and the home
/// (4) and the name (5) of the user. These two are what the system knows about the user, whatever `HOME` and `USER` say; if it knows nobody, or a home of less than two letters, `HOME` counts, and then there is a question mark.
size_t stla_about(int what, char *b, size_t n) {
  b[0] = 0;
#if defined(__APPLE__)
  if (what == 0) snprintf(b, n, "Mac OS X");
  if (what == 1) { size_t k = n; if (sysctlbyname("kern.osproductversion", b, &k, 0, 0)) b[0] = 0; }
  if (what == 3 && !confstr(_CS_DARWIN_USER_TEMP_DIR, b, n)) b[0] = 0;
#endif
#if defined(__aarch64__)
  if (what == 2) snprintf(b, n, "aarch64");
#elif defined(__APPLE__)
  if (what == 2) snprintf(b, n, "x86_64");
#endif
  if (what == 4 || what == 5) {
    // The program asks for both at its start, before there is another thread.
    static char t[8192]; static struct passwd p, *r; static int asked;
    if (!asked && getpwuid_r(getuid(), &p, t, sizeof t, &r)) r = 0;
    asked = 1;
    const char *s = r ? what == 4 ? p.pw_dir : p.pw_name : 0;
    if (what == 4 && (!s || strlen(s) < 2)) s = getenv("HOME");
    snprintf(b, n, "%s", s && *s ? s : "?");
  }
  b[n - 1] = 0;
  return strlen(b);
}

// ---------------------------------------------------------------- sockets

#if defined(__APPLE__)
/// An address begins with its length and its family there, and on Linux with two bytes for the family.
static const struct sockaddr *own_address(uint8_t *to, const uint8_t *a, size_t *n) { if (*n > 28) *n = 28; memcpy(to, a, *n); to[1] = a[0] == 10 ? AF_INET6 : a[0]; to[0] = (uint8_t) *n; return (const struct sockaddr *) to; }
static void linux_address(uint8_t *a) { a[0] = a[1] == AF_INET6 ? 10 : a[1]; a[1] = 0; }
#else
static const struct sockaddr *own_address(uint8_t *to, const uint8_t *a, size_t *n) { return (const struct sockaddr *) a; }
static void linux_address(uint8_t *a) { }
#endif
int stla_socket(int family, int kind, int protocol) {
#if defined(__APPLE__)
  int f = socket(family == 10 ? AF_INET6 : family, kind & 15, protocol);
  if (f >= 0 && (kind & 0x80000)) fcntl(f, F_SETFD, FD_CLOEXEC);
  return (int) said(f);
#else
  return socket(family, kind, protocol);
#endif
}
int stla_connect(int fd, const uint8_t *a, size_t n) { uint8_t t[28]; const struct sockaddr *p = own_address(t, a, &n); return (int) said(connect(fd, p, (socklen_t) n)); }
int stla_bind(int fd, const uint8_t *a, size_t n) { uint8_t t[28]; const struct sockaddr *p = own_address(t, a, &n); return (int) said(bind(fd, p, (socklen_t) n)); }
int stla_listen(int fd, int backlog) { return (int) said(listen(fd, backlog)); }
int stla_shutdown(int fd, int how) { return (int) said(shutdown(fd, how)); }
int stla_setsockopt(int fd, int level, int name, const void *value, size_t n) {
#if defined(__APPLE__)
  if (level == 1 && name == 2) { level = SOL_SOCKET; name = SO_REUSEADDR; } else if (level == 41 && name == 26) name = IPV6_V6ONLY;
#endif
  return (int) said(setsockopt(fd, level, name, value, (socklen_t) n));
}
int stla_poll(struct pollfd *p, uint64_t n, int ms) { return (int) said(poll(p, (nfds_t) n, ms)); }
int stla_accept(int fd, uint8_t *a, uint32_t *n) { int r = accept(fd, (struct sockaddr *) a, n); if (r >= 0) linux_address(a); return (int) said(r); }
int stla_getsockname(int fd, uint8_t *a, uint32_t *n) { int r = getsockname(fd, (struct sockaddr *) a, n); if (r == 0) linux_address(a); return (int) said(r); }
#if defined(__APPLE__)
/// One address of a name, in the order that Linux has.
typedef struct Address { int32_t flags, family, kind, protocol; uint32_t size, pad; uint8_t *address; char *name; struct Address *next; uint8_t bytes[28]; } Address;
#endif
int stla_getaddrinfo(const char *name, uint64_t service, const uint32_t *hints, uint64_t *out) {
#if defined(__APPLE__)
  struct addrinfo h, *l = 0;
  memset(&h, 0, sizeof h);
  h.ai_socktype = (int) hints[2];
  int e = getaddrinfo(name, 0, &h, &l);
  if (e) return linux_name(e);
  Address *first = 0, **at = &first;
  for (struct addrinfo *i = l; i; i = i->ai_next) {
    if (i->ai_addrlen > 28) continue;
    Address *a = calloc(1, sizeof *a);
    if (!a) break;
    a->family = i->ai_family == AF_INET6 ? 10 : i->ai_family; a->kind = i->ai_socktype; a->protocol = i->ai_protocol; a->size = i->ai_addrlen; a->address = a->bytes;
    memcpy(a->bytes, i->ai_addr, i->ai_addrlen);
    linux_address(a->bytes);
    *at = a;
    at = &a->next;
  }
  freeaddrinfo(l);
  out[0] = (uint64_t) (uintptr_t) first;
  return 0;
#else
  return getaddrinfo(name, 0, (const struct addrinfo *) hints, (struct addrinfo **) out);
#endif
}
void stla_freeaddrinfo(uint64_t list) {
#if defined(__APPLE__)
  for (Address *a = (Address *) (uintptr_t) list, *n; a; a = n) { n = a->next; free(a); }
#else
  if (list) freeaddrinfo((struct addrinfo *) (uintptr_t) list);
#endif
}
/// The name of an address; none is an error.
int stla_getnameinfo(const uint8_t *a, size_t n, char *host, uint32_t size, uint64_t service, uint32_t more, int flags) {
  uint8_t t[28];
  const struct sockaddr *p = own_address(t, a, &n);
  int e = getnameinfo(p, (socklen_t) n, host, size, 0, 0, NI_NAMEREQD);
#if defined(__APPLE__)
  return linux_name(e);
#else
  return e;
#endif
}

// ---------------------------------------------------------------- other programs

int stla_pipe2(int *fds, int flags) {
#if defined(__APPLE__)
  if (pipe(fds)) return (int) said(-1);
  if (flags & 0x80000) for (int k = 0; k < 2; k++) fcntl(fds[k], F_SETFD, FD_CLOEXEC);
  return 0;
#else
  return pipe2(fds, flags);
#endif
}
/// The place for what a program does at its start: 128 bytes, see runtime/sys.blood.
_Static_assert(sizeof(posix_spawn_file_actions_t) <= 128, "more than runtime/sys.blood has");
/// `variables` is the memory that `env` points into. Nothing here needs it, but `env` is only a list of numbers for Blood, which gives back what nobody uses any more.
int stla_posix_spawnp(int *pid, const char *path, void *actions, uint64_t attributes, char *const *args, char *const *env, const char *variables) { pid_t p = 0; int e = posix_spawnp(&p, path, actions, 0, args, env); (void) variables; *pid = p; return linux_error(e); }
int stla_posix_spawn_file_actions_init(void *a) { return posix_spawn_file_actions_init(a); }
int stla_posix_spawn_file_actions_adddup2(void *a, int from, int to) { return posix_spawn_file_actions_adddup2(a, from, to); }
#if defined(__APPLE__)
#pragma clang diagnostic ignored "-Wdeprecated-declarations"
#endif
int stla_posix_spawn_file_actions_addchdir_np(void *a, const char *path) { return posix_spawn_file_actions_addchdir_np(a, path); }
int stla_waitpid(int pid, int *status, int flags) { return (int) said(waitpid(pid, status, flags & 1 ? WNOHANG : 0)); }
int stla_kill(int pid, int signal) { int s = own_signal(signal); if (signal && !s) { errno = 22; return -1; } return (int) said(kill(pid, s)); }

// ---------------------------------------------------------------- the C library

const void *stla_memchr(const void *b, int c, size_t n) { return memchr(b, c, n); }
void *stla_memcpy(void *to, const void *from, size_t n) { return memcpy(to, from, n); }
size_t stla_strlen(const char *s) { return strlen(s); }
/// All parts of a locale (0x1fbf), or only its letters and its messages (0x21).
locale_t stla_newlocale(int parts, const char *name, locale_t base) { return newlocale(parts == 0x21 ? LC_CTYPE_MASK | LC_MESSAGES_MASK : LC_ALL_MASK, name, base); }
void stla_freelocale(locale_t l) { freelocale(l); }
locale_t stla_uselocale(locale_t l) { return uselocale(l); }
/// The name of its messages (0x5ffff), the name of its letters (0xffff), and its encoding.
const char *stla_nl_langinfo_l(int item, locale_t l) {
#if defined(__APPLE__)
  return item == 0x5ffff ? querylocale(LC_MESSAGES_MASK, l) : item == 0xffff ? querylocale(LC_CTYPE_MASK, l) : nl_langinfo_l(CODESET, l);
#else
  return nl_langinfo_l(item, l);
#endif
}
const char *stla_strerror_l(int e, locale_t l) {
#if defined(__APPLE__)
  // The text goes to a place of this thread, because the caller reads it right afterwards.
  static _Thread_local char t[256];
  locale_t old = uselocale(l);
  if (strerror_r(own_error(e), t, sizeof t)) snprintf(t, sizeof t, "Unknown error: %d", e);
  uselocale(old);
  return t;
#else
  return strerror_l(e, l);
#endif
}
const char *stla_gai_strerror(int e) { return gai_strerror(own_name(e)); }
