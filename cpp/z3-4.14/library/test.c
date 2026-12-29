// What the logs of Apalache do not show about bridge.c: several threads, `interrupt`, full memory, errors. Each part says what it has seen; compare it with the same program over the original library.
//   test [THREADS [MB]]
// With a second number it also does what the original cannot do safely (two threads with one context), and gives Z3 only so much memory.
#define _GNU_SOURCE
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#if defined(_WIN32)
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#define __thread __declspec(thread)
typedef struct { HANDLE h; void *(*f)(void *); void *a; } *pthread_t;
static DWORD WINAPI begins(void *t) { pthread_t p = t; p->f(p->a); return 0; }
static void pthread_create(pthread_t *t, void *none, void *(*f)(void *), void *a) { (void) none; *t = malloc(sizeof **t); (*t)->f = f; (*t)->a = a; (*t)->h = CreateThread(0, 1 << 20, begins, *t, STACK_SIZE_PARAM_IS_A_RESERVATION, 0); }
static void pthread_join(pthread_t t, void *none) { (void) none; WaitForSingleObject(t->h, INFINITE); CloseHandle(t->h); free(t); }
static void usleep(unsigned us) { Sleep(us / 1000); }
static double now(void) { LARGE_INTEGER c, f; QueryPerformanceCounter(&c); QueryPerformanceFrequency(&f); return (double) c.QuadPart / (double) f.QuadPart; }
#else
#include <pthread.h>
#include <time.h>
#include <unistd.h>
static double now(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return t.tv_sec + t.tv_nsec / 1e9; }
#endif

typedef uint64_t u64;
void z3b_text(char *, u64); void z3b_globalParamSet(const char *, const char *); u64 z3b_globalParamGet(const char *);
u64 z3b_mkContextRc(u64); void z3b_delContext(u64); void z3b_interrupt(u64); void z3b_setInternalErrorHandler(u64); void z3b_incRef(u64, u64); void z3b_decRef(u64, u64);
u64 z3b_mkParams(u64); void z3b_paramsIncRef(u64, u64); void z3b_paramsSetUint(u64, u64, u64, int32_t); void z3b_paramsSetSymbol(u64, u64, u64, u64); u64 z3b_mkStringSymbol(u64, const char *); u64 z3b_paramsToString(u64, u64);
u64 z3b_mkIntSort(u64); u64 z3b_mkBoolSort(u64); u64 z3b_mkConst(u64, u64, u64); u64 z3b_mkEq(u64, u64, u64); u64 z3b_mkDistinct(u64, int32_t, const u64 *); u64 z3b_mkNot(u64, u64); u64 z3b_mkOr(u64, int32_t, const u64 *); u64 z3b_mkAdd(u64, int32_t, const u64 *); u64 z3b_mkMul(u64, int32_t, const u64 *); u64 z3b_mkLe(u64, u64, u64); u64 z3b_mkLt(u64, u64, u64); u64 z3b_mkGe(u64, u64, u64);
u64 z3b_mkInt(u64, int32_t, u64); u64 z3b_mkNumeral(u64, const char *, u64); u64 z3b_mkSelect(u64, u64, u64);
u64 z3b_mkSolver(u64); void z3b_solverIncRef(u64, u64); void z3b_solverDecRef(u64, u64); void z3b_solverSetParams(u64, u64, u64); void z3b_solverPush(u64, u64); void z3b_solverPop(u64, u64, int32_t); void z3b_solverAssert(u64, u64, u64); int32_t z3b_solverCheck(u64, u64); u64 z3b_solverGetModel(u64, u64); u64 z3b_solverGetReasonUnknown(u64, u64); u64 z3b_solverToString(u64, u64);
u64 z3b_solverGetStatistics(u64, u64); void z3b_statsIncRef(u64, u64); void z3b_statsDecRef(u64, u64); int32_t z3b_statsSize(u64, u64); u64 z3b_statsGetKey(u64, u64, int32_t);
void z3b_modelIncRef(u64, u64); void z3b_modelDecRef(u64, u64); int32_t z3b_modelEval(u64, u64, u64, int32_t, u64 *); u64 z3b_astToString(u64, u64); u64 z3b_getNumeralString(u64, u64); int32_t z3b_getErrorCode(u64); u64 z3b_getErrorMsg(u64, int32_t);

static const char *text(u64 n) { static __thread char b[1 << 16]; n &= (1ull << 40) - 1; if (!n) return "(none)"; char *t = malloc(n); z3b_text(t, n - 1); t[n - 1] = 0; snprintf(b, sizeof b, "%s", t); free(t); return b; }
static const char *error(u64 c) { int32_t e = z3b_getErrorCode(c); return e ? text(z3b_getErrorMsg(c, e)) : "no error"; }
/// As in the original, a term only stays until the next one is made, unless somebody holds it.
static u64 made(u64 c, u64 a) { z3b_incRef(c, a); return a; }
static u64 variable(u64 c, const char *n) { return made(c, z3b_mkConst(c, z3b_mkStringSymbol(c, n), z3b_mkIntSort(c))); }
static u64 context(void) { u64 c = z3b_mkContextRc(0); z3b_setInternalErrorHandler(c); return c; }
/// N pigeons in N - 1 holes: unsatisfiable, and hard.
static u64 pigeons(u64 c, int n) {
  u64 s = z3b_mkSolver(c); z3b_solverIncRef(c, s); u64 x[64], one = made(c, z3b_mkInt(c, 1, z3b_mkIntSort(c))), last = made(c, z3b_mkInt(c, n - 1, z3b_mkIntSort(c)));
  for (int i = 0; i < n; i++) { char b[16]; snprintf(b, sizeof b, "p%d", i); x[i] = variable(c, b); z3b_solverAssert(c, s, z3b_mkGe(c, x[i], one)); z3b_solverAssert(c, s, z3b_mkLe(c, x[i], last)); }
  for (int i = 0; i < n; i++) for (int j = 0; j < i; j++) z3b_solverAssert(c, s, z3b_mkNot(c, z3b_mkEq(c, x[i], x[j])));
  return s;
}
static const char *said(int32_t r) { return r > 0 ? "sat" : r < 0 ? "unsat" : "unknown"; }

/// Each thread has a context of its own, and closes and opens it again. All get the same answers.
static void *own(void *a) {
  char *o = malloc(4096); o[0] = 0;
  for (int k = 0; k < 3; k++) {
    u64 c = context(), s = pigeons(c, 7), x = variable(c, "x"), t; strcat(o, said(z3b_solverCheck(c, s))); strcat(o, " ");
    u64 q = z3b_mkSolver(c); z3b_solverIncRef(c, q); u64 two[2] = {x, x}, square = made(c, z3b_mkMul(c, 2, two)); z3b_solverAssert(c, q, z3b_mkEq(c, square, z3b_mkInt(c, (42 + k) * (42 + k), z3b_mkIntSort(c)))); z3b_solverAssert(c, q, z3b_mkGe(c, x, z3b_mkInt(c, 0, z3b_mkIntSort(c))));
    strcat(o, said(z3b_solverCheck(c, q)));
    if (z3b_solverCheck(c, q) > 0) { u64 m = z3b_solverGetModel(c, q); z3b_modelIncRef(c, m); if (z3b_modelEval(c, m, x, 1, &t)) { z3b_incRef(c, t); strcat(o, " x = "); strcat(o, text(z3b_getNumeralString(c, t))); } }
    strcat(o, "; "); z3b_delContext(c);
  }
  *(char **) a = o; return 0;
}
/// One thread makes terms and checks, and another one asks for the statistics all the time, as Apalache does with --debug. In the original that is a race; here one waits for the other.
static struct { u64 c, s; volatile int over; long asked; } both;
static void *asks(void *a) { (void) a; while (!both.over) { u64 t = z3b_solverGetStatistics(both.c, both.s); z3b_statsIncRef(both.c, t); int32_t n = z3b_statsSize(both.c, t); for (int32_t i = 0; i < n; i++) z3b_statsGetKey(both.c, t, i); z3b_statsDecRef(both.c, t); both.asked++; } return 0; }

static struct { u64 c, s; volatile int32_t r; volatile double began, ended; } busy;
static void *checks(void *a) { (void) a; busy.began = now(); busy.r = z3b_solverCheck(busy.c, busy.s); busy.ended = now(); return 0; }

int main(int n, char **a) {
  int k = n > 1 ? atoi(a[1]) : 16; setvbuf(stdout, 0, _IONBF, 0);
  // Global parameters, set before and after a context has begun; and one that does not exist.
  z3b_globalParamSet("smt.random_seed", "7"); u64 c = context(); printf("seed %s, ", text(z3b_globalParamGet("smt.random_seed"))); z3b_globalParamSet("smt.random_seed", "9"); printf("then %s; ", text(z3b_globalParamGet("smt.random_seed")));
  printf("no such parameter: %s\n", z3b_globalParamGet("smt.no_such_thing") >> 40 ? "there" : "not there"); z3b_globalParamSet("smt.random_seed", "0");
  // Errors: the code and the text, and that the next call has none.
  u64 x = variable(c, "x"), b = made(c, z3b_mkConst(c, z3b_mkStringSymbol(c, "b"), z3b_mkBoolSort(c))), two[2] = {x, b};
  u64 bad = z3b_mkAdd(c, 2, two); printf("x + b: %s; %s\n", bad ? "a term" : "nothing", error(c)); bad = z3b_mkSelect(c, x, x); printf("x[x]: %s\n", error(c)); bad = z3b_mkNumeral(c, "12a", z3b_mkIntSort(c)); printf("the number 12a: %s\n", error(c));
  z3b_mkInt(c, 3, z3b_mkIntSort(c)); printf("afterwards: %s\n", error(c)); printf("a text: %s; ", text(z3b_astToString(c, z3b_mkLt(c, x, z3b_mkInt(c, 3, z3b_mkIntSort(c)))))); printf("one that is empty: \"%s\"\n", text(z3b_solverToString(c, z3b_mkSolver(c))));
  z3b_delContext(c);
  // Threads with a context each.
  pthread_t t[256]; char *o[256]; for (int i = 0; i < k; i++) pthread_create(&t[i], 0, own, &o[i]); for (int i = 0; i < k; i++) pthread_join(t[i], 0); int same = 0; for (int i = 0; i < k; i++) same += !strcmp(o[i], o[0]); printf("%d threads: %s%s\n", k, o[0], same == k ? "" : "NOT ALL THE SAME");
  // Two threads with one context.
  if (n > 2) {
    both.c = context(); both.s = pigeons(both.c, 8); pthread_create(&t[0], 0, asks, 0); int32_t r = 1; u64 y = variable(both.c, "y"); int good = 0;
    for (int i = 0; i < 300; i++) { z3b_solverPush(both.c, both.s); z3b_solverAssert(both.c, both.s, z3b_mkLe(both.c, y, z3b_mkInt(both.c, i, z3b_mkIntSort(both.c)))); r = z3b_solverCheck(both.c, both.s); good += r < 0; z3b_solverPop(both.c, both.s, 1); }
    both.over = 1; pthread_join(t[0], 0); printf("one thread checks, another one asks: %d of 300 unsat, %s\n", good, error(both.c)); fprintf(stderr, "asked %ld times\n", both.asked); z3b_delContext(both.c);
  }
  // Interrupts: during a check, and what the next check says after that.
  double worst = 0; int wrong = 0;
  for (int i = 0; i < 20; i++) {
    busy.c = context(); busy.s = pigeons(busy.c, 14); pthread_create(&t[0], 0, checks, 0); usleep(20000 + 7000 * i); double at = now(); z3b_interrupt(busy.c); pthread_join(t[0], 0); double late = busy.ended - at; if (late > worst) worst = late; if (busy.r != 0) wrong++;
    if (i == 0) printf("interrupted: %s, because: %s; ", said(busy.r), text(z3b_solverGetReasonUnknown(busy.c, busy.s)));
    u64 s = pigeons(busy.c, 5); int32_t r = z3b_solverCheck(busy.c, s); if (i == 0) printf("the next check: %s\n", said(r)); if (r >= 0) wrong++; z3b_delContext(busy.c);
  }
  printf("20 interrupts, %d wrong\n", wrong); fprintf(stderr, "the slowest one took %.3f ms\n", worst * 1000);
  // A time limit, and a check without one behind it.
  c = context(); u64 s = pigeons(c, 14), p = z3b_mkParams(c); z3b_paramsIncRef(c, p); z3b_paramsSetUint(c, p, z3b_mkStringSymbol(c, "timeout"), 100); z3b_solverSetParams(c, s, p); double at = now(); int32_t r = z3b_solverCheck(c, s); printf("with a limit of 100 ms: %s\n", said(r)); fprintf(stderr, "after %.1f ms\n", (now() - at) * 1000); z3b_delContext(c);
  // Full memory: a limit that Z3 itself looks at.
  if (n > 2) { z3b_globalParamSet("memory_max_size", a[2]); c = context(); s = pigeons(c, 40); r = z3b_solverCheck(c, s); printf("with %s MB: %s, %s\n", a[2], said(r), error(c)); printf("because: %s\n", text(z3b_solverGetReasonUnknown(c, s))); z3b_delContext(c); }
  return 0;
}
