// The memory of the heap, and what Blood cannot say about it: large pieces at once, and parts of words. All numbers are
// positions in the heap. The Blood side is in memory.blood.
#define _GNU_SOURCE
#include <stddef.h>
#include <stdint.h>
#include <string.h>
#if defined(__x86_64__)
#include <xmmintrin.h>
#endif

enum { PAGE = 65536, ALIGN = 1 << 21 }; // at least a page, on all machines; a large page
/// The heap: addresses for more than the program uses, and memory for a part of them.
static char *heap;
static size_t whole;
/// An address and a length, as Blood has them in a view of memory. The caller reads it at once.
typedef struct { void *at; size_t n; } View;

#if !defined(_WIN32)
#include <errno.h>
#include <fcntl.h>
#include <pthread.h>
#include <signal.h>
#include <sys/mman.h>
#include <sys/resource.h>
#include <unistd.h>
#if defined(__APPLE__)
#include <libkern/OSCacheControl.h>
extern int stla_linux_signal(int s), stla_own_signal(int s); // system.c
#endif

/// A block of addresses. The system gives memory for a part of it when that is used first, and does not compare its size with the
/// memory that there is: without this, Linux refuses blocks as large as the machine's memory if there is no swap space.
static char *block(size_t bytes, int access) {
  char *p = mmap(0, bytes, access, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE, -1, 0);
  return p == MAP_FAILED ? 0 : p;
}

/// Takes the memory of a part away, but not its addresses.
static void forget(char *p, size_t bytes) {
#if defined(__APPLE__)
  // There, `madvise` leaves the old words where they are. New memory in the same place has zeros.
  mmap(p, bytes, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_FIXED, -1, 0);
#else
  madvise(p, bytes, MADV_DONTNEED);
#endif
}

// The heap's array has room for any index that the program can compute, so that no access needs a check, and gets memory only for the part that is used. The program looks at the same memory as numbers with 32 and with 64 bits (`mem` and `wide` in
// runtime/heap.blood).

/// Whether the program wants small pages only, see `stla_commit`. Then each large piece of memory that it takes says so, for systems that give large pages to everybody.
static int narrow;
static void small(void *p, size_t n) {
#if defined(MADV_NOHUGEPAGE)
  if (narrow) madvise(p, n, MADV_NOHUGEPAGE);
#endif
}

/// Asks for large pages there, see `stla_commit`. False if the program wants none, or the system has none. On ARM, a system can have pages of 64 KB, and its large ones have 512 MB then: that is too much for a small run.
static int wide(void *p, size_t n) {
#if defined(MADV_HUGEPAGE)
  return !narrow && sysconf(_SC_PAGESIZE) == 4096 && !madvise(p, n, MADV_HUGEPAGE);
#else
  (void) p, (void) n;
  return 0;
#endif
}

/// A block of addresses outside of the heap; 0 if there is none. A page of it gets memory, with zeros, when somebody uses it first.
size_t stla_block(size_t bytes) {
  void *p = mmap(0, bytes, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE, -1, 0);
  if (p == MAP_FAILED) return 0;
  small(p, bytes);
  return (size_t) p;
}
/// From now on a part of a block gets its memory in large pages, where the system has some. Whoever asks for that uses all of it.
void stla_large(size_t at, size_t bytes) { wide((void *) at, bytes); }
/// Gives a whole block back.
void stla_leave(size_t at, size_t bytes) { munmap((void *) at, bytes); }
/// Gives the memory of a part of a block back, and keeps its addresses: whoever uses it again finds zeros. `bytes` is a multiple of 65536, `at` only one of the page size: the system promises no more for a block.
void stla_drop(size_t at, size_t bytes) { forget((char *) at, bytes); }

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
  // It begins at a multiple of 2 MB, so that its large pages are where start.blood wants them.
  heap = block((whole = most) + ALIGN, PROT_NONE);
  if (heap) heap = (char *) (((size_t) heap + ALIGN - 1) & -(size_t) ALIGN);
  if (!heap) heap = block(whole = (bytes + PAGE - 1) & -(size_t) PAGE, PROT_NONE);
  return heap ? 0 : -1;
}
/// Gives memory behind the part that the program uses. Both numbers are multiples of a page.
/// With `stack`, it's the shadow stack of a thread. Nearly all of them need less than a page, so they want small ones, also where the system gives large pages to everybody: with these, each thread would have 2 MB there.
int stla_extend(size_t at, size_t bytes, int stack) {
  if (at + bytes > whole || mprotect(heap + at, bytes, PROT_READ | PROT_WRITE)) return -1;
#if defined(MADV_NOHUGEPAGE)
  if (stack) madvise(heap + at, bytes, MADV_NOHUGEPAGE);
#endif
  return 0;
}
#if defined(MADV_HUGEPAGE)
/// So many bytes of the heap ask for large pages, see `stla_commit`.
static size_t large;
#endif
/// A new array gets this part of the heap. Some programs make large arrays and only fill them when they have much to do: TLC has two of 8 MB for each run with several workers. But a large page is there as a whole as soon as somebody uses one word in it. So the first and the last one of an array, in which
/// others have a part too, are small ones. Those between are large, and not there as long as nobody uses them. An array that has no large page for itself stays as it is.
void stla_array(size_t at, size_t bytes) {
#if defined(MADV_HUGEPAGE)
  size_t end = at + bytes, first = (at + ALIGN - 1) & -(size_t) ALIGN, last = end & -(size_t) ALIGN;
  if (end > large || first >= last) return;
  if (at < first) madvise(heap + at, first - at, MADV_NOHUGEPAGE);
  if (last < end) madvise(heap + last, end - last, MADV_NOHUGEPAGE);
#else
  (void) at;
  (void) bytes;
#endif
}
/// Takes memory back that the program does not need. If the system refuses, the program has more than it should, and nothing else changes.
void stla_give_back(size_t at, size_t bytes) {
  forget(heap + at, bytes);
#if defined(MADV_HUGEPAGE)
  // The system looks for large pages of which only a part is used, and gives them the rest again. When the first part goes back, all of the heap has been used, so it hardly gets new pages after that.
  if (large) { madvise(heap, large, MADV_NOHUGEPAGE); large = 0; }
#endif
}

/// Starts a thread with so many bytes of native stack, 8 MiB at least. It runs `stla_thread` in gates.blood, and nobody waits for its end.
extern void stla_thread(uint32_t id);
static void *begin(void *id) {
#if defined(__linux__)
  pthread_attr_t a;
  void *p;
  size_t n;
  if (narrow && !pthread_getattr_np(pthread_self(), &a)) { if (!pthread_attr_getstack(&a, &p, &n)) small(p, n); pthread_attr_destroy(&a); }
#endif
  stla_thread((uint32_t) (size_t) id);
  return 0;
}
int stla_fork(uint32_t id, size_t stack) {
  pthread_attr_t a;
  pthread_t t;
  if (stack < 8 << 20) stack = 8 << 20;
  int e = pthread_attr_init(&a);
  if (e) return e;
  pthread_attr_setdetachstate(&a, PTHREAD_CREATE_DETACHED);
  e = pthread_attr_setstacksize(&a, (stack + PAGE - 1) & -(size_t) PAGE); // some systems refuse a part of a page
  if (!e) e = pthread_create(&t, &a, begin, (void *) (size_t) id);
  pthread_attr_destroy(&a);
  return e;
}
void stla_rest(void) { pause(); }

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
/// Open files, before there is another thread. With `more`, the program may have as many as the system allows, as in Java: it raises its limit itself, and programs that it starts get that, too. On a Mac it asks for 10,240 at most (OPEN_MAX), as the manual of `setrlimit` there wants it. It never lowers what somebody has set.
void stla_files(int more) {
  struct rlimit l;
  if (more && getrlimit(RLIMIT_NOFILE, &l) == 0) {
    rlim_t most = l.rlim_max;
#if defined(__APPLE__)
    if (most > 10240) most = 10240;
#endif
    if (most > l.rlim_cur) { l.rlim_cur = most; setrlimit(RLIMIT_NOFILE, &l); }
  }
#if defined(__linux__)
  // Linux has room for 64 of them at first. If a program with several threads needs more, the call that opens the next file waits until no processor looks into the old table any more, often for 20 milliseconds. TLC opens some files for each worker, so 32 workers come to 111. Now nobody has to wait. Where fewer
  // files are allowed, it asks for less.
  for (int n = 1000; n > 64; n /= 2) { int f = fcntl(2, F_DUPFD_CLOEXEC, n); if (f >= 0) { close(f); break; } }
#endif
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
    if (p) { munmap(p, n); return n == bytes ? n : n / 2; }
  }
  return PAGE;
}

/// Gives the first bytes of the heap memory, and asks for large pages there: the system clears one of 2 MB in half the time of the 512 small ones that would be in its place, and the processor finds an address in it faster. Many systems, Ubuntu too, only
/// give them to those who ask. Where there are none, or the system refuses, nothing changes. The tables of the compiler's store ask, too (`stla_large`), but not its rows, see `Blocks.all`, and not a thread's stack, of which a program uses little.
/// Large pages take more memory, because what is empty in one is there, too. With `-XX:-UseTransparentHugePages`, `pages` is 0, and the program says for its own memory that it wants none. In Java this option only means that the program does not ask. The system has a switch for a whole
/// process, too (`PR_SET_THP_DISABLE`), but programs that this one starts would inherit it.
int stla_commit(size_t bytes, int pages) {
  if (mprotect(heap, bytes, PROT_READ | PROT_WRITE)) return -1;
  narrow = !pages;
  small(heap, whole);
#if defined(MADV_HUGEPAGE)
  if (wide(heap, bytes)) large = bytes;
#endif
  return 0;
}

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
/// Runs generated code. Another thread can have written it. On ARM this one may have read what stood there before, long ago, and only forgets that when it is told: the caller has got the address after the code was complete, and `isb` comes after that.
uint64_t stla_enter(size_t at, uint64_t *regs, uint64_t *out, uint64_t *table) {
#if defined(__aarch64__)
  __asm__ volatile("isb" : : : "memory");
#endif
  return ((uint64_t (*)(uint64_t *, uint64_t *, uint64_t *)) at)(regs, out, table);
}

#else
#define WIN32_LEAN_AND_MEAN
#include <windows.h>

// Windows counts memory as soon as somebody may use it, and gives no more than there is, together with its page file. So nothing has memory at the start. A thread that touches a place without it gets here (`touched`), and goes on when it has some:
// that is what Linux and macOS do by themselves. Places that nobody may use, because `stla_commit` and `stla_extend` have not named them, stay an error, as there.
enum { PIECE = 1 << 20, UNIT = 1 << 15 }; // how much comes at once, and the unit of `named`: a block of the collector
static size_t rounded(size_t n, size_t to) { return (n + to - 1) & -to; }
static unsigned char *named; // a bit for each unit of the heap
/// The blocks outside of the heap, in no order; a place with the address 0 is free. Whoever looks for one while others come and go only has to find those that are there all the time.
static struct Blocks { struct { size_t at, n; } of[500]; struct Blocks *next; } blocks;
static SRWLOCK coming = SRWLOCK_INIT;
static size_t least(size_t a, size_t b) { return a < b ? a : b; }
static int may(size_t at) { return __atomic_load_n(&named[at / UNIT / 8], __ATOMIC_ACQUIRE) >> (at / UNIT % 8) & 1; }
static void lost(size_t n) {
  char m[] = "#\n# There is insufficient memory to continue.\n# Windows did not give           more bytes.\n", *p = strstr(m, "           more") + 10;
  for (; n > 0; n /= 10) *--p = (char) ('0' + n % 10);
  DWORD w;
  WriteFile(GetStdHandle(STD_OUTPUT_HANDLE), m, sizeof m - 1, &w, 0);
  TerminateProcess(GetCurrentProcess(), 1);
}
static LONG CALLBACK touched(EXCEPTION_POINTERS *e) {
  const EXCEPTION_RECORD *r = e->ExceptionRecord;
  if (r->ExceptionCode != EXCEPTION_ACCESS_VIOLATION || r->NumberParameters < 2 || r->ExceptionInformation[0] > 1) return EXCEPTION_CONTINUE_SEARCH;
  size_t a = r->ExceptionInformation[1], at = a - (size_t) heap, from, n;
  if (at < whole) {
    if (!may(at)) return EXCEPTION_CONTINUE_SEARCH;
    // The part of the piece around this place that may be used.
    for (from = at & -(size_t) UNIT; from % PIECE != 0 && may(from - UNIT); from -= UNIT);
    for (n = UNIT; (from + n) % PIECE != 0 && from + n < whole && may(from + n); n += UNIT);
    from += (size_t) heap;
  } else {
    size_t b = 0;
    from = n = 0;
    for (struct Blocks *l = &blocks; l && !b; l = __atomic_load_n(&l->next, __ATOMIC_ACQUIRE))
      for (int i = 0; i < 500 && !b; i++) { from = __atomic_load_n(&l->of[i].at, __ATOMIC_ACQUIRE); n = l->of[i].n; if (from && a - from < n) b = from; }
    if (!b) return EXCEPTION_CONTINUE_SEARCH;
    from = a - (a - b) % PIECE;
    n = least(PIECE, b + n - from);
  }
  if (!VirtualAlloc((void *) from, n, MEM_COMMIT, PAGE_READWRITE)) lost(n);
  return EXCEPTION_CONTINUE_EXECUTION;
}

int stla_reserve(size_t most, size_t bytes) {
  heap = VirtualAlloc(0, whole = most, MEM_RESERVE, PAGE_READWRITE);
  if (!heap) heap = VirtualAlloc(0, whole = rounded(bytes, PAGE), MEM_RESERVE, PAGE_READWRITE);
  named = heap ? VirtualAlloc(0, whole / UNIT / 8 + 1, MEM_RESERVE | MEM_COMMIT, PAGE_READWRITE) : 0;
  return named && AddVectoredExceptionHandler(1, touched) ? 0 : -1;
}
/// Names a part of the heap that may be used from now on.
int stla_extend(size_t at, size_t bytes, int stack) {
  (void) stack;
  if (at + bytes > whole) return -1;
  for (size_t u = at / UNIT, z = rounded(at + bytes, UNIT) / UNIT; u < z; u++) __atomic_fetch_or(&named[u / 8], (unsigned char) (1 << u % 8), __ATOMIC_RELEASE);
  return 0;
}
int stla_commit(size_t bytes, int pages) { (void) pages; return stla_extend(0, bytes, 0); }
/// The next one who touches it gets new memory, with zeros.
void stla_give_back(size_t at, size_t bytes) { VirtualFree(heap + at, bytes, MEM_DECOMMIT); }
void stla_array(size_t at, size_t bytes) { (void) at; (void) bytes; }
size_t stla_block(size_t bytes) {
  size_t p = (size_t) VirtualAlloc(0, bytes, MEM_RESERVE, PAGE_READWRITE);
  if (!p) return 0;
  AcquireSRWLockExclusive(&coming);
  struct Blocks *l = &blocks;
  int i = 0;
  while (l->of[i].at) {
    if (++i < 500) continue;
    i = 0;
    if (!l->next) __atomic_store_n(&l->next, VirtualAlloc(0, sizeof *l, MEM_RESERVE | MEM_COMMIT, PAGE_READWRITE), __ATOMIC_RELEASE);
    l = l->next;
    if (!l) break;
  }
  if (l) { l->of[i].n = bytes; __atomic_store_n(&l->of[i].at, p, __ATOMIC_RELEASE); }
  ReleaseSRWLockExclusive(&coming);
  if (!l) { VirtualFree((void *) p, 0, MEM_RELEASE); return 0; }
  return p;
}
void stla_leave(size_t at, size_t bytes) {
  AcquireSRWLockExclusive(&coming);
  for (struct Blocks *l = &blocks; l; l = l->next) for (int i = 0; i < 500; i++) if (l->of[i].at == at) __atomic_store_n(&l->of[i].at, 0, __ATOMIC_RELEASE);
  ReleaseSRWLockExclusive(&coming);
  VirtualFree((void *) at, 0, MEM_RELEASE);
}
void stla_drop(size_t at, size_t bytes) { VirtualFree((void *) at, bytes, MEM_DECOMMIT); }
/// Windows only has large pages for users who may lock memory.
void stla_large(size_t at, size_t bytes) { (void) at, (void) bytes; }
size_t stla_limit(void) { return 0; }
size_t stla_fits(size_t bytes) {
  for (size_t n = bytes; n > PAGE; n /= 2) { void *p = VirtualAlloc(0, n, MEM_RESERVE, PAGE_READWRITE); if (p) { VirtualFree(p, 0, MEM_RELEASE); return n == bytes ? n : n / 2; } }
  return PAGE;
}

/// Starts a thread with so many bytes of native stack, 8 MiB at least: addresses, which get memory when the stack grows. It runs `stla_thread` in gates.blood, and nobody waits for its end.
extern void stla_thread(uint32_t id);
static DWORD WINAPI begin(void *id) { stla_thread((uint32_t) (size_t) id); return 0; }
int stla_fork(uint32_t id, size_t stack) {
  HANDLE t = CreateThread(0, rounded(stack < 8 << 20 ? 8 << 20 : stack, PAGE), begin, (void *) (size_t) id, STACK_SIZE_PARAM_IS_A_RESERVATION, 0);
  if (!t) return -1;
  CloseHandle(t);
  return 0;
}
void stla_rest(void) { Sleep(INFINITE); }

int32_t stla_processor(void) {
#if defined(__x86_64__)
  return 1;
#else
  return 0;
#endif
}
size_t stla_code(const uint8_t *code, size_t n) {
  DWORD old;
  char *p = VirtualAlloc(0, n, MEM_RESERVE | MEM_COMMIT, PAGE_READWRITE);
  if (!p) return 0;
  memcpy(p, code, n);
  if (!VirtualProtect(p, n, PAGE_EXECUTE_READ, &old)) { VirtualFree(p, 0, MEM_RELEASE); return 0; }
  FlushInstructionCache(GetCurrentProcess(), p, n);
  return (size_t) p;
}
void stla_code_free(size_t at, size_t n) { (void) n; VirtualFree((void *) at, 0, MEM_RELEASE); }
#if defined(__x86_64__)
/// Runs generated code, which is written for the calls of Linux: the three arguments come in rdi, rsi and rdx. Windows has them in other registers, and wants rdi, rsi and xmm6 to xmm15 back as they were. The code uses no vector registers, so
/// two are enough.
__attribute__((naked)) uint64_t stla_enter(size_t at, uint64_t *regs, uint64_t *out, uint64_t *table) {
  __asm__(".seh_proc stla_enter\n pushq %rdi\n .seh_pushreg %rdi\n pushq %rsi\n .seh_pushreg %rsi\n subq $8, %rsp\n .seh_stackalloc 8\n .seh_endprologue\n"
          " movq %rdx, %rdi\n movq %r8, %rsi\n movq %r9, %rdx\n callq *%rcx\n addq $8, %rsp\n popq %rsi\n popq %rdi\n retq\n .seh_endproc");
}
#else
uint64_t stla_enter(size_t at, uint64_t *regs, uint64_t *out, uint64_t *table) { return 0; }
#endif
#endif

size_t stla_heap(void) { return (size_t) heap; }
/// Where a new thread finds what all of them share: see `World` in gates.blood.
size_t stla_world(void) { static View v; return (size_t) &v; }
/// A view of memory, as Blood has it: the address and `n` elements. That of the heap, or of a new block outside of it with so many bytes: with `n` = 0, as many numbers with 64 bits as it has.
const View *stla_view(size_t bytes, size_t n) {
  static View v;
  v.at = bytes ? (void *) stla_block(bytes) : heap;
  v.n = !v.at ? 0 : n ? n : bytes / 8;
  return &v;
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

#include "times.h"

/// Sets words to 0 that no other thread knows.
void stla_clear(size_t at, size_t n) { memset((uint32_t *) heap + at, 0, n * 4); }

/// The system reads a file right into the heap, or writes from it: `at` counts bytes. The array is alive as long as somebody waits for that, and nothing in the heap ever moves.
int64_t stla_read(int fd, void *b, size_t n), stla_write(int fd, const void *b, size_t n); // system.c, windows.c
static void *room_at(size_t at, size_t n) {
#if defined(_WIN32)
  // Windows does not ask `touched` for a page without memory, the call would fail.
  for (size_t i = at & ~(size_t) 4095; i < at + n; i += 4096) (void) *(volatile char *) (heap + i);
#endif
  return heap + at;
}
int64_t stla_read_in(int fd, size_t at, size_t n) { return stla_read(fd, room_at(at, n), n); }
int64_t stla_write_from(int fd, size_t at, size_t n) { return stla_write(fd, room_at(at, n), n); }
/// Bytes from outside of the heap.
void stla_put_bytes(size_t at, const void *b, size_t n) { memcpy(room_at(at, n), b, n); }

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
typedef uint8_t Bytes16 __attribute__((vector_size(16), aligned(1), may_alias)); typedef uint16_t Chars16 __attribute__((vector_size(32), aligned(2), may_alias)); typedef uint16_t Chars8 __attribute__((vector_size(16), aligned(2), may_alias)); typedef uint64_t Two64 __attribute__((vector_size(16)));
/// UTF-8 as chars, the way Java decodes it: a broken sequence gives one U+FFFD for each part that can't go on. Nearly all texts have only ASCII letters, so these go sixteen at a time. How many chars it makes, at most `most`. Without `a` it only counts them.
static inline __attribute__((always_inline)) size_t utf8(const uint8_t *b, size_t n, uint16_t *a, size_t most) {
  size_t i = 0, at = 0;
  while (i < n && at < most) {
    for (; n - i >= 16 && most - at >= 16; i += 16, at += 16) {
      const Bytes16 v = *(const Bytes16 *) (b + i); const Two64 w = (Two64) v; if ((w[0] | w[1]) & 0x8080808080808080u) break;
      if (a) *(Chars16 *) (a + at) = __builtin_convertvector(v, Chars16);
    }
    for (; i < n && at < most && b[i] < 128; i++, at++) if (a) a[at] = b[i];
    while (i < n && at < most && b[i] >= 128) {
      const uint32_t c = b[i++]; const int more = c < 0xc2 || c > 0xf4 ? 0 : c < 0xe0 ? 1 : c < 0xf0 ? 2 : 3; uint32_t v = c & (0x3f >> more); int k = 0;
      for (; k < more && i < n; k++, i++) {
        const uint32_t d = b[i], least = k ? 0x80 : c == 0xe0 ? 0xa0 : c == 0xf0 ? 0x90 : 0x80, last = !k && c == 0xf4 ? 0x8f : 0xbf; if (d < least || d > last) break;
        v = v << 6 | (d & 63);
      }
      if (!more || k < more || (v >= 0xd800 && v < 0xe000)) v = 0xfffd;
      if (v < 0x10000) { if (a) a[at] = (uint16_t) v; at++; continue; }
      if (most - at < 2) return at; if (a) { a[at] = (uint16_t) (0xd800 + ((v - 0x10000) >> 10)); a[at + 1] = (uint16_t) (0xdc00 + (v & 0x3ff)); } at += 2;
    }
  }
  return at;
}
/// How many chars n bytes are, and the same chars in a new array that nobody else knows yet: `to` counts chars, `from` bytes. Another thread can change the bytes in between, so the second one has to know how much room there is.
size_t stla_utf8_size(size_t from, size_t n) { return utf8((const uint8_t *) heap + from, n, 0, SIZE_MAX); }
size_t stla_utf8(size_t to, size_t most, size_t from, size_t n) { return utf8((const uint8_t *) heap + from, n, (uint16_t *) heap + to, most); }
/// The first place from `from` on, of n, where the m chars at `s` stand in those at `v`; n if there is none. m is at least 1. Compares the first and the last of them at eight places at once.
size_t stla_index(size_t v, size_t n, size_t s, size_t m, size_t from) {
  const uint16_t *a = (const uint16_t *) heap + v, *b = (const uint16_t *) heap + s; size_t i = from; if (m > n || from > n - m) return n; const size_t end = n - m + 1;
  const Chars8 first = (Chars8) {0} + b[0], last = (Chars8) {0} + b[m - 1];
  for (; end - i >= 8; i += 8) {
    const Two64 w = (Two64) ((*(const Chars8 *) (a + i) == first) & (*(const Chars8 *) (a + i + m - 1) == last)); if (!(w[0] | w[1])) continue;
    for (size_t k = i; k < i + 8; k++) if (a[k] == b[0] && !memcmp(a + k, b, m * 2)) return k;
  }
  for (; i < end; i++) if (a[i] == b[0] && !memcmp(a + i, b, m * 2)) return i; return n;
}

// The same for blocks outside of the heap, by their addresses. Two threads may use one word at the same time: each of them sees it as somebody has written it, and nothing in between.
uint64_t stla_get64(size_t at) { return __atomic_load_n((uint64_t *) at, __ATOMIC_RELAXED); }
void stla_put64(size_t at, uint64_t v) { __atomic_store_n((uint64_t *) at, v, __ATOMIC_RELAXED); }
uint32_t stla_get32(size_t at) { return __atomic_load_n((uint32_t *) at, __ATOMIC_RELAXED); }
void stla_put32(size_t at, uint32_t v) { __atomic_store_n((uint32_t *) at, v, __ATOMIC_RELAXED); }
/// Copies words of 64 bits that nobody else writes at the same time, and gives many of them one value.
void stla_move(size_t to, size_t from, size_t n) { memmove((void *) to, (const void *) from, n * 8); }
void stla_fill(size_t at, size_t n, uint64_t v) { uint64_t *p = (uint64_t *) at; for (size_t i = 0; i < n; i++) p[i] = v; }

/// Copies words of the program into the heap.
void stla_words(size_t to, const uint32_t *from, size_t n) { memcpy((uint32_t *) heap + to, from, n * 4); }

// ---------------------------------------------------------------- the processor

// Blood lets Clang use what most processors have: AVX2 for x86-64, and for ARM the atomic instructions and dot products of ARMv8.2. On an older one the program would end with "Illegal instruction" before it says anything. So this runs before all else, and must not use any of that itself.
#if (defined(__linux__) || defined(_WIN32)) && defined(__x86_64__)
__attribute__((constructor(101), target("arch=x86-64"), noinline)) static void old(void) {
  __builtin_cpu_init();
  if (__builtin_cpu_supports("avx2") && __builtin_cpu_supports("bmi2") && __builtin_cpu_supports("fma")) return;
  static const char m[] = "sTLA+ needs a processor with AVX2 (Intel since 2013, AMD since 2015), and this one does not have it.\n";
#if defined(_WIN32)
  DWORD w;
  WriteFile(GetStdHandle(STD_ERROR_HANDLE), m, sizeof m - 1, &w, 0);
  TerminateProcess(GetCurrentProcess(), 1);
#else
  if (write(2, m, sizeof m - 1)) {}
  _exit(1);
#endif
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
