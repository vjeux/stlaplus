// Z3 for programs that hand over addresses and numbers: the functions that Z3's Java classes need for Apalache, each with the name of its method in Native.java and `z3b_` in front.
//
// All that Z3 knows lies in one piece of memory, which every function of the port gets. So each context is a Z3 of its own here. Threads that have a context each do not wait for each other, and closing a context gives its memory back.
// Two threads that use the same context do wait for each other. Only `z3b_interrupt` does not: it leaves a mark, which the Z3 that runs sees within a moment, and that calls Z3's own function.
//
// A function with a text answers its length and 1 more, or 0 if there is none. This thread fetches it with `z3b_text`.
//
// If the port is a library of its own, its checks do not end the program, but the function gives back 0. Compile this file with -DZ3_LIBRARY then: it looks after each call, and ends the program.
#define _GNU_SOURCE
#if defined(_WIN32)
#define _WIN32_WINNT 0x0A00
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#else
#include <pthread.h>
#include <sys/mman.h>
#include <unistd.h>
#endif
#include <stdatomic.h>
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

// runtime/exports.blood: the memory and its length come first.
void z3x_open(uint8_t *, size_t, uint64_t);
uint64_t z3x_mk_context(uint8_t *, size_t);
void z3x_del_context(uint8_t *, size_t, uint64_t);
void z3x_interrupt(uint8_t *, size_t, uint64_t);
void z3x_set_quiet(uint8_t *, size_t, uint64_t);
uint64_t z3x_global_param(uint8_t *, size_t, uint64_t);
void z3x_global_param_set(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_global_param_too(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_inc_ref(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_dec_ref(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_mk_params(uint8_t *, size_t, uint64_t);
void z3x_params_inc_ref(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_params_dec_ref(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_params_set_bool(uint8_t *, size_t, uint64_t, uint64_t, uint64_t, bool);
void z3x_params_set_uint(uint8_t *, size_t, uint64_t, uint64_t, uint64_t, uint32_t);
void z3x_params_set_double(uint8_t *, size_t, uint64_t, uint64_t, uint64_t, double);
void z3x_params_set_symbol(uint8_t *, size_t, uint64_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_params_to_string(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_mk_string_symbol(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_mk_uninterpreted_sort(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_mk_bool_sort(uint8_t *, size_t, uint64_t);
uint64_t z3x_mk_int_sort(uint8_t *, size_t, uint64_t);
uint64_t z3x_mk_array_sort(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_const(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_true(uint8_t *, size_t, uint64_t);
uint64_t z3x_mk_false(uint8_t *, size_t, uint64_t);
uint64_t z3x_mk_eq(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_distinct(uint8_t *, size_t, uint64_t, uint32_t, uint64_t);
uint64_t z3x_mk_not(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_mk_ite(uint8_t *, size_t, uint64_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_implies(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_and(uint8_t *, size_t, uint64_t, uint32_t, uint64_t);
uint64_t z3x_mk_or(uint8_t *, size_t, uint64_t, uint32_t, uint64_t);
uint64_t z3x_mk_add(uint8_t *, size_t, uint64_t, uint32_t, uint64_t);
uint64_t z3x_mk_mul(uint8_t *, size_t, uint64_t, uint32_t, uint64_t);
uint64_t z3x_mk_sub(uint8_t *, size_t, uint64_t, uint32_t, uint64_t);
uint64_t z3x_mk_unary_minus(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_mk_div(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_mod(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_power(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_lt(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_le(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_gt(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_ge(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_select(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_store(uint8_t *, size_t, uint64_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_const_array(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_map(uint8_t *, size_t, uint64_t, uint64_t, uint32_t, uint64_t);
uint64_t z3x_mk_numeral(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint64_t z3x_mk_int(uint8_t *, size_t, uint64_t, int32_t, uint64_t);
uint64_t z3x_mk_int64(uint8_t *, size_t, uint64_t, int64_t, uint64_t);
uint32_t z3x_get_symbol_kind(uint8_t *, size_t, uint64_t, uint64_t);
int32_t z3x_get_symbol_int(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_get_symbol_string(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_get_sort_name(uint8_t *, size_t, uint64_t, uint64_t);
uint32_t z3x_get_sort_id(uint8_t *, size_t, uint64_t, uint64_t);
bool z3x_is_eq_sort(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint32_t z3x_get_sort_kind(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_get_array_sort_domain(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_get_array_sort_range(uint8_t *, size_t, uint64_t, uint64_t);
bool z3x_is_eq_func_decl(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint32_t z3x_get_func_decl_id(uint8_t *, size_t, uint64_t, uint64_t);
uint32_t z3x_get_domain_size(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_get_app_decl(uint8_t *, size_t, uint64_t, uint64_t);
uint32_t z3x_get_app_num_args(uint8_t *, size_t, uint64_t, uint64_t);
bool z3x_is_eq_ast(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
uint32_t z3x_get_ast_id(uint8_t *, size_t, uint64_t, uint64_t);
uint32_t z3x_get_ast_hash(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_get_sort(uint8_t *, size_t, uint64_t, uint64_t);
int32_t z3x_get_bool_value(uint8_t *, size_t, uint64_t, uint64_t);
uint32_t z3x_get_ast_kind(uint8_t *, size_t, uint64_t, uint64_t);
bool z3x_is_app(uint8_t *, size_t, uint64_t, uint64_t);
bool z3x_is_numeral_ast(uint8_t *, size_t, uint64_t, uint64_t);
bool z3x_is_algebraic_number(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_get_numeral_string(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_model_inc_ref(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_model_dec_ref(uint8_t *, size_t, uint64_t, uint64_t);
bool z3x_model_eval(uint8_t *, size_t, uint64_t, uint64_t, uint64_t, bool, uint64_t);
void z3x_set_ast_print_mode(uint8_t *, size_t, uint64_t, uint32_t);
uint64_t z3x_ast_to_string(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_sort_to_string(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_func_decl_to_string(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_model_to_string(uint8_t *, size_t, uint64_t, uint64_t);
uint32_t z3x_get_error_code(uint8_t *, size_t, uint64_t);
uint64_t z3x_get_error_msg(uint8_t *, size_t, uint64_t, uint32_t);
uint64_t z3x_mk_solver(uint8_t *, size_t, uint64_t);
uint64_t z3x_mk_solver_for_logic(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_solver_set_params(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
void z3x_solver_inc_ref(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_solver_dec_ref(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_solver_push(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_solver_pop(uint8_t *, size_t, uint64_t, uint64_t, uint32_t);
void z3x_solver_assert(uint8_t *, size_t, uint64_t, uint64_t, uint64_t);
int32_t z3x_solver_check(uint8_t *, size_t, uint64_t, uint64_t);
int32_t z3x_solver_check_assumptions(uint8_t *, size_t, uint64_t, uint64_t, uint32_t, uint64_t);
uint64_t z3x_solver_get_model(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_solver_get_statistics(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_solver_to_string(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_stats_to_string(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_stats_inc_ref(uint8_t *, size_t, uint64_t, uint64_t);
void z3x_stats_dec_ref(uint8_t *, size_t, uint64_t, uint64_t);
uint32_t z3x_stats_size(uint8_t *, size_t, uint64_t, uint64_t);
uint64_t z3x_stats_get_key(uint8_t *, size_t, uint64_t, uint64_t, uint32_t);
bool z3x_stats_is_uint(uint8_t *, size_t, uint64_t, uint64_t, uint32_t);
bool z3x_stats_is_double(uint8_t *, size_t, uint64_t, uint64_t, uint32_t);
uint32_t z3x_stats_get_uint_value(uint8_t *, size_t, uint64_t, uint64_t, uint32_t);
double z3x_stats_get_double_value(uint8_t *, size_t, uint64_t, uint64_t, uint32_t);
uint64_t z3x_solver_get_reason_unknown(uint8_t *, size_t, uint64_t, uint64_t);
#if defined(Z3_LIBRARY)
int32_t z3rt_last_trap_code(void);
const char *z3rt_last_trap_msg(void);
int32_t z3rt_thread_enter(void);
#endif

/// Nothing lies below this place, see mem.blood.
enum { LOW = 16384 };
/// The addresses for the stack. A part at its end stays empty, so that it cannot run into what lies below.
static const size_t ROOM = 256 << 20, EMPTY = 1 << 20;
/// Where that part begins: behind the variables, which take less than half of this.
static const size_t BEGIN = 1 << 20;

// ---------------------------------------------------------------- the system: locks, and addresses that get memory when somebody touches them

#if defined(_WIN32)
typedef SRWLOCK Lock;
#define UNLOCKED SRWLOCK_INIT
static void lock(Lock *l) { AcquireSRWLockExclusive(l); }
static void unlock(Lock *l) { ReleaseSRWLockExclusive(l); }

/// Windows counts memory as soon as somebody may use it, and does not give more than there is. So nobody may at first. A thread that touches a place gets here, takes some, and goes on. Parts that nobody may touch at all stay an error.
/// The memories of all Z3s, in no order; one with the address 0 is free. Whoever looks for one while others come and go only has to find those that are there all the time.
static struct Area { size_t at, size, empty; } areas[4096];
static LONG CALLBACK touched(EXCEPTION_POINTERS *e) {
  const EXCEPTION_RECORD *r = e->ExceptionRecord;
  if (r->ExceptionCode != EXCEPTION_ACCESS_VIOLATION || r->NumberParameters < 2 || r->ExceptionInformation[0] > 1) return EXCEPTION_CONTINUE_SEARCH;
  size_t a = r->ExceptionInformation[1], piece = 1 << 20;
  for (int i = 0; i < 4096; i++) {
    size_t at = __atomic_load_n(&areas[i].at, __ATOMIC_ACQUIRE), size = areas[i].size, empty = areas[i].empty;
    if (!at || a - at >= size) continue;
    size_t n = a - at, from = n / piece * piece, end = from + piece < size ? from + piece : size;
    if (n < LOW || n - empty < EMPTY) return EXCEPTION_CONTINUE_SEARCH;
    if (from < LOW) from = LOW;
    if (from - empty < EMPTY) from = empty + EMPTY;
    if (end > empty && end - empty < EMPTY) end = empty;
    if (VirtualAlloc((void *) (at + from), end - from, MEM_COMMIT, PAGE_READWRITE)) return EXCEPTION_CONTINUE_EXECUTION;
    static const char m[] = "Z3: Windows did not give more memory\n";
    DWORD w;
    WriteFile(GetStdHandle(STD_ERROR_HANDLE), m, sizeof m - 1, &w, 0);
    TerminateProcess(GetCurrentProcess(), 134);
  }
  return EXCEPTION_CONTINUE_SEARCH;
}
/// Addresses for so many bytes, or 0. The first page and the empty part of the stack are forbidden.
static uint8_t *addresses(size_t size, size_t empty) {
  static Lock coming = UNLOCKED;
  static bool here;
  size_t at = (size_t) VirtualAlloc(0, size, MEM_RESERVE, PAGE_READWRITE);
  if (!at) return 0;
  lock(&coming);
  if (!here) here = AddVectoredExceptionHandler(1, touched) != 0;
  int i = 0;
  while (i < 4096 && areas[i].at) i++;
  if (i < 4096) { areas[i].size = size; areas[i].empty = empty; __atomic_store_n(&areas[i].at, at, __ATOMIC_RELEASE); }
  unlock(&coming);
  if (i < 4096 && here) return (uint8_t *) at;
  VirtualFree((void *) at, 0, MEM_RELEASE);
  return 0;
}
static void leave(uint8_t *at, size_t size) {
  for (int i = 0; i < 4096; i++) if (areas[i].at == (size_t) at) __atomic_store_n(&areas[i].at, 0, __ATOMIC_RELEASE);
  VirtualFree(at, 0, MEM_RELEASE);
}
/// Bytes of the machine's memory.
static size_t machine(void) { MEMORYSTATUSEX m = {sizeof m}; return GlobalMemoryStatusEx(&m) ? m.ullTotalPhys : 0; }
#else
typedef pthread_mutex_t Lock;
#define UNLOCKED PTHREAD_MUTEX_INITIALIZER
static void lock(Lock *l) { pthread_mutex_lock(l); }
static void unlock(Lock *l) { pthread_mutex_unlock(l); }
static uint8_t *addresses(size_t size, size_t empty) {
  uint8_t *at = mmap(0, size, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS | MAP_NORESERVE, -1, 0);
  if (at == MAP_FAILED) return 0;
  if (sysconf(_SC_PAGESIZE) <= LOW) mprotect(at, LOW, PROT_NONE); // pages can be larger, 64 KB on some machines with ARM
  mprotect(at + empty, EMPTY, PROT_NONE);
  return at;
}
static void leave(uint8_t *at, size_t size) { munmap(at, size); }
static size_t machine(void) { return (size_t) sysconf(_SC_PHYS_PAGES) * (size_t) sysconf(_SC_PAGESIZE); }
#endif

// ---------------------------------------------------------------- a Z3

/// `told`: how many global parameters it knows. `wanted`: another thread wants it to stop what it does.
typedef struct Place { uint8_t *mem; size_t size; uint64_t context, top; Lock lock; atomic_int wanted; int told; } Place;
/// Two words of its memory, see library.blood: where the stack begins, and the address of its `Place`.
enum { STACK = LOW + 120, PLACE = LOW };
static uint64_t *word(Place *p, size_t at) { return (uint64_t *) (p->mem + at); }

/// The first call of each thread.
static void begins(void) {
#if defined(Z3_LIBRARY)
  static __thread bool here;
  if (!here) { here = true; z3rt_thread_enter(); }
#endif
}
static void stop(const char *why) { fflush(stdout); fprintf(stderr, "Z3: %s\n", why); fflush(stderr); _exit(134); }

/// All global parameters in the order in which they came, for the Z3s that begin later, and for the others when they are used the next time.
static struct Global { char *name, *value; } *globals;
static int known;
static Lock global = UNLOCKED;

/// What a call gets from outside lies above its stack, which begins below it.
static uint64_t hand(Place *p, const void *from, size_t n) {
  uint64_t at = (*word(p, STACK) - n) & ~15ull;
  if (n > ROOM / 4) stop("too many arguments in one call");
  memcpy(p->mem + at, from, n);
  return *word(p, STACK) = at;
}
/// After each call.
static void back(Place *p) {
  *word(p, STACK) = p->top;
#if defined(Z3_LIBRARY)
  if (z3rt_last_trap_code()) stop(z3rt_last_trap_msg());
#endif
}
static void catchUp(Place *p) {
  lock(&global);
  for (; p->told < known; p->told++) { uint64_t n = hand(p, globals[p->told].name, strlen(globals[p->told].name) + 1), v = hand(p, globals[p->told].value, strlen(globals[p->told].value) + 1); z3x_global_param_too(p->mem, p->size, n, v); back(p); }
  unlock(&global);
}

/// Memory for a Z3, `most` bytes or as much as the system gives. It only takes real memory for what is used.
static bool open_(Place *p, size_t most) {
  // Z3's strings, tables and variables lie at the beginning, and the stack behind them grows down to there.
  for (p->size = most; ; p->size = p->size / 2) {
    p->size = p->size / BEGIN * BEGIN;
    if (p->size < 2 * ROOM) return false;
    if ((p->mem = addresses(p->size, BEGIN))) break;
  }
  z3x_open(p->mem, p->size, ROOM);
  p->top = *word(p, STACK);
  if (p->top - ROOM > BEGIN) stop("no room for the variables");
  *word(p, PLACE) = (uint64_t) p;
  back(p);
  return true;
}

static Place *in(uint64_t c) {
  begins();
  Place *p = (Place *) c;
  if (!p) stop("a call without a context");
  lock(&p->lock);
  if (!p->context) stop("a call with a context that is closed");
  if (p->told != __atomic_load_n(&known, __ATOMIC_ACQUIRE)) catchUp(p);
  // This one came between two calls.
  if (atomic_load(&p->wanted) && atomic_exchange(&p->wanted, 0)) { z3x_interrupt(p->mem, p->size, p->context); back(p); }
  return p;
}
static void out(Place *p) { back(p); unlock(&p->lock); }
/// The Z3 that runs asks whether it has to stop.
int32_t z3x_wanted(uint64_t place) { Place *p = (Place *) place; return atomic_load_explicit(&p->wanted, memory_order_relaxed) && atomic_exchange(&p->wanted, 0); }

/// A text of Z3 only stays until its next call.
static __thread char *text;
static __thread uint64_t length, room;
static uint64_t keep(Place *p, uint64_t at) {
  if (!at) { length = 0; return 0; }
  const char *s = (const char *) p->mem + at;
  uint64_t n = strlen(s);
  if (n + 1 > room) { free(text); text = malloc(room = 2 * n + 64); if (!text) stop("no memory for a text"); }
  memcpy(text, s, n + 1);
  return (length = n) + 1;
}
void z3b_text(char *to, uint64_t n) { if (n && text) memcpy(to, text, n); }

/// This one has no context. It checks the global parameters, says what is wrong with them, and knows their values.
static Place first;
static void begin(void) { begins(); lock(&global); if (!first.mem && !open_(&first, 2 * ROOM)) stop("no memory"); }
void z3b_globalParamSet(const char *name, const char *value) {
  begin();
  uint64_t n = hand(&first, name, strlen(name) + 1), v = hand(&first, value, strlen(value) + 1);
  z3x_global_param_set(first.mem, first.size, n, v);
  back(&first);
  globals = realloc(globals, (known + 1) * sizeof *globals);
  if (!globals) stop("no memory");
  globals[known] = (struct Global) {strdup(name), strdup(value)};
  __atomic_store_n(&known, known + 1, __ATOMIC_RELEASE);
  unlock(&global);
}
/// Bit 40 says that there is a parameter with this name.
uint64_t z3b_globalParamGet(const char *name) {
  begin();
  uint64_t v = z3x_global_param(first.mem, first.size, hand(&first, name, strlen(name) + 1)), r = keep(&first, v);
  back(&first);
  unlock(&global);
  return (v ? 1ull << 40 : 0) | r;
}

uint64_t z3b_mkContextRc(uint64_t config) {
  begins();
  if (config) stop("a context with a configuration is not ported");
  Place *p = calloc(1, sizeof *p);
  if (!p || !open_(p, machine() / 4 * 3)) { free(p); return 0; }
  p->lock = (Lock) UNLOCKED;
  catchUp(p);
  p->context = z3x_mk_context(p->mem, p->size);
  back(p);
  if (!p->context) { leave(p->mem, p->size); free(p); return 0; }
  return (uint64_t) p;
}
/// What `Place` says about it stays, in case that somebody still wants to interrupt it.
void z3b_delContext(uint64_t c) {
  Place *p = in(c);
  z3x_del_context(p->mem, p->size, p->context);
  back(p);
  p->context = 0;
  leave(p->mem, p->size);
  unlock(&p->lock);
}
void z3b_interrupt(uint64_t c) { atomic_store(&((Place *) c)->wanted, 1); }
void z3b_setInternalErrorHandler(uint64_t c) { Place *p = in(c); z3x_set_quiet(p->mem, p->size, p->context); out(p); }

// The others are all alike.
void z3b_incRef(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_inc_ref(p->mem, p->size, p->context, a1); out(p); }
void z3b_decRef(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_dec_ref(p->mem, p->size, p->context, a1); out(p); }
uint64_t z3b_mkParams(uint64_t a0) { Place *p = in(a0); uint64_t r = z3x_mk_params(p->mem, p->size, p->context); out(p); return r; }
void z3b_paramsIncRef(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_params_inc_ref(p->mem, p->size, p->context, a1); out(p); }
void z3b_paramsDecRef(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_params_dec_ref(p->mem, p->size, p->context, a1); out(p); }
void z3b_paramsSetBool(uint64_t a0, uint64_t a1, uint64_t a2, int32_t a3) { Place *p = in(a0); z3x_params_set_bool(p->mem, p->size, p->context, a1, a2, a3 != 0); out(p); }
void z3b_paramsSetUint(uint64_t a0, uint64_t a1, uint64_t a2, int32_t a3) { Place *p = in(a0); z3x_params_set_uint(p->mem, p->size, p->context, a1, a2, (uint32_t) a3); out(p); }
void z3b_paramsSetDouble(uint64_t a0, uint64_t a1, uint64_t a2, double a3) { Place *p = in(a0); z3x_params_set_double(p->mem, p->size, p->context, a1, a2, a3); out(p); }
void z3b_paramsSetSymbol(uint64_t a0, uint64_t a1, uint64_t a2, uint64_t a3) { Place *p = in(a0); z3x_params_set_symbol(p->mem, p->size, p->context, a1, a2, a3); out(p); }
uint64_t z3b_paramsToString(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_params_to_string(p->mem, p->size, p->context, a1)); out(p); return r; }
uint64_t z3b_mkStringSymbol(uint64_t a0, const char *a1) { Place *p = in(a0); uint64_t r = z3x_mk_string_symbol(p->mem, p->size, p->context, hand(p, a1, strlen(a1) + 1)); out(p); return r; }
uint64_t z3b_mkUninterpretedSort(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_mk_uninterpreted_sort(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_mkBoolSort(uint64_t a0) { Place *p = in(a0); uint64_t r = z3x_mk_bool_sort(p->mem, p->size, p->context); out(p); return r; }
uint64_t z3b_mkIntSort(uint64_t a0) { Place *p = in(a0); uint64_t r = z3x_mk_int_sort(p->mem, p->size, p->context); out(p); return r; }
uint64_t z3b_mkArraySort(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_array_sort(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkConst(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_const(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkTrue(uint64_t a0) { Place *p = in(a0); uint64_t r = z3x_mk_true(p->mem, p->size, p->context); out(p); return r; }
uint64_t z3b_mkFalse(uint64_t a0) { Place *p = in(a0); uint64_t r = z3x_mk_false(p->mem, p->size, p->context); out(p); return r; }
uint64_t z3b_mkEq(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_eq(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkDistinct(uint64_t a0, int32_t a1, const uint64_t *a2) { Place *p = in(a0); uint64_t r = z3x_mk_distinct(p->mem, p->size, p->context, (uint32_t) a1, hand(p, a2, (uint32_t) a1 * 8ull)); out(p); return r; }
uint64_t z3b_mkNot(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_mk_not(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_mkIte(uint64_t a0, uint64_t a1, uint64_t a2, uint64_t a3) { Place *p = in(a0); uint64_t r = z3x_mk_ite(p->mem, p->size, p->context, a1, a2, a3); out(p); return r; }
uint64_t z3b_mkImplies(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_implies(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkAnd(uint64_t a0, int32_t a1, const uint64_t *a2) { Place *p = in(a0); uint64_t r = z3x_mk_and(p->mem, p->size, p->context, (uint32_t) a1, hand(p, a2, (uint32_t) a1 * 8ull)); out(p); return r; }
uint64_t z3b_mkOr(uint64_t a0, int32_t a1, const uint64_t *a2) { Place *p = in(a0); uint64_t r = z3x_mk_or(p->mem, p->size, p->context, (uint32_t) a1, hand(p, a2, (uint32_t) a1 * 8ull)); out(p); return r; }
uint64_t z3b_mkAdd(uint64_t a0, int32_t a1, const uint64_t *a2) { Place *p = in(a0); uint64_t r = z3x_mk_add(p->mem, p->size, p->context, (uint32_t) a1, hand(p, a2, (uint32_t) a1 * 8ull)); out(p); return r; }
uint64_t z3b_mkMul(uint64_t a0, int32_t a1, const uint64_t *a2) { Place *p = in(a0); uint64_t r = z3x_mk_mul(p->mem, p->size, p->context, (uint32_t) a1, hand(p, a2, (uint32_t) a1 * 8ull)); out(p); return r; }
uint64_t z3b_mkSub(uint64_t a0, int32_t a1, const uint64_t *a2) { Place *p = in(a0); uint64_t r = z3x_mk_sub(p->mem, p->size, p->context, (uint32_t) a1, hand(p, a2, (uint32_t) a1 * 8ull)); out(p); return r; }
uint64_t z3b_mkUnaryMinus(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_mk_unary_minus(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_mkDiv(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_div(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkMod(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_mod(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkPower(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_power(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkLt(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_lt(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkLe(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_le(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkGt(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_gt(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkGe(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_ge(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkSelect(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_select(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkStore(uint64_t a0, uint64_t a1, uint64_t a2, uint64_t a3) { Place *p = in(a0); uint64_t r = z3x_mk_store(p->mem, p->size, p->context, a1, a2, a3); out(p); return r; }
uint64_t z3b_mkConstArray(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_const_array(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkMap(uint64_t a0, uint64_t a1, int32_t a2, const uint64_t *a3) { Place *p = in(a0); uint64_t r = z3x_mk_map(p->mem, p->size, p->context, a1, (uint32_t) a2, hand(p, a3, (uint32_t) a2 * 8ull)); out(p); return r; }
uint64_t z3b_mkNumeral(uint64_t a0, const char *a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_numeral(p->mem, p->size, p->context, hand(p, a1, strlen(a1) + 1), a2); out(p); return r; }
uint64_t z3b_mkInt(uint64_t a0, int32_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_int(p->mem, p->size, p->context, a1, a2); out(p); return r; }
uint64_t z3b_mkInt64(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); uint64_t r = z3x_mk_int64(p->mem, p->size, p->context, (int64_t) a1, a2); out(p); return r; }
int32_t z3b_getSymbolKind(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = (int32_t) z3x_get_symbol_kind(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_getSymbolInt(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = z3x_get_symbol_int(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_getSymbolString(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_get_symbol_string(p->mem, p->size, p->context, a1)); out(p); return r; }
uint64_t z3b_getSortName(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_get_sort_name(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_getSortId(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = (int32_t) z3x_get_sort_id(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_isEqSort(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); int32_t r = z3x_is_eq_sort(p->mem, p->size, p->context, a1, a2); out(p); return r; }
int32_t z3b_getSortKind(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = (int32_t) z3x_get_sort_kind(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_getArraySortDomain(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_get_array_sort_domain(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_getArraySortRange(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_get_array_sort_range(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_isEqFuncDecl(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); int32_t r = z3x_is_eq_func_decl(p->mem, p->size, p->context, a1, a2); out(p); return r; }
int32_t z3b_getFuncDeclId(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = (int32_t) z3x_get_func_decl_id(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_getDomainSize(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = (int32_t) z3x_get_domain_size(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_getAppDecl(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_get_app_decl(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_getAppNumArgs(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = (int32_t) z3x_get_app_num_args(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_isEqAst(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); int32_t r = z3x_is_eq_ast(p->mem, p->size, p->context, a1, a2); out(p); return r; }
int32_t z3b_getAstId(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = (int32_t) z3x_get_ast_id(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_getAstHash(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = (int32_t) z3x_get_ast_hash(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_getSort(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_get_sort(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_getBoolValue(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = z3x_get_bool_value(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_getAstKind(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = (int32_t) z3x_get_ast_kind(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_isApp(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = z3x_is_app(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_isNumeralAst(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = z3x_is_numeral_ast(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_isAlgebraicNumber(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = z3x_is_algebraic_number(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_getNumeralString(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_get_numeral_string(p->mem, p->size, p->context, a1)); out(p); return r; }
void z3b_modelIncRef(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_model_inc_ref(p->mem, p->size, p->context, a1); out(p); }
void z3b_modelDecRef(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_model_dec_ref(p->mem, p->size, p->context, a1); out(p); }
int32_t z3b_modelEval(uint64_t a0, uint64_t a1, uint64_t a2, int32_t a3, uint64_t *a4) { Place *p = in(a0); uint64_t o = hand(p, a4, 8); int32_t r = z3x_model_eval(p->mem, p->size, p->context, a1, a2, a3 != 0, o); memcpy(a4, p->mem + o, 8); out(p); return r; }
void z3b_setAstPrintMode(uint64_t a0, int32_t a1) { Place *p = in(a0); z3x_set_ast_print_mode(p->mem, p->size, p->context, (uint32_t) a1); out(p); }
uint64_t z3b_astToString(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_ast_to_string(p->mem, p->size, p->context, a1)); out(p); return r; }
uint64_t z3b_sortToString(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_sort_to_string(p->mem, p->size, p->context, a1)); out(p); return r; }
uint64_t z3b_funcDeclToString(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_func_decl_to_string(p->mem, p->size, p->context, a1)); out(p); return r; }
uint64_t z3b_modelToString(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_model_to_string(p->mem, p->size, p->context, a1)); out(p); return r; }
int32_t z3b_getErrorCode(uint64_t a0) { Place *p = in(a0); int32_t r = (int32_t) z3x_get_error_code(p->mem, p->size, p->context); out(p); return r; }
uint64_t z3b_getErrorMsg(uint64_t a0, int32_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_get_error_msg(p->mem, p->size, p->context, (uint32_t) a1)); out(p); return r; }
uint64_t z3b_mkSolver(uint64_t a0) { Place *p = in(a0); uint64_t r = z3x_mk_solver(p->mem, p->size, p->context); out(p); return r; }
uint64_t z3b_mkSolverForLogic(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_mk_solver_for_logic(p->mem, p->size, p->context, a1); out(p); return r; }
void z3b_solverSetParams(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); z3x_solver_set_params(p->mem, p->size, p->context, a1, a2); out(p); }
void z3b_solverIncRef(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_solver_inc_ref(p->mem, p->size, p->context, a1); out(p); }
void z3b_solverDecRef(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_solver_dec_ref(p->mem, p->size, p->context, a1); out(p); }
void z3b_solverPush(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_solver_push(p->mem, p->size, p->context, a1); out(p); }
void z3b_solverPop(uint64_t a0, uint64_t a1, int32_t a2) { Place *p = in(a0); z3x_solver_pop(p->mem, p->size, p->context, a1, (uint32_t) a2); out(p); }
void z3b_solverAssert(uint64_t a0, uint64_t a1, uint64_t a2) { Place *p = in(a0); z3x_solver_assert(p->mem, p->size, p->context, a1, a2); out(p); }
int32_t z3b_solverCheck(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = z3x_solver_check(p->mem, p->size, p->context, a1); out(p); return r; }
int32_t z3b_solverCheckAssumptions(uint64_t a0, uint64_t a1, int32_t a2, const uint64_t *a3) { Place *p = in(a0); int32_t r = z3x_solver_check_assumptions(p->mem, p->size, p->context, a1, (uint32_t) a2, hand(p, a3, (uint32_t) a2 * 8ull)); out(p); return r; }
uint64_t z3b_solverGetModel(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_solver_get_model(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_solverGetStatistics(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = z3x_solver_get_statistics(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_solverToString(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_solver_to_string(p->mem, p->size, p->context, a1)); out(p); return r; }
uint64_t z3b_statsToString(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_stats_to_string(p->mem, p->size, p->context, a1)); out(p); return r; }
void z3b_statsIncRef(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_stats_inc_ref(p->mem, p->size, p->context, a1); out(p); }
void z3b_statsDecRef(uint64_t a0, uint64_t a1) { Place *p = in(a0); z3x_stats_dec_ref(p->mem, p->size, p->context, a1); out(p); }
int32_t z3b_statsSize(uint64_t a0, uint64_t a1) { Place *p = in(a0); int32_t r = (int32_t) z3x_stats_size(p->mem, p->size, p->context, a1); out(p); return r; }
uint64_t z3b_statsGetKey(uint64_t a0, uint64_t a1, int32_t a2) { Place *p = in(a0); uint64_t r = keep(p, z3x_stats_get_key(p->mem, p->size, p->context, a1, (uint32_t) a2)); out(p); return r; }
int32_t z3b_statsIsUint(uint64_t a0, uint64_t a1, int32_t a2) { Place *p = in(a0); int32_t r = z3x_stats_is_uint(p->mem, p->size, p->context, a1, (uint32_t) a2); out(p); return r; }
int32_t z3b_statsIsDouble(uint64_t a0, uint64_t a1, int32_t a2) { Place *p = in(a0); int32_t r = z3x_stats_is_double(p->mem, p->size, p->context, a1, (uint32_t) a2); out(p); return r; }
int32_t z3b_statsGetUintValue(uint64_t a0, uint64_t a1, int32_t a2) { Place *p = in(a0); int32_t r = (int32_t) z3x_stats_get_uint_value(p->mem, p->size, p->context, a1, (uint32_t) a2); out(p); return r; }
double z3b_statsGetDoubleValue(uint64_t a0, uint64_t a1, int32_t a2) { Place *p = in(a0); double r = z3x_stats_get_double_value(p->mem, p->size, p->context, a1, (uint32_t) a2); out(p); return r; }
uint64_t z3b_solverGetReasonUnknown(uint64_t a0, uint64_t a1) { Place *p = in(a0); uint64_t r = keep(p, z3x_solver_get_reason_unknown(p->mem, p->size, p->context, a1)); out(p); return r; }
