// The memory of the heap, and what Blood cannot say about it: large pieces at once, and parts of words. All numbers are
// positions in the heap. The Blood side is in memory.blood.
#define _GNU_SOURCE
#include <dlfcn.h>
#include <errno.h>
#include <fcntl.h>
#include <pthread.h>
#include <signal.h>
#include <stddef.h>
#include <stdint.h>
#include <string.h>
#include <sys/mman.h>
#include <sys/resource.h>
#include <unistd.h>
#if defined(__x86_64__)
#include <xmmintrin.h>
#endif

enum { PAGE = 65536 }; // at least a page, on all machines
#if defined(__APPLE__)
#include <libkern/OSCacheControl.h>
extern int stla_linux_signal(int s), stla_own_signal(int s); // system.c
#else
extern void *__libc_calloc(size_t n, size_t size);
extern void __libc_free(void *p);
#endif
static char *heap;
static int given; // how often the program got the heap
static size_t whole; // addresses that belong to it

/// A block of addresses. The system gives memory for a part of it when that is used first, and does not compare its size with the
/// memory that there is: without this, Linux refuses blocks as large as the machine's memory if there is no swap space.
static char *block(size_t bytes, int access) {
  char *p = mmap(0, bytes + PAGE, access, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE, -1, 0);
  if (p == MAP_FAILED || mprotect(p, PAGE, PROT_READ | PROT_WRITE)) return 0;
  p += PAGE;
#if !defined(__APPLE__)
  // What the C library has before a large block, so that it can free this one.
  ((size_t *) p)[-2] = PAGE - 16;
  ((size_t *) p)[-1] = (bytes + 16) | 2;
#endif
  return p;
}

// The heap's array has room for any index that the program can compute, so that no access needs a check, and gets memory only for the part that is used. The program asks for it twice, as
// numbers with 32 and with 64 bits (`mem` and `wide` in runtime/heap.blood), and gets the same memory. These are the first two requests that are so long.
#if defined(__APPLE__)
// These two stand in front of those of the C library for the program itself. The library goes on with its own, and gives large blocks no memory before they are used either.
void *calloc(size_t n, size_t size) {
  static void *(*real)(size_t, size_t);
  size_t bytes;
  if (heap && given < 2 && !__builtin_mul_overflow(n, size, &bytes) && bytes >= (size_t) 1 << 36) { given++; return heap; }
  if (!real) real = (void *(*)(size_t, size_t)) dlsym(RTLD_NEXT, "calloc");
  return real(n, size);
}
void free(void *p) {
  static void (*real)(void *);
  if (!p || p == heap) return;
  if (!real) real = (void (*)(void *)) dlsym(RTLD_NEXT, "free");
  real(p);
}
#else
void *calloc(size_t n, size_t size) {
  size_t bytes;
  if (__builtin_mul_overflow(n, size, &bytes) || bytes < (size_t) 1 << 28 || bytes >> 47) return __libc_calloc(n, size);
  bytes = (bytes + PAGE - 1) & -(size_t) PAGE;
  if (given == 2 || !heap || bytes < (size_t) 1 << 36) return block(bytes, PROT_READ | PROT_WRITE);
  given++;
  return heap;
}
// The heap stays until the program ends.
void free(void *p) { if (p != heap || !p) __libc_free(p); }
#endif

// The remainders of numbers with a point. The C library has a new version of these two since 2.38, which leaves `errno` alone; the results are the same, because they are always exact. With the old ones the program also runs where the C library is
// older, from 2.34 on.
#if defined(__x86_64__) && defined(__GLIBC__)
__asm__(".symver stla_fmod, fmod@GLIBC_2.2.5\n.symver stla_fmodf, fmodf@GLIBC_2.2.5");
extern double stla_fmod(double, double);
extern float stla_fmodf(float, float);
__attribute__((visibility("hidden"))) double fmod(double a, double b) { return stla_fmod(a, b); }
__attribute__((visibility("hidden"))) float fmodf(float a, float b) { return stla_fmodf(a, b); }
#endif

/// Takes the addresses for the heap, of which the program uses the first `bytes`. Where the system limits addresses (`ulimit -v`), it
/// takes no more than these. Then a wrong index, which only a mistake in the runtime could make, is not sure to stop the program.
int stla_reserve(size_t most, size_t bytes) {
  heap = block(whole = most, PROT_NONE);
  if (!heap) heap = block(whole = (bytes + PAGE - 1) & -(size_t) PAGE, PROT_NONE);
  return heap ? 0 : -1;
}
/// Gives memory behind the part that the program uses. Both numbers are multiples of a page.
int stla_extend(size_t at, size_t bytes) { return at + bytes <= whole ? mprotect(heap + at, bytes, PROT_READ | PROT_WRITE) : -1; }
/// Takes memory back that the program does not need. If the system refuses, the program has more than it should, and nothing else changes.
void stla_give_back(size_t at, size_t bytes) {
#if defined(__APPLE__)
  // There, `madvise` leaves the old words where they are. New memory in the same place has zeros.
  mmap(heap + at, bytes, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_FIXED, -1, 0);
#else
  madvise(heap + at, bytes, MADV_DONTNEED);
#endif
}

/// The native stack of threads that start from now on. Blood asks for 8 MiB for each, and it asks this function, which stands in front of the one of the
/// C library.
static size_t stacks;
int pthread_attr_setstacksize(pthread_attr_t *a, size_t n) {
  static int (*real)(pthread_attr_t *, size_t);
  if (!real) real = (int (*)(pthread_attr_t *, size_t)) dlsym(RTLD_NEXT, "pthread_attr_setstacksize");
  n = n < stacks ? stacks : n;
  return real(a, (n + PAGE - 1) & -(size_t) PAGE); // some systems refuse a part of a page
}
void stla_stacks(size_t bytes) { stacks = bytes; }

/// Java ignores two signals: who writes to a pipe or a socket that nobody reads any more, or more into a file than the system allows (`ulimit -f`), gets an
/// error and goes on. With a function that does nothing, programs that this one starts do not inherit that, as with Java.
static void quiet(int s) { (void) s; }
void stla_pipes(void) {
  struct sigaction a;
  memset(&a, 0, sizeof a);
  a.sa_handler = quiet;
  a.sa_flags = SA_RESTART;
  sigemptyset(&a.sa_mask);
  sigaction(SIGPIPE, &a, 0);
  sigaction(SIGXFSZ, &a, 0);
}

/// Signals that the program hears of. A signal can come at any place, so all it does is to write its number into a pipe, and a thread waits at the other end.
#if defined(__APPLE__)
#define LINUX(s) stla_linux_signal(s)
#else
#define LINUX(s) s
#endif
static int hear[2] = {-1, -1};
static void heard(int s) { int e = errno; unsigned char b = (unsigned char) LINUX(s); ssize_t n = write(hear[1], &b, 1); (void) n; errno = e; }
int stla_signal_set(int s, int kind) {
  struct sigaction a, old;
#if defined(__APPLE__)
  s = stla_own_signal(s);
#endif
  if (sigaction(s, 0, &old)) return -1;
  if (kind >= 0) {
    if (kind == 2 && hear[0] < 0) {
      // Not in the place of an input or output that is closed.
      int p[2];
      if (pipe(p)) return -1;
      hear[1] = fcntl(p[1], F_DUPFD_CLOEXEC, 3);
      hear[0] = fcntl(p[0], F_DUPFD_CLOEXEC, 3);
      close(p[0]);
      close(p[1]);
    }
    memset(&a, 0, sizeof a);
    a.sa_handler = kind == 0 ? SIG_DFL : kind == 1 ? SIG_IGN : kind == 2 ? heard : quiet;
    a.sa_flags = SA_RESTART;
    sigfillset(&a.sa_mask);
    if (sigaction(s, &a, 0)) return -1;
  }
  return old.sa_handler == SIG_DFL ? 0 : old.sa_handler == SIG_IGN ? 1 : old.sa_handler == heard ? 2 : 3;
}
int stla_signal_next(void) {
  unsigned char b;
  for (;;) {
    ssize_t n = read(hear[0], &b, 1);
    if (n == 1) return b;
    if (n == 0 || errno != EINTR) return -1;
  }
}

/// How many addresses the program may use; 0 if there is no limit.
size_t stla_limit(void) { struct rlimit l; return getrlimit(RLIMIT_AS, &l) || l.rlim_cur == RLIM_INFINITY ? 0 : l.rlim_cur; }

/// How much of a block the system gives: all of it, unless it was told to count addresses as memory.
size_t stla_fits(size_t bytes) {
  for (size_t n = bytes; n > PAGE; n /= 2) {
    char *p = block(n, PROT_READ | PROT_WRITE);
    if (p) { munmap(p - PAGE, n + PAGE); return n == bytes ? n : n / 2; }
  }
  return PAGE;
}

/// Gives the first bytes of the heap memory.
int stla_commit(size_t bytes) { return mprotect(heap, bytes, PROT_READ | PROT_WRITE); }

/// The processor that generated code is for: 1 for x86-64, 2 for ARM with 64 bits, 0 for others, which have none.
int32_t stla_processor(void) {
#if defined(__x86_64__)
  return 1;
#elif defined(__aarch64__)
  return 2;
#else
  return 0;
#endif
}

/// Code that the program has made. A page can be written or run, never both at once. An ARM processor reads instructions through a cache of their own, which doesn't notice that something was written, so it has to be told.
size_t stla_code(const uint8_t *code, size_t n) {
#if defined(__APPLE__) && defined(__aarch64__)
  // A Mac with an ARM processor only has pages for this if they are marked as such. Then each thread for itself can either write all of them or run them, and all threads begin with the second. So the others go on with their code while this one writes.
  char *p = mmap(0, n, PROT_READ | PROT_WRITE | PROT_EXEC, MAP_PRIVATE | MAP_ANONYMOUS | MAP_JIT, -1, 0);
  if (p == MAP_FAILED) return 0;
  pthread_jit_write_protect_np(0);
  memcpy(p, code, n);
  pthread_jit_write_protect_np(1);
  sys_icache_invalidate(p, n);
  return (size_t) p;
#elif defined(__x86_64__) || defined(__aarch64__)
  char *p = mmap(0, n, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
  if (p == MAP_FAILED) return 0;
  memcpy(p, code, n);
  __builtin___clear_cache(p, p + n);
  if (mprotect(p, n, PROT_READ | PROT_EXEC)) { munmap(p, n); return 0; }
  return (size_t) p;
#else
  return 0;
#endif
}
void stla_code_free(size_t at, size_t n) { munmap((void *) at, n); }
size_t stla_heap(void) { return (size_t) heap; }
/// Runs generated code. Another thread can have written it. On ARM this one may have read what stood there before, long ago, and only forgets that when it is told: the caller has got the address after the code was complete, and `isb` comes after that.
uint64_t stla_enter(size_t at, uint64_t *regs, uint64_t *out, uint64_t *table) {
#if defined(__aarch64__)
  __asm__ volatile("isb" : : : "memory");
#endif
  return ((uint64_t (*)(uint64_t *, uint64_t *, uint64_t *)) at)(regs, out, table);
}

/// The first 12 bits of 1 / x. Java's functions begin with this instruction, and some of their results depend on what the processor makes of it.
uint32_t stla_reciprocal(uint32_t x) {
  union { uint32_t i; float f; } u = {x};
#if defined(__x86_64__)
  __m128 v = _mm_rcp_ss(_mm_set_ss(u.f));
  _mm_store_ss(&u.f, v);
#else
  u.f = __builtin_rintf(4096 / u.f) / 4096;
#endif
  return u.i;
}

/// Sets words to 0 that no other thread knows.
void stla_clear(size_t at, size_t n) { memset((uint32_t *) heap + at, 0, n * 4); }

// Java promises that an element of an array is read and written as a whole, and that its neighbors stay as they are, whatever
// other threads do at the same time. So a byte or a char is written on its own, and copies never split a char or a word. The C
// library's memmove does not promise that. What these functions do is what the processor does for one instruction: it does not
// tear an element that lies at a multiple of its size.
void stla_put8(size_t at, uint32_t v) { __atomic_store_n((uint8_t *) heap + at, (uint8_t) v, __ATOMIC_RELAXED); }
void stla_put16(size_t at, uint32_t v) { __atomic_store_n((uint16_t *) heap + at, (uint16_t) v, __ATOMIC_RELAXED); }

#define MOVE(k) typedef T P(k) __attribute__((vector_size(k), aligned(sizeof(T)), may_alias));
#define ONE(k, at) *(P(k) *) (a + (at)) = *(const P(k) *) (b + (at))
#define COPY(name) \
__attribute__((no_builtin)) void name(size_t to, size_t from, size_t n) { \
  T *a = (T *) heap + to; const T *b = (const T *) heap + from; \
  size_t i = 0; \
  if (to - from >= n) { /* what is read does not begin before the target and end in it */ \
    for (; n - i >= 32 / sizeof(T); i += 32 / sizeof(T)) ONE(32, i); \
    if (n - i >= 16 / sizeof(T)) { ONE(16, i); i += 16 / sizeof(T); } \
    if (n - i >= 8 / sizeof(T)) { ONE(8, i); i += 8 / sizeof(T); } \
    for (; i < n; i++) a[i] = b[i]; \
  } else { \
    for (; n >= 32 / sizeof(T); ) { n -= 32 / sizeof(T); ONE(32, n); } \
    if (n >= 16 / sizeof(T)) { n -= 16 / sizeof(T); ONE(16, n); } \
    if (n >= 8 / sizeof(T)) { n -= 8 / sizeof(T); ONE(8, n); } \
    for (; n > 0; ) { n--; a[n] = b[n]; } \
  } \
}

/// Copies elements of an array. The two ranges may overlap.
#define T uint32_t
#define P(k) words##k
MOVE(32) MOVE(16) MOVE(8) COPY(stla_copy32)
#undef T
#undef P
#define T uint16_t
#define P(k) chars##k
MOVE(32) MOVE(16) MOVE(8) COPY(stla_copy16)
void stla_copy8(size_t to, size_t from, size_t n) { memmove(heap + to, heap + from, n); }

/// Copies words of the program into the heap.
void stla_words(size_t to, const uint32_t *from, size_t n) { memcpy((uint32_t *) heap + to, from, n * 4); }

// ---------------------------------------------------------------- the processor

// Blood lets Clang use what most processors have: AVX2 for x86-64, and for ARM the atomic instructions and dot products of ARMv8.2. On an older one the program would end with "Illegal instruction" before it says anything. So this runs before all else, and must not use any of that itself.
#if defined(__linux__) && defined(__x86_64__)
__attribute__((constructor(101), target("arch=x86-64"), noinline)) static void old(void) {
  __builtin_cpu_init();
  if (__builtin_cpu_supports("avx2") && __builtin_cpu_supports("bmi2") && __builtin_cpu_supports("fma")) return;
  static const char m[] = "sTLA+ needs a processor with AVX2 (Intel since 2013, AMD since 2015), and this one does not have it.\n";
  if (write(2, m, sizeof m - 1)) {}
  _exit(1);
}
#elif defined(__linux__) && defined(__aarch64__)
#include <sys/auxv.h>
__attribute__((constructor(101), target("arch=armv8-a"), noinline)) static void old(void) {
  unsigned long h = getauxval(AT_HWCAP);
  if ((h & (1UL << 8)) && (h & (1UL << 20))) return; // HWCAP_ATOMICS, HWCAP_ASIMDDP
  static const char m[] = "sTLA+ needs a processor with ARMv8.2, such as a Raspberry Pi 5 or an AWS Graviton2, and this one is older.\n";
  if (write(2, m, sizeof m - 1)) {}
  _exit(1);
}
#endif
