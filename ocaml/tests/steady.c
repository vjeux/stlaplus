/* Loaded into tlapm while it is checked (LD_PRELOAD), so that two runs with the same input write the same: the clock
   stands still, random numbers start from the same seed, and there seems to be one processor, so tlapm runs one prover at
   a time unless it is told otherwise. Other programs are left alone. */
#define _GNU_SOURCE
#include <dlfcn.h>
#include <errno.h>
#include <string.h>
#include <sys/time.h>
#include <time.h>
#include <unistd.h>

#define NOW 1767323045 /* 2026-01-02 03:04:05 UTC */

static int steady(void)
{
  static int known;
  if (known == 0) known = strcmp(program_invocation_short_name, "tlapm") == 0 ? 1 : 2;
  return known == 1;
}

int clock_gettime(clockid_t c, struct timespec *t)
{
  static int (*real)(clockid_t, struct timespec *);
  if (steady() && c == CLOCK_REALTIME) { t->tv_sec = NOW; t->tv_nsec = 0; return 0; }
  if (real == NULL) real = dlsym(RTLD_NEXT, "clock_gettime");
  return real(c, t);
}

int gettimeofday(struct timeval *t, void *zone)
{
  struct timespec s;
  if (steady()) { t->tv_sec = NOW; t->tv_usec = 0; return 0; }
  clock_gettime(CLOCK_REALTIME, &s);
  t->tv_sec = s.tv_sec;
  t->tv_usec = s.tv_nsec / 1000;
  return 0;
}

time_t time(time_t *p)
{
  struct timespec s;
  if (steady()) s.tv_sec = NOW; else clock_gettime(CLOCK_REALTIME, &s);
  if (p != NULL) *p = s.tv_sec;
  return s.tv_sec;
}

ssize_t getrandom(void *b, size_t n, unsigned flags)
{
  static ssize_t (*real)(void *, size_t, unsigned);
  if (steady()) { for (size_t i = 0; i < n; i++) ((unsigned char *) b)[i] = 17 * i + 5; return n; }
  if (real == NULL) real = dlsym(RTLD_NEXT, "getrandom");
  return real(b, n, flags);
}

int getentropy(void *b, size_t n)
{
  return getrandom(b, n, 0) == (ssize_t) n ? 0 : -1;
}

long sysconf(int name)
{
  static long (*real)(int);
  if (steady() && name == _SC_NPROCESSORS_ONLN) return 1;
  if (real == NULL) real = dlsym(RTLD_NEXT, "sysconf");
  return real(name);
}
