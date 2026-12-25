#define _GNU_SOURCE
#include <dlfcn.h>
#include <fcntl.h>
#include <stdlib.h>
#include <sys/mman.h>
#include <unistd.h>
/* Writes one byte into $EXEC_MARK for each piece of memory that becomes executable and belongs to no file. */
static void mark(int flags) { const char *p = getenv("EXEC_MARK"); if (p) { int f = open(p, O_WRONLY | O_CREAT | O_APPEND, 0644); if (f >= 0) { ssize_t k = write(f, "x", 1); (void) k; close(f); } } }
void *mmap(void *a, size_t n, int prot, int flags, int fd, off_t o) { static void *(*r)(void *, size_t, int, int, int, off_t); if (!r) r = dlsym(RTLD_NEXT, "mmap"); if ((prot & PROT_EXEC) && (flags & MAP_ANONYMOUS)) mark(flags); return r(a, n, prot, flags, fd, o); }
void *mmap64(void *a, size_t n, int prot, int flags, int fd, off_t o) { static void *(*r)(void *, size_t, int, int, int, off_t); if (!r) r = dlsym(RTLD_NEXT, "mmap64"); if ((prot & PROT_EXEC) && (flags & MAP_ANONYMOUS)) mark(flags); return r(a, n, prot, flags, fd, o); }
int mprotect(void *a, size_t n, int prot) { static int (*r)(void *, size_t, int); if (!r) r = dlsym(RTLD_NEXT, "mprotect"); if (prot & PROT_EXEC) mark(0); return r(a, n, prot); }
