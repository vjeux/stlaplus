// The calls of the system for Windows. As in system.c, all numbers are those of Linux on x86-64, so nobody above has to know: flags, errors, signals, families of addresses. Paths come as UTF-8, with `\` or `/`, and so do the texts that
// go back. Numbers of files are places in a table here, because Windows has handles for files and pipes, and others for sockets.
#define _WIN32_WINNT 0x0A00
#define WIN32_LEAN_AND_MEAN
#define UNICODE
#define _UNICODE
#include <winsock2.h>
#include <ws2tcpip.h>
#include <windows.h>
#include <iphlpapi.h>
#include <winioctl.h>
#include <bcrypt.h>
#include <errno.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <wchar.h>

typedef struct { int64_t s, n; } Time;

// ---------------------------------------------------------------- numbers

/// Errors of Windows, and what Linux calls them. For all others the number itself goes back, 10,000 higher: `stla_strerror_l` knows the text of both.
static const int ERRORS[][2] = {{ERROR_FILE_NOT_FOUND, 2}, {ERROR_PATH_NOT_FOUND, 2}, {ERROR_ACCESS_DENIED, 13}, {ERROR_FILE_EXISTS, 17}, {ERROR_ALREADY_EXISTS, 17}, {ERROR_DIR_NOT_EMPTY, 39}, {ERROR_INVALID_HANDLE, 9}, {ERROR_BROKEN_PIPE, 32}, {ERROR_NO_DATA, 32},
  {ERROR_NOT_SAME_DEVICE, 18}, {ERROR_DIRECTORY, 20}, {ERROR_DISK_FULL, 28}, {ERROR_HANDLE_DISK_FULL, 28}, {ERROR_TOO_MANY_OPEN_FILES, 24}, {ERROR_NOT_ENOUGH_MEMORY, 12}, {ERROR_OUTOFMEMORY, 12}, {ERROR_WRITE_PROTECT, 30}};
enum { OTHER = 10000 };
/// The last error of this thread as Windows has it: Java's messages are the texts of these.
static _Thread_local DWORD last;
static int failed(DWORD e) { last = e; errno = OTHER + (int) e; for (size_t i = 0; i < sizeof ERRORS / sizeof ERRORS[0]; i++) if ((DWORD) ERRORS[i][0] == e) errno = ERRORS[i][1]; return -1; }
static int wrong(int e) { last = 0; errno = e; return -1; }
static int broken(void) { return failed(GetLastError()); }
/// Sockets have numbers of their own.
static const int NET[][2] = {{WSAEWOULDBLOCK, 11}, {WSAEINPROGRESS, 115}, {WSAEALREADY, 114}, {WSAENOTSOCK, 88}, {WSAEDESTADDRREQ, 89}, {WSAEMSGSIZE, 90}, {WSAEPROTOTYPE, 91}, {WSAENOPROTOOPT, 92}, {WSAEPROTONOSUPPORT, 93}, {WSAEOPNOTSUPP, 95}, {WSAEAFNOSUPPORT, 97},
  {WSAEADDRINUSE, 98}, {WSAEADDRNOTAVAIL, 99}, {WSAENETDOWN, 100}, {WSAENETUNREACH, 101}, {WSAENETRESET, 102}, {WSAECONNABORTED, 103}, {WSAECONNRESET, 104}, {WSAENOBUFS, 105}, {WSAEISCONN, 106}, {WSAENOTCONN, 107}, {WSAESHUTDOWN, 32}, {WSAETIMEDOUT, 110},
  {WSAECONNREFUSED, 111}, {WSAEHOSTDOWN, 112}, {WSAEHOSTUNREACH, 113}, {WSAEACCES, 13}, {WSAEINVAL, 22}, {WSAEMFILE, 24}, {WSAEBADF, 9}, {WSAEINTR, 4}};
static int cut(void) { DWORD e = (DWORD) WSAGetLastError(); last = e; errno = OTHER + (int) e; for (size_t i = 0; i < sizeof NET / sizeof NET[0]; i++) if ((DWORD) NET[i][0] == e) errno = NET[i][1]; return -1; }

// ---------------------------------------------------------------- open files

enum { NONE, FILE_, FOLDER, PIPE, TERMINAL, SOCKET_ };
enum { FILES = 8192 };
static struct Open { int kind, append; HANDLE h; WIN32_FIND_DATAW *next; } files[FILES];
static SRWLOCK table = SRWLOCK_INIT;
static int kindOf(HANDLE h) {
  DWORD m, t = GetFileType(h);
  return t == FILE_TYPE_PIPE ? PIPE : t == FILE_TYPE_CHAR ? GetConsoleMode(h, &m) ? TERMINAL : FILE_ : t == FILE_TYPE_DISK ? FILE_ : NONE;
}
/// The three that a program has at its start.
static void begin(void) {
  static int begun;
  if (__atomic_load_n(&begun, __ATOMIC_ACQUIRE)) return;
  AcquireSRWLockExclusive(&table);
  if (!begun) {
    const DWORD n[] = {STD_INPUT_HANDLE, STD_OUTPUT_HANDLE, STD_ERROR_HANDLE};
    for (int i = 0; i < 3; i++) { HANDLE h = GetStdHandle(n[i]); if (h && h != INVALID_HANDLE_VALUE) { files[i].h = h; files[i].kind = kindOf(h); } }
    __atomic_store_n(&begun, 1, __ATOMIC_RELEASE);
  }
  ReleaseSRWLockExclusive(&table);
}
static int keep(HANDLE h, int kind, int append) {
  begin();
  AcquireSRWLockExclusive(&table);
  int k = 3;
  while (k < FILES && files[k].kind != NONE) k++;
  if (k < FILES) { files[k].h = h; files[k].append = append; files[k].next = 0; files[k].kind = kind; }
  ReleaseSRWLockExclusive(&table);
  if (k < FILES) return k;
  if (kind == SOCKET_) closesocket((SOCKET) h); else if (kind == FOLDER) FindClose(h); else CloseHandle(h);
  return failed(ERROR_TOO_MANY_OPEN_FILES);
}
/// What stands at a number; its kind is NONE if there is nothing.
static struct Open at(int fd) { static const struct Open none; begin(); return fd < 0 || fd >= FILES ? none : files[fd]; }

// ---------------------------------------------------------------- names

/// Room for the longest path with 16 bits for each character. Longer ones than 259 need `\\?\` in front, and may not have `/`, `.` or `..` then, so `GetFullPathNameW` takes these away first.
enum { LONGEST = 32768 };
typedef struct { wchar_t w[LONGEST + 8]; } Name;
static wchar_t *wide(const char *path, Name *n) {
  int k = MultiByteToWideChar(CP_UTF8, 0, path, -1, n->w, LONGEST);
  if (k <= 0) { broken(); return 0; }
  if (k < 248) return n->w;
  wchar_t *full = malloc(sizeof(wchar_t) * LONGEST);
  DWORD m = full ? GetFullPathNameW(n->w, LONGEST, full, 0) : 0;
  if (m == 0 || m >= LONGEST - 8) { free(full); failed(ERROR_FILENAME_EXCED_RANGE); return 0; }
  int net = full[0] == '\\' && full[1] == '\\', own = net && (full[2] == '?' || full[2] == '.');
  wcscpy(n->w, own ? L"" : net ? L"\\\\?\\UNC" : L"\\\\?\\");
  wcscat(n->w, net && !own ? full + 1 : full);
  free(full);
  return n->w;
}
/// The bytes of a name, without a zero; answers how many there are.
static size_t narrow(const wchar_t *w, char *b, size_t n) { int k = WideCharToMultiByte(CP_UTF8, 0, w, (int) wcslen(w), b, (int) n, 0, 0); return k < 0 ? 0 : (size_t) k; }
#define WITH(name, path, x) Name *name##_ = malloc(sizeof(Name)); wchar_t *name = name##_ ? wide(path, name##_) : (wrong(12), (wchar_t *) 0); if (!name) { free(name##_); return x; }
#define DONE(name) free(name##_)

// ---------------------------------------------------------------- files

/// Java's `File` classes open files so that others may read and write, but not delete or rename them. Those of `java.nio.file` also allow that (0x1000000).
int stla_open(const char *path, int flags, uint32_t mode) {
  if (!path[0]) return failed(ERROR_ACCESS_DENIED); // what Java says for a file without a name
  WITH(w, path, -1)
  int kind = flags & 3, append = (flags & 0x400) != 0;
  if (flags & 0x10000) {
    WIN32_FIND_DATAW *d = malloc(sizeof *d);
    DWORD a = d ? GetFileAttributesW(w) : INVALID_FILE_ATTRIBUTES;
    size_t n = wcslen(w);
    if (a == INVALID_FILE_ATTRIBUTES) { if (d) broken(); else wrong(12); free(d); DONE(w); return -1; }
    if (!(a & FILE_ATTRIBUTE_DIRECTORY)) { free(d); DONE(w); return failed(ERROR_DIRECTORY); }
    // The system takes spaces and full stops away at the end of a path, but not in front of what comes now.
    if (n > 0 && n < 248 && (w[n - 1] == ' ' || w[n - 1] == '.')) { wchar_t *f = malloc(sizeof(wchar_t) * LONGEST); DWORD m = f ? GetFullPathNameW(w, LONGEST, f, 0) : 0; if (m > 0 && m < LONGEST) { wcscpy(w, f); n = m; } free(f); }
    if (n > 0 && w[n - 1] != '\\' && w[n - 1] != '/' && w[n - 1] != ':') w[n++] = '\\';
    wcscpy(w + n, L"*");
    HANDLE h = FindFirstFileW(w, d);
    DONE(w);
    if (h == INVALID_HANDLE_VALUE && GetLastError() != ERROR_FILE_NOT_FOUND) { broken(); free(d); return -1; }
    // The top of a drive can be empty. All other folders have `.` and `..`.
    if (h == INVALID_HANDLE_VALUE) { free(d); d = 0; }
    int k = keep(h, FOLDER, 0);
    if (k >= 0) files[k].next = d; else free(d);
    return k;
  }
  DWORD access = kind == 0 ? GENERIC_READ : kind == 1 ? GENERIC_WRITE : GENERIC_READ | GENERIC_WRITE;
  if (append && kind == 1) access = FILE_GENERIC_WRITE & ~(DWORD) FILE_WRITE_DATA;
  DWORD share = FILE_SHARE_READ | FILE_SHARE_WRITE | (flags & 0x1000000 ? FILE_SHARE_DELETE : 0);
  DWORD how = (flags & 0xc0) == 0xc0 ? CREATE_NEW : (flags & 0x240) == 0x240 ? CREATE_ALWAYS : flags & 0x40 ? OPEN_ALWAYS : flags & 0x200 ? TRUNCATE_EXISTING : OPEN_EXISTING;
  DWORD more = FILE_ATTRIBUTE_NORMAL | (flags & 0x1000 ? FILE_FLAG_WRITE_THROUGH : 0) | (flags & 0x20000 ? FILE_FLAG_OPEN_REPARSE_POINT : 0) | (flags & 0x2000000 ? FILE_FLAG_DELETE_ON_CLOSE : 0);
  if (flags & 0x2000000) access |= DELETE;
  HANDLE h = CreateFileW(w, access, share, 0, how, more, 0);
  // Windows refuses to empty a hidden file while it is opened: Java empties it afterwards.
  if (h == INVALID_HANDLE_VALUE && how == CREATE_ALWAYS && GetLastError() == ERROR_ACCESS_DENIED) {
    h = CreateFileW(w, access, share, 0, OPEN_EXISTING, more, 0);
    if (h != INVALID_HANDLE_VALUE && !SetEndOfFile(h)) { DWORD e = GetLastError(); CloseHandle(h); DONE(w); return failed(e); }
    if (h == INVALID_HANDLE_VALUE) SetLastError(ERROR_ACCESS_DENIED);
  }
  DWORD e = GetLastError();
  DONE(w);
  if (h == INVALID_HANDLE_VALUE) return failed(e);
  int k = kindOf(h);
  return keep(h, k == NONE ? FILE_ : k, append);
}
int stla_close(int fd) {
  struct Open o = at(fd);
  if (o.kind == NONE) return failed(ERROR_INVALID_HANDLE);
  AcquireSRWLockExclusive(&table);
  files[fd].kind = NONE;
  files[fd].h = 0;
  files[fd].next = 0;
  ReleaseSRWLockExclusive(&table);
  free(o.next);
  if (o.kind == SOCKET_) return closesocket((SOCKET) o.h) ? cut() : 0;
  if (o.kind == FOLDER) { if (o.h != INVALID_HANDLE_VALUE) FindClose(o.h); return 0; }
  return CloseHandle(o.h) ? 0 : broken();
}
/// What someone types comes with 16 bits for each character, and goes on in the encoding that `Host` says the terminal has.
static int64_t typed(HANDLE h, char *b, size_t n) {
  static wchar_t half;
  static char rest[4];
  static int left;
  if (left > 0) { int64_t k = 0; while (left > 0 && (size_t) k < n) { b[k++] = rest[0]; memmove(rest, rest + 1, (size_t) --left); } return k; }
  wchar_t w[1024];
  DWORD got = 0, m = n / 3 < 1023 ? (DWORD) (n / 3) : 1023;
  if (m == 0) m = 1;
  int from = half ? 1 : 0;
  w[0] = half;
  half = 0;
  if (!ReadConsoleW(h, w + from, m, &got, 0)) return broken();
  if (got == 0) return 0;
  got += (DWORD) from;
  if (w[from] == 26) return 0; // Ctrl-Z at the start of a line: the end
  if (w[got - 1] >= 0xd800 && w[got - 1] < 0xdc00) half = w[--got];
  char t[4096];
  int k = WideCharToMultiByte(GetConsoleCP(), 0, w, (int) got, t, sizeof t, 0, 0);
  if (k <= 0) return broken();
  int64_t now = (size_t) k < n ? k : (int64_t) n;
  memcpy(b, t, (size_t) now);
  if (k > now) { left = k - (int) now < 4 ? k - (int) now : 4; memcpy(rest, t + now, (size_t) left); }
  return now;
}
int64_t stla_read(int fd, void *b, size_t n) {
  struct Open o = at(fd);
  if (n > 1 << 30) n = 1 << 30;
  if (o.kind == SOCKET_) { int r = recv((SOCKET) o.h, b, (int) n, 0); return r < 0 ? cut() : r; }
  if (o.kind == TERMINAL) return typed(o.h, b, n);
  if (o.kind == NONE || o.kind == FOLDER) return failed(ERROR_INVALID_HANDLE);
  DWORD k = 0;
  if (ReadFile(o.h, b, (DWORD) n, &k, 0)) return k;
  DWORD e = GetLastError();
  // The other end of the pipe is gone: that is the end of the text.
  return e == ERROR_BROKEN_PIPE || e == ERROR_HANDLE_EOF ? 0 : failed(e);
}
int64_t stla_write(int fd, const void *b, size_t n) {
  struct Open o = at(fd);
  if (n > 1 << 30) n = 1 << 30;
  if (o.kind == SOCKET_) { int r = send((SOCKET) o.h, b, (int) n, 0); return r < 0 ? cut() : r; }
  if (o.kind == NONE || o.kind == FOLDER) return failed(ERROR_INVALID_HANDLE);
  DWORD k = 0;
  OVERLAPPED end;
  memset(&end, 0, sizeof end);
  end.Offset = end.OffsetHigh = 0xffffffff;
  return WriteFile(o.h, b, (DWORD) n, &k, o.append ? &end : 0) ? (int64_t) k : broken();
}
int64_t stla_lseek(int fd, int64_t to, int whence) {
  struct Open o = at(fd);
  LARGE_INTEGER d, r;
  d.QuadPart = to;
  if (o.kind == PIPE || o.kind == TERMINAL || o.kind == SOCKET_) return wrong(29);
  if (o.kind != FILE_) return failed(ERROR_INVALID_HANDLE);
  if (GetFileType(o.h) != FILE_TYPE_DISK) return failed(ERROR_INVALID_FUNCTION);
  return SetFilePointerEx(o.h, d, &r, (DWORD) whence) ? r.QuadPart : broken();
}
int stla_ftruncate(int fd, int64_t n) {
  struct Open o = at(fd);
  FILE_END_OF_FILE_INFO f;
  f.EndOfFile.QuadPart = n;
  if (o.kind != FILE_) return failed(ERROR_INVALID_HANDLE);
  return SetFileInformationByHandle(o.h, FileEndOfFileInfo, &f, sizeof f) ? 0 : broken();
}
int stla_fsync(int fd) { struct Open o = at(fd); if (o.kind != FILE_) return failed(ERROR_INVALID_HANDLE); return FlushFileBuffers(o.h) ? 0 : broken(); }

/// See StatBuf in runtime/sys.blood.
typedef struct { uint64_t dev, ino, nlink; uint32_t mode, uid, gid, pad; uint64_t rdev; int64_t size, blksize, blocks; Time atime, mtime, ctime; int64_t rest[3]; } Stat;
_Static_assert(sizeof(Stat) == 144, "StatBuf in runtime/sys.blood has 144 bytes");
/// From the 100 nanoseconds since 1601 that Windows counts.
static Time moment(FILETIME f) { int64_t t = (int64_t) ((uint64_t) f.dwHighDateTime << 32 | f.dwLowDateTime) - 116444736000000000; Time r = {t / 10000000, t % 10000000 * 100}; if (r.n < 0) { r.n += 1000000000; r.s--; } return r; }
static void told(DWORD a, FILETIME made, FILETIME used, FILETIME written, DWORD high, DWORD low, Stat *o) {
  memset(o, 0, sizeof *o);
  o->mode = (a & FILE_ATTRIBUTE_DIRECTORY ? 0040000 : 0100000) | 0444 | 0111 | (a & FILE_ATTRIBUTE_READONLY ? 0 : 0222);
  o->size = (int64_t) ((uint64_t) high << 32 | low);
  o->nlink = 1;
  o->atime = moment(used);
  o->mtime = moment(written);
  o->ctime = moment(made);
  o->rest[0] = a;
}
static int about(HANDLE h, Stat *o) {
  BY_HANDLE_FILE_INFORMATION f;
  if (!GetFileInformationByHandle(h, &f)) return broken();
  told(f.dwFileAttributes, f.ftCreationTime, f.ftLastAccessTime, f.ftLastWriteTime, f.nFileSizeHigh, f.nFileSizeLow, o);
  o->dev = f.dwVolumeSerialNumber;
  o->ino = (uint64_t) f.nFileIndexHigh << 32 | f.nFileIndexLow;
  o->nlink = f.nNumberOfLinks;
  return 0;
}
/// Windows would take `NUL` and `CON` for files, and Java doesn't: only what has attributes is there.
static int look(const char *path, Stat *o, int follow) {
  WITH(w, path, -1)
  WIN32_FILE_ATTRIBUTE_DATA d;
  int r;
  if (!GetFileAttributesExW(w, GetFileExInfoStandard, &d)) {
    DWORD e = GetLastError();
    // A file that somebody has for himself: its folder knows it.
    WIN32_FIND_DATAW f;
    HANDLE h = e == ERROR_SHARING_VIOLATION && !wcspbrk(w, L"*?") ? FindFirstFileW(w, &f) : INVALID_HANDLE_VALUE;
    if (h != INVALID_HANDLE_VALUE) { FindClose(h); told(f.dwFileAttributes, f.ftCreationTime, f.ftLastAccessTime, f.ftLastWriteTime, f.nFileSizeHigh, f.nFileSizeLow, o); r = 0; } else r = failed(e);
    DONE(w);
    return r;
  }
  int link = (d.dwFileAttributes & FILE_ATTRIBUTE_REPARSE_POINT) != 0;
  HANDLE h = CreateFileW(w, FILE_READ_ATTRIBUTES, FILE_SHARE_READ | FILE_SHARE_WRITE | FILE_SHARE_DELETE, 0, OPEN_EXISTING, FILE_FLAG_BACKUP_SEMANTICS | (follow ? 0 : FILE_FLAG_OPEN_REPARSE_POINT), 0);
  if (h == INVALID_HANDLE_VALUE) {
    DWORD e = GetLastError();
    if (link && follow) r = failed(e); else { told(d.dwFileAttributes, d.ftCreationTime, d.ftLastAccessTime, d.ftLastWriteTime, d.nFileSizeHigh, d.nFileSizeLow, o); r = 0; }
  } else {
    r = about(h, o);
    FILE_ATTRIBUTE_TAG_INFO t;
    if (r == 0 && !follow && link && GetFileInformationByHandleEx(h, FileAttributeTagInfo, &t, sizeof t) && t.ReparseTag == IO_REPARSE_TAG_SYMLINK) o->mode = 0120777;
    CloseHandle(h);
  }
  DONE(w);
  return r;
}
int stla_stat(const char *path, Stat *o) { return look(path, o, 1); }
int stla_lstat(const char *path, Stat *o) { return look(path, o, 0); }
int stla_fstat(int fd, Stat *o) {
  struct Open h = at(fd);
  if (h.kind == NONE) return failed(ERROR_INVALID_HANDLE);
  if (h.kind == FILE_ && GetFileType(h.h) == FILE_TYPE_DISK) return about(h.h, o);
  memset(o, 0, sizeof *o);
  // How much there is to read, see `FileInputStream.available`.
  DWORD k;
  if (h.kind == PIPE && PeekNamedPipe(h.h, 0, 0, 0, &k, 0)) o->size = k;
  o->mode = h.kind == FOLDER ? 0040755 : h.kind == PIPE ? 0010666 : h.kind == SOCKET_ ? 0140666 : 0020666;
  return 0;
}
/// Everybody may read and run everything there, as Java sees it, and write what is not marked. A folder can always be written, whatever its mark says.
int stla_access(const char *path, int mode) {
  Stat s;
  if (look(path, &s, 1)) return -1;
  return (mode & 2) && (s.rest[0] & FILE_ATTRIBUTE_READONLY) && (s.mode & 0170000) != 0040000 ? failed(ERROR_ACCESS_DENIED) : 0;
}
int stla_unlink(const char *path) {
  WITH(w, path, -1)
  DWORD a = GetFileAttributesW(w), e = 0;
  if (a != INVALID_FILE_ATTRIBUTES && (a & FILE_ATTRIBUTE_DIRECTORY)) { DONE(w); return wrong(21); }
  if (!DeleteFileW(w)) e = GetLastError();
  DONE(w);
  return e ? failed(e) : 0;
}
int stla_rmdir(const char *path) { WITH(w, path, -1) DWORD e = RemoveDirectoryW(w) ? 0 : GetLastError(); DONE(w); return e ? failed(e) : 0; }
int stla_mkdir(const char *path, uint32_t mode) { WITH(w, path, -1) DWORD e = CreateDirectoryW(w, 0) ? 0 : GetLastError(); DONE(w); return e ? failed(e) : 0; }
static int renamed(const char *a, const char *b, DWORD how) {
  WITH(v, a, -1)
  Name *t = malloc(sizeof *t);
  wchar_t *w = t ? wide(b, t) : 0;
  if (!w) { free(t); DONE(v); return -1; }
  DWORD e = MoveFileExW(v, w, how) ? 0 : GetLastError();
  free(t);
  DONE(v);
  return e ? failed(e) : 0;
}
/// Java's `File` does not put a file into the place of another one there. `Files.move` does, if it is told so.
int stla_rename(const char *a, const char *b) { return renamed(a, b, 0); }
int stla_replace(const char *a, const char *b) { return renamed(a, b, MOVEFILE_REPLACE_EXISTING); }
int stla_chmod(const char *path, uint32_t mode) {
  WITH(w, path, -1)
  DWORD a = GetFileAttributesW(w), e = 0;
  if (a == INVALID_FILE_ATTRIBUTES) e = GetLastError(); else {
    DWORD b = mode & 0222 ? a & ~(DWORD) FILE_ATTRIBUTE_READONLY : a | FILE_ATTRIBUTE_READONLY;
    if (b != a && !SetFileAttributesW(w, b ? b : FILE_ATTRIBUTE_NORMAL)) e = GetLastError();
  }
  DONE(w);
  return e ? failed(e) : 0;
}
int64_t stla_getdents64(int fd, uint8_t *b, size_t n) {
  struct Open o = at(fd);
  if (o.kind != FOLDER) return failed(ERROR_INVALID_HANDLE);
  size_t all = 0;
  while (o.next) {
    char t[1024];
    size_t l = narrow(o.next->cFileName, t, sizeof t), size = (19 + l + 1 + 7) & ~(size_t) 7;
    if (all + size > n) break;
    memset(b + all, 0, size);
    b[all + 16] = (uint8_t) size;
    b[all + 17] = (uint8_t) (size >> 8);
    b[all + 18] = o.next->dwFileAttributes & FILE_ATTRIBUTE_DIRECTORY ? 4 : 8;
    memcpy(b + all + 19, t, l);
    all += size;
    if (!FindNextFileW(o.h, o.next)) { free(o.next); o.next = files[fd].next = 0; }
  }
  return (int64_t) all;
}
/// Where the program is and where it was started.
int64_t stla_readlink(const char *path, char *b, size_t n) {
  wchar_t *w = malloc(sizeof(wchar_t) * LONGEST);
  if (!w) return wrong(12);
  DWORD k = !strcmp(path, "/proc/self/cwd") ? GetCurrentDirectoryW(LONGEST, w) : !strcmp(path, "/proc/self/exe") ? GetModuleFileNameW(0, w, LONGEST) : (SetLastError(ERROR_INVALID_PARAMETER), 0);
  if (k == 0 || k >= LONGEST) { DWORD e = GetLastError(); free(w); return failed(e); }
  int64_t r = (int64_t) narrow(w, b, n);
  free(w);
  return r;
}
static void number(char *b, unsigned long v);
static void *function(const wchar_t *library, const char *name);
static void net(void);
/// Without `\\?\` in front, which nobody has written.
static wchar_t *plain(wchar_t *w) { if (wcsncmp(w, L"\\\\?\\UNC\\", 8) == 0) { w[6] = '\\'; return w + 6; } return wcsncmp(w, L"\\\\?\\", 4) == 0 ? w + 4 : w; }
/// The names in a path as the folders have them, as far as they are there; the rest stays as it was written. `w` is a whole path without `.` and `..`.
static int asThere(wchar_t *w) {
  wchar_t *out = malloc(sizeof(wchar_t) * LONGEST), *at = w, *to = out;
  if (!out) return ERROR_NOT_ENOUGH_MEMORY;
  int net = w[0] == '\\' && w[1] == '\\', k = net ? 4 : 1, good = 1;
  // The drive, or the machine and the share: these stay, only the letter of a drive becomes a large one.
  while (*at && k > 0) { if (*at == '\\') k--; *to++ = *at++; }
  if (!net && out[0] >= 'a' && out[0] <= 'z') out[0] = (wchar_t) (out[0] - 32);
  *to = 0;
  while (*at) {
    wchar_t *end = at;
    while (*end && *end != '\\') end++;
    wchar_t c = *end;
    *end = 0;
    WIN32_FIND_DATAW d;
    if (wcspbrk(at, L"*?")) { free(out); return ERROR_INVALID_NAME; }
    HANDLE h = good && *at ? FindFirstFileW(w, &d) : INVALID_HANDLE_VALUE;
    if (h != INVALID_HANDLE_VALUE) { FindClose(h); wcscpy(to, d.cFileName); } else {
      DWORD e = GetLastError();
      if (good && *at) { if (e != ERROR_FILE_NOT_FOUND && e != ERROR_PATH_NOT_FOUND && e != ERROR_ACCESS_DENIED && e != ERROR_NETWORK_UNREACHABLE && e != ERROR_NETWORK_ACCESS_DENIED && e != ERROR_BAD_NETPATH && e != ERROR_BAD_NET_NAME) { free(out); return (int) e; } good = 0; }
      wcscpy(to, at);
    }
    to += wcslen(to);
    *end = c;
    if (c) { *to++ = c; *to = 0; end++; }
    at = end;
  }
  if (to - out > (net ? 0 : 3) && to[-1] == '\\') to[-1] = 0;
  wcscpy(w, out);
  free(out);
  return 0;
}
/// The addresses of name servers (4), or those of the hardware of all interfaces (5): one in each line.
static int64_t interfaces(int what, char *b, size_t n) {
  ULONG (WINAPI *ask)(ULONG, ULONG, void *, IP_ADAPTER_ADDRESSES *, ULONG *) = (ULONG (WINAPI *)(ULONG, ULONG, void *, IP_ADAPTER_ADDRESSES *, ULONG *)) function(L"iphlpapi.dll", "GetAdaptersAddresses");
  ULONG size = 65536;
  IP_ADAPTER_ADDRESSES *l = 0;
  if (!ask) return broken();
  for (int i = 0; i < 4; i++) { free(l); l = malloc(size); if (!l) return wrong(12); ULONG e = ask(AF_UNSPEC, GAA_FLAG_SKIP_ANYCAST | GAA_FLAG_SKIP_MULTICAST, 0, l, &size); if (e == 0) break; if (e != ERROR_BUFFER_OVERFLOW || i == 3) { free(l); return failed(e); } }
  size_t k = 0;
  for (IP_ADAPTER_ADDRESSES *a = l; a; a = a->Next) {
    if (what == 5 && a->PhysicalAddressLength > 0 && k + 3 * a->PhysicalAddressLength < n) { for (ULONG i = 0; i < a->PhysicalAddressLength; i++) { b[k++] = "0123456789abcdef"[a->PhysicalAddress[i] >> 4]; b[k++] = "0123456789abcdef"[a->PhysicalAddress[i] & 15]; b[k++] = i + 1 < a->PhysicalAddressLength ? ':' : '\n'; } }
    if (what == 4 && a->OperStatus == IfOperStatusUp) for (IP_ADAPTER_DNS_SERVER_ADDRESS *d = a->FirstDnsServerAddress; d; d = d->Next) {
      wchar_t w[80];
      DWORD m = 80;
      if (d->Address.lpSockaddr->sa_family != AF_INET || k + 80 > n || WSAAddressToStringW(d->Address.lpSockaddr, (DWORD) d->Address.iSockaddrLength, 0, w, &m)) continue;
      k += narrow(w, b + k, n - k);
      b[k++] = '\n';
    }
  }
  free(l);
  return (int64_t) k;
}
/// For each word of the command line behind the name of the program, whether there is a `*` or `?` outside of quotes, as `1` or `0`: see `Native.files`. The words are cut as the C library cuts them.
static int64_t wild(char *b, size_t n) {
  const wchar_t *p = GetCommandLineW();
  size_t k = 0;
  for (int in = 0; *p && (in || (*p != ' ' && *p != '\t')); p++) if (*p == '"') in = !in;
  for (;;) {
    while (*p == ' ' || *p == '\t') p++;
    if (!*p || k == n) return (int64_t) k;
    int in = 0, any = 0;
    while (*p && (in || (*p != ' ' && *p != '\t'))) {
      size_t back = 0;
      while (*p == '\\') { back++; p++; }
      if (*p == '"') { if (back % 2) p++; else if (in && p[1] == '"') p += 2; else { in = !in; p++; } }
      else if (back == 0) { if (!in && (*p == '*' || *p == '?')) any = 1; p++; }
    }
    b[k++] = any ? '1' : '0';
  }
}
int64_t stla_named(int what, const char *path, char *b, size_t n) {
  if (what == 6) return wild(b, n);
  if (what == 4 || what == 5) { net(); return interfaces(what, b, n); }
  wchar_t *w = malloc(sizeof(wchar_t) * LONGEST);
  Name *t = malloc(sizeof *t);
  DWORD e = 0, k = 0;
  if (!w || !t) { free(w); free(t); return wrong(12); }
  if (what == 3) {
    // The name of the time zone, the user's country, and the minutes east of Greenwich if the user has switched summer time off.
    DYNAMIC_TIME_ZONE_INFORMATION z;
    DWORD id = GetDynamicTimeZoneInformation(&z);
    wchar_t c[8] = L"";
    GetGeoInfoW(GetUserGeoID(GEOCLASS_NATION), GEO_ISO2, c, 8, 0);
    wcscpy(w, z.TimeZoneKeyName); wcscat(w, L"\t"); wcscat(w, c); wcscat(w, L"\t");
    int64_t r = (int64_t) narrow(w, b, n - 16);
    b[r] = 0;
    if (z.DynamicDaylightTimeDisabled || !z.TimeZoneKeyName[0]) { int m = -(int) z.Bias; if (m < 0) { b[r++] = '-'; m = -m; } number(b + r, (unsigned long) m); r += (int64_t) strlen(b + r); }
    free(t);
    free(w);
    return id == TIME_ZONE_ID_INVALID ? broken() : r;
  }
  if (MultiByteToWideChar(CP_UTF8, 0, path, -1, t->w, LONGEST) <= 0) e = GetLastError();
  else if (what == 2) {
    HANDLE h = CreateFileW(wide(path, t), FILE_READ_ATTRIBUTES, FILE_SHARE_READ | FILE_SHARE_WRITE | FILE_SHARE_DELETE, 0, OPEN_EXISTING, FILE_FLAG_BACKUP_SEMANTICS, 0);
    if (h == INVALID_HANDLE_VALUE) e = GetLastError(); else { k = GetFinalPathNameByHandleW(h, w, LONGEST, 0); if (k == 0 || k >= LONGEST) e = k ? ERROR_FILENAME_EXCED_RANGE : GetLastError(); CloseHandle(h); }
  } else { k = GetFullPathNameW(t->w, LONGEST, w, 0); if (k == 0 || k >= LONGEST) e = k ? ERROR_FILENAME_EXCED_RANGE : GetLastError(); else if (what == 1) e = (DWORD) asThere(plain(w)); }
  free(t);
  int64_t r = e ? failed(e) : (int64_t) narrow(plain(w), b, n);
  free(w);
  return r;
}
int stla_isatty(int fd) { return at(fd).kind == TERMINAL; }

// ---------------------------------------------------------------- the process and its machine

int stla_getpid(void) { return (int) GetCurrentProcessId(); }
void stla_exit(int code) { ExitProcess((UINT) code); }
int stla_clock_gettime(int id, Time *t) {
  if (id == 0) { FILETIME f; GetSystemTimePreciseAsFileTime(&f); *t = moment(f); return 0; }
  static int64_t each;
  LARGE_INTEGER c;
  if (!each) { LARGE_INTEGER f; QueryPerformanceFrequency(&f); each = f.QuadPart; }
  QueryPerformanceCounter(&c);
  t->s = c.QuadPart / each;
  t->n = c.QuadPart % each * 1000000000 / each;
  return 0;
}
/// `Sleep` waits for whole ticks of about 15 milliseconds. A timer of this kind is exact enough for the short waits here.
int stla_nanosleep(const Time *t, Time *rest) {
  static _Thread_local HANDLE timer;
  if (!timer) timer = CreateWaitableTimerExW(0, 0, CREATE_WAITABLE_TIMER_HIGH_RESOLUTION, TIMER_ALL_ACCESS);
  LARGE_INTEGER d;
  d.QuadPart = -(t->s * 10000000 + t->n / 100);
  if (d.QuadPart == 0) { SwitchToThread(); return 0; }
  if (timer && SetWaitableTimer(timer, &d, 0, 0, 0, 0)) WaitForSingleObject(timer, INFINITE); else Sleep((DWORD) (-d.QuadPart / 10000));
  return 0;
}
int64_t stla_sysconf(int name) {
  if (name == 85) { MEMORYSTATUSEX m; m.dwLength = sizeof m; return GlobalMemoryStatusEx(&m) ? (int64_t) (m.ullTotalPhys / 4096) : -1; }
  return name == 30 ? 4096 : name == 84 ? (int64_t) GetActiveProcessorCount(ALL_PROCESSOR_GROUPS) : -1;
}
/// The processors that this process may use, if they are all in one group.
int stla_affinity(int pid, size_t n, void *mask) {
  DWORD_PTR own, all;
  if (GetActiveProcessorGroupCount() != 1 || !GetProcessAffinityMask(GetCurrentProcess(), &own, &all) || own == 0) return -1;
  memset(mask, 0, n);
  memcpy(mask, &own, sizeof own);
  return 0;
}
int64_t stla_getrandom(void *b, size_t n, uint32_t flags) { return BCryptGenRandom(0, b, (ULONG) n, BCRYPT_USE_SYSTEM_PREFERRED_RNG) == 0 ? (int64_t) n : wrong(5); }
/// The version, as the system itself says it: `GetVersionEx` answers what a program was made for.
static OSVERSIONINFOEXW version(void) {
  OSVERSIONINFOEXW v;
  memset(&v, 0, sizeof v);
  v.dwOSVersionInfoSize = sizeof v;
  LONG (WINAPI *f)(OSVERSIONINFOEXW *) = (LONG (WINAPI *)(OSVERSIONINFOEXW *)) (void *) GetProcAddress(GetModuleHandleW(L"ntdll.dll"), "RtlGetVersion");
  if (f) f(&v);
  return v;
}
static void put(char *b, size_t n, const char *s) { size_t l = strlen(s); if (l > n - 1) l = n - 1; memcpy(b, s, l); b[l] = 0; }
static void number(char *b, unsigned long v) { char t[16]; int k = 0; do t[k++] = (char) ('0' + v % 10); while ((v /= 10) > 0); while (k > 0) *b++ = t[--k]; *b = 0; }
/// The code page of the system. `GetACP` answers UTF-8 for this program, because the linker marks it as one that uses that.
static UINT ansi(void) {
  wchar_t w[16];
  return GetLocaleInfoEx(LOCALE_NAME_SYSTEM_DEFAULT, LOCALE_IDEFAULTANSICODEPAGE, w, 16) > 1 && _wtoi(w) > 0 ? (UINT) _wtoi(w) : GetACP();
}
/// The name that Java gives to a code page: one for the system, and one in small letters for a terminal.
static void encoding(char *b, UINT page, int terminal) {
  if (page == 65001) { strcpy(b, "UTF-8"); return; }
  int asia = page == 874 || page == 932 || page == 936 || page == 949 || page == 950;
  if (page == 936 && !terminal) { strcpy(b, "GBK"); return; }
  strcpy(b, terminal ? asia ? "ms" : "cp" : asia ? "MS" : "Cp");
  number(b + 2, page);
}
/// Asks for a function of a library that the program needs seldom.
static void *function(const wchar_t *library, const char *name) { HMODULE m = LoadLibraryExW(library, 0, LOAD_LIBRARY_SEARCH_SYSTEM32); return m ? (void *) GetProcAddress(m, name) : 0; }
/// See system.c: name, version and processor of the system, and the folder for temporary files. Beyond that, only here: the user's folder (4) and name (5), the encoding of the system (6), and those of the output (7) and of the errors (8) if these are terminals.
size_t stla_about(int what, char *b, size_t n) {
  wchar_t w[1024];
  b[0] = 0;
  if (what == 0) {
    OSVERSIONINFOEXW v = version();
    int desk = v.wProductType == VER_NT_WORKSTATION;
    const char *s = v.dwMajorVersion != 10 ? "Windows NT (unknown)" : desk ? v.dwBuildNumber >= 22000 ? "Windows 11" : "Windows 10" :
      v.dwBuildNumber > 26039 ? "Windows Server 2025" : v.dwBuildNumber > 20347 ? "Windows Server 2022" : v.dwBuildNumber > 17676 ? "Windows Server 2019" : "Windows Server 2016";
    put(b, n, s);
  }
  if (what == 1) { OSVERSIONINFOEXW v = version(); char t[40]; number(t, v.dwMajorVersion); strcat(t, "."); number(t + strlen(t), v.dwMinorVersion); put(b, n, t); }
#if defined(__aarch64__)
  if (what == 2) put(b, n, "aarch64");
#else
  if (what == 2) put(b, n, "amd64");
#endif
  if (what == 3 && GetTempPathW(1024, w)) b[narrow(w, b, n - 1)] = 0;
  if (what == 4) {
    BOOL (WINAPI *folder)(HANDLE, wchar_t *, DWORD *) = (BOOL (WINAPI *)(HANDLE, wchar_t *, DWORD *)) function(L"userenv.dll", "GetUserProfileDirectoryW");
    BOOL (WINAPI *token)(HANDLE, DWORD, HANDLE *) = (BOOL (WINAPI *)(HANDLE, DWORD, HANDLE *)) function(L"advapi32.dll", "OpenProcessToken");
    HANDLE t;
    DWORD k = 1024;
    if (folder && token && token(GetCurrentProcess(), TOKEN_QUERY, &t)) { if (folder(t, w, &k)) b[narrow(w, b, n - 1)] = 0; CloseHandle(t); }
  }
  if (what == 5) {
    BOOL (WINAPI *name)(wchar_t *, DWORD *) = (BOOL (WINAPI *)(wchar_t *, DWORD *)) function(L"advapi32.dll", "GetUserNameW");
    DWORD k = 1024;
    if (name && name(w, &k)) b[narrow(w, b, n - 1)] = 0;
  }
  if (what == 6) encoding(b, ansi(), 0);
  if ((what == 7 || what == 8) && stla_isatty(what - 6)) encoding(b, GetConsoleOutputCP(), 1);
  b[n - 1] = 0;
  return strlen(b);
}

// ---------------------------------------------------------------- sockets

static void net(void) { static int begun; if (!__atomic_exchange_n(&begun, 1, __ATOMIC_SEQ_CST)) { WSADATA d; WSAStartup(MAKEWORD(2, 2), &d); } }
/// An address begins with two bytes for the family, as on Linux, and only the number for the long ones is another one.
static const struct sockaddr *own_address(uint8_t *to, const uint8_t *a, size_t *n) { if (*n > 28) *n = 28; memcpy(to, a, *n); if (a[0] == 10) to[0] = AF_INET6; return (const struct sockaddr *) to; }
static void linux_address(uint8_t *a) { if (a[0] == AF_INET6) a[0] = 10; }
static SOCKET sock(int fd) { struct Open o = at(fd); return o.kind == SOCKET_ ? (SOCKET) o.h : INVALID_SOCKET; }
int stla_socket(int family, int kind, int protocol) {
  net();
  SOCKET s = WSASocketW(family == 10 ? AF_INET6 : family, kind & 15, protocol, 0, 0, WSA_FLAG_OVERLAPPED | WSA_FLAG_NO_HANDLE_INHERIT);
  return s == INVALID_SOCKET ? cut() : keep((HANDLE) s, SOCKET_, 0);
}
int stla_connect(int fd, const uint8_t *a, size_t n) { uint8_t t[28]; const struct sockaddr *p = own_address(t, a, &n); return connect(sock(fd), p, (int) n) ? cut() : 0; }
int stla_bind(int fd, const uint8_t *a, size_t n) { uint8_t t[28]; const struct sockaddr *p = own_address(t, a, &n); return bind(sock(fd), p, (int) n) ? cut() : 0; }
int stla_listen(int fd, int backlog) { return listen(sock(fd), backlog) ? cut() : 0; }
int stla_shutdown(int fd, int how) { return shutdown(sock(fd), how) ? cut() : 0; }
/// Whoever sets SO_REUSEADDR there may take an address that somebody uses. Java sets the opposite for servers, and so does this.
int stla_setsockopt(int fd, int level, int name, const void *value, size_t n) {
  if (level == 1 && name == 2) { BOOL yes = 1; return setsockopt(sock(fd), SOL_SOCKET, SO_EXCLUSIVEADDRUSE, (const char *) &yes, sizeof yes) ? cut() : 0; }
  if (level == 41 && name == 26) return setsockopt(sock(fd), IPPROTO_IPV6, IPV6_V6ONLY, value, (int) n) ? cut() : 0;
  return setsockopt(sock(fd), level == 1 ? SOL_SOCKET : level, name, value, (int) n) ? cut() : 0;
}
typedef struct { int fd; short events, revents; } Poll;
/// Whether there is something to read: 1, 0, or 1 also at the end, because `read` answers at once then.
static int ready(struct Open o) {
  DWORD k = 0;
  if (o.kind == PIPE) return PeekNamedPipe(o.h, 0, 0, 0, &k, 0) ? k > 0 : 1;
  if (o.kind != TERMINAL) return 1;
  // Keys that somebody has pressed, but not yet a whole line, would let `read` wait.
  INPUT_RECORD r[128];
  if (!PeekConsoleInputW(o.h, r, 128, &k)) return 1;
  for (DWORD i = 0; i < k; i++) if (r[i].EventType == KEY_EVENT && r[i].Event.KeyEvent.bKeyDown && r[i].Event.KeyEvent.uChar.UnicodeChar == '\r') return 1;
  return 0;
}
int stla_poll(Poll *p, uint64_t n, int ms) {
  struct Open o = at(p->fd);
  p->revents = 0;
  if (o.kind == NONE) { p->revents = 0x20; return 1; }
  if (o.kind == SOCKET_) {
    WSAPOLLFD f = {(SOCKET) o.h, (SHORT) ((p->events & 1 ? POLLRDNORM : 0) | (p->events & 4 ? POLLWRNORM : 0)), 0};
    int r = WSAPoll(&f, 1, ms);
    if (r < 0) return cut();
    if (r > 0) p->revents = (short) ((f.revents & (POLLRDNORM | POLLHUP | POLLERR) ? 1 : 0) | (f.revents & POLLWRNORM ? 4 : 0) | (f.revents & POLLERR ? 8 : 0) | (f.revents & POLLHUP ? 16 : 0));
    return r;
  }
  if (!(p->events & 1)) { p->revents = p->events; return 1; }
  for (ULONGLONG end = GetTickCount64() + (ULONGLONG) (ms < 0 ? 0 : ms); !ready(o); Sleep(1)) if (ms >= 0 && GetTickCount64() >= end) return 0;
  p->revents = 1;
  return 1;
}
int stla_accept(int fd, uint8_t *a, uint32_t *n) {
  int l = (int) *n;
  SOCKET s = accept(sock(fd), (struct sockaddr *) a, &l);
  if (s == INVALID_SOCKET) return cut();
  SetHandleInformation((HANDLE) s, HANDLE_FLAG_INHERIT, 0);
  linux_address(a);
  *n = (uint32_t) l;
  return keep((HANDLE) s, SOCKET_, 0);
}
int stla_getsockname(int fd, uint8_t *a, uint32_t *n) { int l = (int) *n; if (getsockname(sock(fd), (struct sockaddr *) a, &l)) return cut(); linux_address(a); *n = (uint32_t) l; return 0; }
/// One address of a name, in the order that Linux has.
typedef struct Address { int32_t flags, family, kind, protocol; uint32_t size, pad; uint8_t *address; char *name; struct Address *next; uint8_t bytes[28]; } Address;
static int linux_name(int e) { return e == WSAHOST_NOT_FOUND || e == WSANO_DATA ? -2 : e == WSATRY_AGAIN ? -3 : e == WSAEAFNOSUPPORT ? -6 : e == WSA_NOT_ENOUGH_MEMORY ? -10 : -4; }
int stla_getaddrinfo(const char *name, uint64_t service, const uint32_t *hints, uint64_t *out) {
  net();
  Name *t = malloc(sizeof *t);
  if (!t) return -10;
  if (MultiByteToWideChar(CP_UTF8, 0, name, -1, t->w, LONGEST) <= 0) { free(t); return -2; }
  ADDRINFOW h, *l = 0;
  memset(&h, 0, sizeof h);
  h.ai_socktype = (int) hints[2];
  int e = GetAddrInfoW(t->w, 0, &h, &l);
  free(t);
  if (e) return linux_name(e);
  Address *first = 0, **next = &first;
  for (ADDRINFOW *i = l; i; i = i->ai_next) {
    if (i->ai_addrlen > 28 || (i->ai_family != AF_INET && i->ai_family != AF_INET6)) continue;
    Address *a = calloc(1, sizeof *a);
    if (!a) break;
    a->family = i->ai_family == AF_INET6 ? 10 : 2; a->kind = i->ai_socktype; a->protocol = i->ai_protocol; a->size = (uint32_t) i->ai_addrlen; a->address = a->bytes;
    memcpy(a->bytes, i->ai_addr, i->ai_addrlen);
    linux_address(a->bytes);
    *next = a;
    next = &a->next;
  }
  FreeAddrInfoW(l);
  out[0] = (uint64_t) (uintptr_t) first;
  return 0;
}
void stla_freeaddrinfo(uint64_t list) { for (Address *a = (Address *) (uintptr_t) list, *n; a; a = n) { n = a->next; free(a); } }
int stla_getnameinfo(const uint8_t *a, size_t n, char *host, uint32_t size, uint64_t service, uint32_t more, int flags) {
  net();
  uint8_t t[28];
  wchar_t w[NI_MAXHOST];
  const struct sockaddr *p = own_address(t, a, &n);
  int e = GetNameInfoW(p, (socklen_t) n, w, NI_MAXHOST, 0, 0, NI_NAMEREQD);
  if (e) return linux_name(e);
  host[narrow(w, host, size - 1)] = 0;
  return 0;
}

// ---------------------------------------------------------------- other programs

int stla_pipe2(int *fds, int flags) {
  HANDLE r, w;
  if (!CreatePipe(&r, &w, 0, 65536)) return broken();
  fds[0] = keep(r, PIPE, 0);
  if (fds[0] < 0) { CloseHandle(w); return -1; }
  fds[1] = keep(w, PIPE, 0);
  if (fds[1] < 0) { stla_close(fds[0]); return -1; }
  return 0;
}
/// What a program does at its start, in the 128 bytes of runtime/sys.blood: where its three files come from, one higher than their numbers, and its folder.
typedef struct { int from[3], pad; const char *folder; } Actions;
int stla_posix_spawn_file_actions_init(void *a) { memset(a, 0, sizeof(Actions)); return 0; }
int stla_posix_spawn_file_actions_adddup2(void *a, int from, int to) { ((Actions *) a)->from[to] = from + 1; return 0; }
int stla_posix_spawn_file_actions_addchdir_np(void *a, const char *path) { ((Actions *) a)->folder = path; return 0; }
static struct { int pid; HANDLE h; } children[1024];
/// The first of the arguments is the whole command line already: which one is Java's business, see `ProcessBuilder`. The others count for nothing.
int stla_posix_spawnp(int *pid, const char *path, void *actions, uint64_t attributes, char *const *args, char *const *env, const char *variables) {
  Actions *a = actions;
  size_t n = strlen(path) + 1, m = 2;
  for (char *const *e = env; *e; e++) m += strlen(*e) + 1;
  wchar_t *line = malloc(sizeof(wchar_t) * n), *vars = malloc(sizeof(wchar_t) * m), *v = vars;
  Name *f = a->folder ? malloc(sizeof *f) : 0;
  int answer = 0;
  if (!line || !vars || (a->folder && !f)) { free(line); free(vars); free(f); return 12; }
  MultiByteToWideChar(CP_UTF8, 0, path, -1, line, (int) n);
  for (char *const *e = env; *e; e++) v += MultiByteToWideChar(CP_UTF8, 0, *e, -1, v, (int) (m - (size_t) (v - vars)));
  if (v == vars) *v++ = 0;
  *v = 0;
  if (f) MultiByteToWideChar(CP_UTF8, 0, a->folder, -1, f->w, LONGEST);
  // Only these three go to the child, not everything that somebody else opens at the same moment.
  HANDLE own[3];
  STARTUPINFOEXW s;
  memset(&s, 0, sizeof s);
  s.StartupInfo.cb = sizeof s;
  s.StartupInfo.dwFlags = STARTF_USESTDHANDLES;
  for (int i = 0; i < 3; i++) { struct Open o = at(a->from[i] ? a->from[i] - 1 : i); own[i] = 0; if (o.kind != NONE) DuplicateHandle(GetCurrentProcess(), o.h, GetCurrentProcess(), &own[i], 0, TRUE, DUPLICATE_SAME_ACCESS); }
  s.StartupInfo.hStdInput = own[0]; s.StartupInfo.hStdOutput = own[1]; s.StartupInfo.hStdError = own[2];
  HANDLE list[3];
  int k = 0;
  for (int i = 0; i < 3; i++) if (own[i]) list[k++] = own[i];
  SIZE_T size = 0;
  InitializeProcThreadAttributeList(0, 1, 0, &size);
  s.lpAttributeList = malloc(size);
  int good = s.lpAttributeList && InitializeProcThreadAttributeList(s.lpAttributeList, 1, 0, &size) && (k == 0 || UpdateProcThreadAttribute(s.lpAttributeList, 0, PROC_THREAD_ATTRIBUTE_HANDLE_LIST, list, (SIZE_T) k * sizeof(HANDLE), 0, 0));
  PROCESS_INFORMATION p;
  DWORD kind = CREATE_UNICODE_ENVIRONMENT | EXTENDED_STARTUPINFO_PRESENT | (GetConsoleWindow() ? 0 : CREATE_NO_WINDOW);
  if (good && CreateProcessW(0, line, 0, 0, TRUE, kind, vars, f ? f->w : 0, &s.StartupInfo, &p)) {
    CloseHandle(p.hThread);
    *pid = (int) p.dwProcessId;
    AcquireSRWLockExclusive(&table);
    int i = 0;
    while (i < 1024 && children[i].h) i++;
    if (i < 1024) { children[i].h = p.hProcess; children[i].pid = *pid; }
    ReleaseSRWLockExclusive(&table);
    if (i == 1024) CloseHandle(p.hProcess);
  } else { DWORD e = GetLastError(); last = e; answer = OTHER + (int) e; }
  if (s.lpAttributeList) { if (good) DeleteProcThreadAttributeList(s.lpAttributeList); free(s.lpAttributeList); }
  for (int i = 0; i < 3; i++) if (own[i]) CloseHandle(own[i]);
  free(line);
  free(vars);
  free(f);
  return answer;
}
static HANDLE child(int pid, int *i) { for (*i = 0; *i < 1024; ++*i) if (children[*i].h && children[*i].pid == pid) return children[*i].h; return 0; }
/// The code of a program that has ended goes back with all of its 32 bits, see `Sys.waitpid`.
int stla_waitpid(int pid, int *status, int flags) {
  int i;
  AcquireSRWLockShared(&table);
  HANDLE h = child(pid, &i);
  ReleaseSRWLockShared(&table);
  if (!h) return wrong(10);
  DWORD c = 0;
  if (WaitForSingleObject(h, flags & 1 ? 0 : INFINITE) != WAIT_OBJECT_0) return 0;
  GetExitCodeProcess(h, &c);
  AcquireSRWLockExclusive(&table);
  if (children[i].h == h) { children[i].h = 0; CloseHandle(h); }
  ReleaseSRWLockExclusive(&table);
  *status = (int) c;
  return pid;
}
static int raised(int s);
int stla_kill(int pid, int signal) {
  int i;
  AcquireSRWLockShared(&table);
  HANDLE h = child(pid, &i);
  if (!h && pid == stla_getpid()) { ReleaseSRWLockShared(&table); return raised(signal); }
  BOOL r = !h ? FALSE : signal == 0 ? TRUE : TerminateProcess(h, 1);
  DWORD e = GetLastError();
  ReleaseSRWLockShared(&table);
  return !h ? wrong(3) : r ? 0 : failed(e);
}

// ---------------------------------------------------------------- signals

/// Windows has no signals. Ctrl-C and Ctrl-Break are told to a function that runs in a thread of its own, and closing the window, logging off and shutting down count as SIGTERM, as in Java.
static SRWLOCK hearing = SRWLOCK_INIT;
static CONDITION_VARIABLE come = CONDITION_VARIABLE_INIT;
static int kinds[32], waiting[64], first, count;
static int heard_(int s) {
  AcquireSRWLockExclusive(&hearing);
  int k = kinds[s];
  if (k == 2 && count < 64) { waiting[(first + count++) % 64] = s; WakeConditionVariable(&come); }
  ReleaseSRWLockExclusive(&hearing);
  return k;
}
/// A signal that the program sends to itself.
static int raised(int s) { if (s < 0 || s >= 32) return wrong(22); if (s != 0 && heard_(s) == 0) ExitProcess(3); return 0; }
static BOOL WINAPI heard(DWORD what) {
  int s = what == CTRL_C_EVENT ? 2 : what == CTRL_BREAK_EVENT ? 21 : 15;
  if (heard_(s) == 0) return FALSE;
  // The system ends the program when this function comes back from one of the last three.
  if (s == 15) Sleep(INFINITE);
  return TRUE;
}
int stla_signal_set(int s, int kind) {
  static int begun;
  if (s != 2 && s != 4 && s != 8 && s != 11 && s != 15 && s != 21 && s != 22) return -1;
  AcquireSRWLockExclusive(&hearing);
  int old = kinds[s];
  if (kind >= 0) kinds[s] = kind;
  int start = kind > 0 && !begun;
  if (start) begun = 1;
  ReleaseSRWLockExclusive(&hearing);
  if (start) SetConsoleCtrlHandler(heard, TRUE);
  return old;
}
int stla_signal_next(void) {
  AcquireSRWLockExclusive(&hearing);
  while (count == 0) SleepConditionVariableSRW(&come, &hearing, INFINITE, 0);
  int s = waiting[first];
  first = (first + 1) % 64;
  count--;
  ReleaseSRWLockExclusive(&hearing);
  return s;
}
void stla_pipes(void) { }
void stla_files(int more) { }

// ---------------------------------------------------------------- the C library

const void *stla_memchr(const void *b, int c, size_t n) { return memchr(b, c, n); }
void *stla_memcpy(void *to, const void *from, size_t n) { return memcpy(to, from, n); }
size_t stla_strlen(const char *s) { return strlen(s); }
/// The user's language and country, once for messages and once for formats, and the encoding of the system: see `Host`.
uint64_t stla_newlocale(int parts, const char *name, uint64_t base) { return 1; }
void stla_freelocale(uint64_t l) { }
uint64_t stla_uselocale(uint64_t l) { return 0; }
static const char *named(LCID id, char *t) {
  wchar_t w[LOCALE_NAME_MAX_LENGTH];
  size_t k = LCIDToLocaleName(id, w, LOCALE_NAME_MAX_LENGTH, 0) > 0 ? narrow(w, t, 80) : 0;
  t[k] = 0;
  for (char *c = t; *c; c++) if (*c == '-') *c = '_';
  return t;
}
const char *stla_nl_langinfo_l(int item, uint64_t l) {
  static _Thread_local char a[96], b[96];
  // As in Java: if the messages and the formats have the same language, the region of the formats counts for both.
  LCID ui = MAKELCID(GetUserDefaultUILanguage(), SORT_DEFAULT), user = GetUserDefaultLCID();
  if (item == 0x5ffff) return named(PRIMARYLANGID(LANGIDFROMLCID(ui)) == PRIMARYLANGID(LANGIDFROMLCID(user)) ? user : ui, a);
  if (item == 0xffff) return named(user, b);
  static _Thread_local char c[16];
  encoding(c, ansi(), 0);
  return c;
}
/// The text of the last error of this thread, if it is the one that is asked for: Linux has one number for several of Windows. As in Java, the full stop and the line end behind it are gone.
const char *stla_strerror_l(int e, uint64_t l) {
  static _Thread_local char t[1024];
  static const int BACK[][2] = {{2, ERROR_FILE_NOT_FOUND}, {5, ERROR_IO_DEVICE}, {9, ERROR_INVALID_HANDLE}, {12, ERROR_NOT_ENOUGH_MEMORY}, {13, ERROR_ACCESS_DENIED}, {17, ERROR_FILE_EXISTS}, {18, ERROR_NOT_SAME_DEVICE}, {20, ERROR_DIRECTORY}, {21, ERROR_ACCESS_DENIED},
    {22, ERROR_INVALID_PARAMETER}, {24, ERROR_TOO_MANY_OPEN_FILES}, {28, ERROR_DISK_FULL}, {29, ERROR_SEEK_ON_DEVICE}, {30, ERROR_WRITE_PROTECT}, {32, ERROR_BROKEN_PIPE}, {39, ERROR_DIR_NOT_EMPTY}};
  DWORD w = e >= OTHER ? (DWORD) (e - OTHER) : 0;
  if (!w) for (size_t i = 0; i < sizeof ERRORS / sizeof ERRORS[0]; i++) if (ERRORS[i][1] == e && (DWORD) ERRORS[i][0] == last) w = last;
  if (!w) for (size_t i = 0; i < sizeof NET / sizeof NET[0]; i++) if (NET[i][1] == e && (!w || (DWORD) NET[i][0] == last)) w = (DWORD) NET[i][0];
  if (!w) for (size_t i = 0; i < sizeof BACK / sizeof BACK[0]; i++) if (BACK[i][0] == e) w = (DWORD) BACK[i][1];
  wchar_t m[512];
  DWORD n = w ? FormatMessageW(FORMAT_MESSAGE_FROM_SYSTEM | FORMAT_MESSAGE_IGNORE_INSERTS, 0, w, 0, m, 512, 0) : 0;
  if (n == 0) { put(t, sizeof t, "Unknown error "); number(t + strlen(t), (unsigned long) e); return t; }
  if (n > 3 && m[n - 1] == '\n') n--;
  if (n > 3 && m[n - 1] == '\r') n--;
  if (n > 3 && m[n - 1] == '.') n--;
  m[n] = 0;
  t[narrow(m, t, sizeof t - 1)] = 0;
  return t;
}
const char *stla_gai_strerror(int e) { return e == -3 ? "Temporary failure in name resolution" : "Name or service not known"; }
