// The functions of the system that sys.blood names. On every system they take and give the numbers of Linux on x86-64: flags, errors, and the places in structures. So nothing else in the program has to know where it
// runs. What the TLA+ tools need as well comes from their file, with names that begin with `stla_`; the others are here and begin with `sm_`.
#include "../../runtime/native/system.c"
#include <pthread.h>
#include <sys/mman.h>
#include <sys/resource.h>

int sm_chdir(const char *path) { return (int) said(chdir(path)); }
void sm_exit(int code) { exit(code); }
/// Three numbers for each stream: its descriptor (32 bits), what to wait for, and what there is (16 bits each).
int sm_poll(struct pollfd *p, uint64_t n, int ms) { return (int) said(poll(p, (nfds_t) n, ms)); }
/// Seconds and microseconds of the program: its own and those of the system for it.
int sm_getrusage(int who, int64_t *o) {
  struct rusage u;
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
/// Whether there is room for n bytes: Linux refuses more than memory and swap together, and more than `ulimit -v` leaves.
int sm_room(uint64_t n) {
  char *p = mmap(0, n, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
  return p != MAP_FAILED && !munmap(p, n);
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

// Blood gives the threads of its pool 8 MB each and has no way to ask for more, but code that was ML is deeply recursive: some theories need more than 40 MB.

/// The lowest part of a stack cannot be used, so that its end is an error and not other memory.
enum { GUARD = 65536 };

/// Blood calls this function of the C library for each thread that it starts; this one stands in for it. A stack gets 1 GiB of addresses, of which only the used part becomes memory, or a 64th of what the process may
/// have (ulimit -v).
int pthread_attr_setstacksize(pthread_attr_t *attr, size_t size) {
  static const char text[] = "There is no room for the stack of another thread: the limit on address space (ulimit -v) is too low.\n";
  struct rlimit limit;
  size_t n = (size_t) 1 << 30;
  int flags = MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE;
#if defined(MAP_STACK)
  flags |= MAP_STACK;
#endif
  if (getrlimit(RLIMIT_AS, &limit) == 0) while (n > size && n > limit.rlim_cur / 64) n /= 2;
  for (; n >= size && n > 0; n /= 2) {
    char *p = mmap(0, n, PROT_READ | PROT_WRITE, flags, -1, 0);
    if (p == MAP_FAILED) continue;
    mprotect(p, GUARD, PROT_NONE);
    return pthread_attr_setstack(attr, p, n);
  }
  // Blood would go on, and others would wait for this thread for ever.
  _exit(write(2, text, sizeof text - 1) < 0 ? 2 : 1);
}
/// How many bytes the thread that calls this has for its stack, from here on.
size_t stack_left(void) {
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
  return here < (char *) low + GUARD ? 0 : (size_t) (here - (char *) low) - GUARD;
}
