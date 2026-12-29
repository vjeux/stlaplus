// The functions of the system that os.blood names, for Windows, which has none of them or gives them other numbers. Names and numbers are those of Linux. `abort`, `signal`, `_exit` and the mathematics are Windows' own.
#define _WIN32_WINNT 0x0A00
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <errno.h>
#include <fcntl.h>
#include <io.h>
#include <stdint.h>
#include <string.h>
#include <sys/stat.h>

typedef struct { int64_t s, n; } Time;
/// A function with the name that os.blood uses. The headers of the system know some of these names with other types, so it has another one in this file.
#define NAMED(type, name, args) type here_##name args __asm__(#name); type here_##name args

NAMED(int, open, (const char *path, int flags, uint32_t mode)) {
  static wchar_t w[32768];
  if (!MultiByteToWideChar(CP_UTF8, 0, path, -1, w, 32768)) { errno = ENOENT; return -1; }
  return _wopen(w, (flags & 3) | (flags & 64 ? _O_CREAT : 0) | (flags & 512 ? _O_TRUNC : 0) | (flags & 1024 ? _O_APPEND : 0) | _O_BINARY, _S_IREAD | _S_IWRITE);
}
NAMED(int, close, (int fd)) { return _close(fd); }
enum { PART = 1 << 26 }; // the most at once: the system counts with 32 bits
NAMED(int64_t, read, (int fd, void *b, size_t n)) { return _read(fd, b, n > PART ? PART : (unsigned) n); }
/// Without this the system makes two characters of the end of a line in the three files that are open at the start.
NAMED(int64_t, write, (int fd, const void *b, size_t n)) {
  if (fd >= 0 && fd < 3) _setmode(fd, _O_BINARY);
  return _write(fd, b, n > PART ? PART : (unsigned) n);
}
NAMED(int, isatty, (int fd)) { return _isatty(fd) != 0; }
static uint64_t ticks(FILETIME t) { return (uint64_t) t.dwHighDateTime << 32 | t.dwLowDateTime; }
/// The time of day (0), since some moment (1), or of the processor (2).
NAMED(int, clock_gettime, (int id, Time *t)) {
  if (id == 1) {
    static int64_t each;
    LARGE_INTEGER c, f;
    if (!each) { QueryPerformanceFrequency(&f); each = f.QuadPart; }
    QueryPerformanceCounter(&c);
    *t = (Time) {c.QuadPart / each, c.QuadPart % each * 1000000000 / each};
    return 0;
  }
  FILETIME a, b, k, u;
  uint64_t v;
  if (id == 2) { GetProcessTimes(GetCurrentProcess(), &a, &b, &k, &u); v = ticks(k) + ticks(u); } else { GetSystemTimePreciseAsFileTime(&a); v = ticks(a) - 116444736000000000; }
  *t = (Time) {(int64_t) (v / 10000000), (int64_t) (v % 10000000 * 100)};
  return 0;
}
/// Bytes of a page (30), processors (84), and pages of memory (85): at most 2 GB, because a program of its own gets all of it at the start here. The library does not ask for this.
NAMED(int64_t, sysconf, (int name)) {
  MEMORYSTATUSEX m = {sizeof m};
  if (name == 85) return GlobalMemoryStatusEx(&m) ? (int64_t) ((m.ullAvailPageFile < 1u << 31 ? m.ullAvailPageFile : 1u << 31) / 4096) : -1;
  return name == 30 ? 4096 : name == 84 ? (int64_t) GetActiveProcessorCount(ALL_PROCESSOR_GROUPS) : -1;
}
NAMED(int, getrusage, (int who, uint64_t *out)) { Time t; here_clock_gettime(2, &t); memset(out, 0, 144); out[0] = (uint64_t) t.s; out[1] = (uint64_t) t.n / 1000; return 0; }
NAMED(int, getrlimit, (int what, void *l)) { return -1; }
NAMED(int, setrlimit, (int what, const void *l)) { return -1; }
NAMED(int, madvise, (void *b, size_t n, int advice)) { return 0; }
/// Only for memory that nobody may touch, and only for the whole pages in it.
NAMED(int, mprotect, (void *b, size_t n, int what)) {
  size_t from = ((size_t) b + 4095) & ~(size_t) 4095, end = ((size_t) b + n) & ~(size_t) 4095;
  DWORD old;
  return from < end && VirtualProtect((void *) from, end - from, PAGE_NOACCESS, &old) ? 0 : -1;
}
