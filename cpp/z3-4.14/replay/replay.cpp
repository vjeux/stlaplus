// replay [-m] [-M] [-t] [-a] [-f] [-l MS] LOG: plays back what `Z3_open_log` has written, and prints what comes out: the answer and the statistics of each check, each value that somebody asks a model for, numbers, texts and errors.
//   -m  also the statistics that say how much memory there is and how often some was taken
//   -M  each model as a whole
//   -t  the time of each check, on the error output
//   -a  only the answers, and the statistics when a solver goes. The program then calls nothing that is not in the log until that moment, so this shows whether its own questions change what Z3 does
//   -l  a time limit for each check in milliseconds, set in front of it and taken back behind it, as Apalache does with --timeout-smt
//   -f  writes at once what it has, so that nothing is lost if Z3 crashes
// It prints neither addresses nor times, so two versions of Z3 that do the same print the same.
//
// The way it reads a log follows z3_replayer.cpp of Z3 4.14.1, Copyright (c) 2011 Microsoft Corporation, MIT license, see LICENSE.txt.
#include "api/z3_replayer.h"
#include <chrono>
#include <cstdlib>
#include <cstring>

void register_z3_replayer_cmds(z3_replayer &in);

// ---------------------------------------------------------------- the log

void z3_replayer::blank() {
  while (c == '\n' || c == ' ' || c == '\t') { if (c == '\n') line++; next(); }
}

/// A text or the name of a symbol, up to the character that ends it. A byte that is none of the usual characters stands there as `\` and three digits.
void z3_replayer::readText(int end) {
  if (c != end) throw bad_log{"a text or a symbol was expected"};
  text.clear();
  for (next(); c != end; ) {
    if (c == EOF || c == '\n') throw bad_log{"a text without an end"};
    if (c == '\\') {
      unsigned v = 0;
      next();
      for (int i = 0; i < 3; i++) { if (c < '0' || c > '9') throw bad_log{"a wrong character behind \\"}; v = v * 10 + (c - '0'); if (v > 255) throw bad_log{"a wrong number behind \\"}; next(); }
      text.push_back(static_cast<char>(v));
    }
    else { text.push_back(static_cast<char>(c)); next(); }
  }
  next();
}

uint64_t z3_replayer::number() {
  if (c < '0' || c > '9') throw bad_log{"a number was expected"};
  uint64_t v = 0;
  for (; c >= '0' && c <= '9'; next()) v = 10 * v + (c - '0');
  return v;
}

int64_t z3_replayer::whole() {
  bool minus = c == '-';
  if (minus) next();
  uint64_t v = number();
  return static_cast<int64_t>(minus ? 0 - v : v);
}

size_t z3_replayer::pointer() {
  size_t v = 0;
  unsigned n = 0;
  for (; ; next(), n++) {
    if (c >= '0' && c <= '9') v = v * 16 + (c - '0');
    else if (c >= 'a' && c <= 'f') v = v * 16 + 10 + (c - 'a');
    else if (c >= 'A' && c <= 'F') v = v * 16 + 10 + (c - 'A');
    else if (n != 1 || (c != 'x' && c != 'X')) break;
  }
  if (n == 0) throw bad_log{"an address was expected"};
  return v;
}

const char *z3_replayer::real() {
  text.clear();
  for (; c == '-' || c == '.' || (c >= '0' && c <= '9') || c == 'e' || c == 'E' || c == '+'; next()) text.push_back(static_cast<char>(c));
  if (text.empty()) throw bad_log{"a number was expected"};
  return text.c_str();
}

/// The last `n` arguments become one.
void z3_replayer::array(unsigned n, kind k) {
  size_t all = args.size();
  if (n > all) throw bad_log{"an array has more elements than there are"};
  for (size_t i = all - n; i < all; i++) if (args[i].k != k) throw bad_log{"an array of different things"};
  value v{OBJECT, 0, {0}};
  if (k == UINT64) { std::vector<unsigned> l; for (size_t i = all - n; i < all; i++) l.push_back(static_cast<unsigned>(args[i].u)); v.k = UINT_ARRAY; v.form = static_cast<int>(uints.size()); uints.push_back(l); }
  else if (k == INT64) { std::vector<int> l; for (size_t i = all - n; i < all; i++) l.push_back(static_cast<int>(args[i].i)); v.k = INT_ARRAY; v.form = static_cast<int>(ints.size()); ints.push_back(l); }
  else if (k == SYMBOL) { std::vector<value> l; for (size_t i = all - n; i < all; i++) l.push_back(args[i]); v.k = SYMBOL_ARRAY; v.form = static_cast<int>(symbols.size()); symbols.push_back(l); }
  else { std::vector<void *> l; for (size_t i = all - n; i < all; i++) l.push_back(args[i].o); v.k = OBJECT_ARRAY; v.form = static_cast<int>(objects.size()); objects.push_back(l); }
  args.resize(all - n);
  args.push_back(v);
}

void z3_replayer::reset() {
  result = nullptr;
  missing = false;
  args.clear();
  if (!strings.empty()) strings.clear();
  if (!uints.empty()) uints.clear();
  if (!ints.empty()) ints.clear();
  if (!symbols.empty()) symbols.clear();
  if (!made.empty()) made.clear();
  if (!objects.empty()) objects.clear();
}

const z3_replayer::value &z3_replayer::arg(unsigned pos, kind k) const {
  if (pos >= args.size()) throw bad_log{"a call has too few arguments"};
  if (args[pos].k != k) throw bad_log{"a call has an argument of another kind"};
  return args[pos];
}

/// Symbols belong to the library, which knows each name once. Every function that takes one has the context in front.
Z3_symbol z3_replayer::symbol(const value &v) const {
  if (v.form == 0) return nullptr;
  Z3_context x = static_cast<Z3_context>(get_obj(0));
  return v.form == 1 ? Z3_mk_string_symbol(x, v.s) : Z3_mk_int_symbol(x, static_cast<int>(v.u));
}

Z3_symbol *z3_replayer::get_symbol_array(unsigned pos) {
  std::vector<Z3_symbol> l;
  for (const value &v : symbols[arg(pos, SYMBOL_ARRAY).form]) l.push_back(symbol(v));
  made.push_back(l);
  return made.back().data();
}

void z3_replayer::instead(const char *name, z3_replayer_cmd f) {
  for (size_t i = 0; i < names.size(); i++) if (names[i] == name) { commands[i] = f; return; }
  throw bad_log{std::string("no function with the name ") + name};
}

void z3_replayer::call(unsigned id) {
  if (id >= commands.size() || !commands[id]) throw bad_log{"a call of a function that does not exist"};
  if (!args.empty() && args[0].k == OBJECT && dead.count(args[0].o)) { skipped++; return; }
  if (missing) { skipped++; result = nullptr; return; }
  calls++;
  commands[id](*this);
}

bool z3_replayer::parse() {
  for (; ; ) {
    blank();
    int what = c;
    if (what == EOF) return !open;
    next();
    blank();
    value v{OBJECT, 0, {0}};
    switch (what) {
    case 'V': readText('"'); break;
    case 'R': reset(); open = true; break;
    case 'P': {
      size_t p = pointer();
      v.o = nullptr;
      if (p) { auto f = heap.find(p); if (f == heap.end()) throw bad_log{"an object that nobody has made"}; v.o = f->second; missing |= !v.o; }
      args.push_back(v);
      break;
    }
    case 'S': readText('"'); strings.push_back(text); v.k = STRING; v.s = strings.back().c_str(); args.push_back(v); break;
    case 'N': v.k = SYMBOL; v.s = nullptr; args.push_back(v); break;
    case '$': readText('|'); strings.push_back(text); v.k = SYMBOL; v.form = 1; v.s = strings.back().c_str(); args.push_back(v); break;
    case '#': v.k = SYMBOL; v.form = 2; v.u = number(); args.push_back(v); break;
    case 'I': v.k = INT64; v.i = whole(); args.push_back(v); break;
    case 'U': v.k = UINT64; v.u = number(); args.push_back(v); break;
    case 'F': v.k = FLOAT; v.f = static_cast<float>(atof(real())); args.push_back(v); break;
    case 'D': v.k = DOUBLE; v.d = atof(real()); args.push_back(v); break;
    case 'p': array(static_cast<unsigned>(number()), OBJECT); break;
    case 's': array(static_cast<unsigned>(number()), SYMBOL); break;
    case 'u': array(static_cast<unsigned>(number()), UINT64); break;
    case 'i': array(static_cast<unsigned>(number()), INT64); break;
    case 'C': call(static_cast<unsigned>(number())); open = false; break;
    case '=': heap[pointer()] = result; break;
    case '*': { size_t p = pointer(); blank(); heap[p] = get_obj(static_cast<unsigned>(number())); break; }
    case '@': {
      size_t p = pointer();
      blank();
      void **l = get_obj_array(static_cast<unsigned>(number()));
      blank();
      heap[p] = l[number()];
      break;
    }
    case 'M': readText('"'); printf("message: %s\n", text.c_str()); break;
    default: throw bad_log{"a line that begins with something unknown"};
    }
  }
}

// ---------------------------------------------------------------- what is printed

static bool withMemory, withModels, withTimes, onlyAnswers, atOnce;
static void written() { if (atOnce) fflush(stdout); }
static std::unordered_set<void *> asked;
static unsigned checksDone, valuesAsked, answersSeen[3];
static double searchedFor;
static unsigned checkLimit;

static double now() { return std::chrono::duration<double>(std::chrono::steady_clock::now().time_since_epoch()).count(); }

/// What depends on the machine, or on how the memory is managed.
static bool other(const char *key) { return !strcmp(key, "time") || (!withMemory && (!strcmp(key, "memory") || !strcmp(key, "max memory") || !strcmp(key, "num allocs"))); }

static void statistics(Z3_context c, Z3_solver s) {
  Z3_stats x = Z3_solver_get_statistics(c, s);
  Z3_stats_inc_ref(c, x);
  unsigned n = Z3_stats_size(c, x);
  for (unsigned i = 0; i < n; i++) {
    const char *key = Z3_stats_get_key(c, x, i);
    if (other(key)) continue;
    if (Z3_stats_is_uint(c, x, i)) printf("  %s %u\n", key, Z3_stats_get_uint_value(c, x, i));
    else printf("  %s %.17g\n", key, Z3_stats_get_double_value(c, x, i));
  }
  Z3_stats_dec_ref(c, x);
}

static void answer(Z3_context c, Z3_solver s, Z3_lbool r, double began) {
  double t = now() - began;
  searchedFor += t;
  checksDone++;
  answersSeen[r + 1]++;
  asked.insert(s);
  printf("check %u: %s\n", checksDone, r == Z3_L_TRUE ? "sat" : r == Z3_L_FALSE ? "unsat" : "unknown");
  if (withTimes) fprintf(stderr, "check %u: %.3f s\n", checksDone, t);
  if (onlyAnswers) { written(); return; }
  if (r == Z3_L_UNDEF) printf("  because: %s\n", Z3_solver_get_reason_unknown(c, s));
  statistics(c, s);
  written();
}

static void setLimit(Z3_context c, Z3_solver s, unsigned ms) {
  Z3_params p = Z3_mk_params(c);
  Z3_params_inc_ref(c, p);
  Z3_params_set_uint(c, p, Z3_mk_string_symbol(c, "timeout"), ms);
  Z3_solver_set_params(c, s, p);
  Z3_params_dec_ref(c, p);
}

static Z3_context context(z3_replayer &in) { return static_cast<Z3_context>(in.get_obj(0)); }

static void check(z3_replayer &in) {
  Z3_context c = context(in);
  Z3_solver s = static_cast<Z3_solver>(in.get_obj(1));
  if (checkLimit) setLimit(c, s, checkLimit);
  double t = now();
  Z3_lbool r = Z3_solver_check(c, s);
  answer(c, s, r, t);
  if (checkLimit) setLimit(c, s, 2147483647);
}

static void checkAssumptions(z3_replayer &in) {
  Z3_context c = context(in);
  Z3_solver s = static_cast<Z3_solver>(in.get_obj(1));
  double t = now();
  Z3_lbool r = Z3_solver_check_assumptions(c, s, in.get_uint(2), reinterpret_cast<Z3_ast *>(in.get_obj_array(3)));
  answer(c, s, r, t);
}

static void model(z3_replayer &in) {
  Z3_context c = context(in);
  Z3_model m = Z3_solver_get_model(c, static_cast<Z3_solver>(in.get_obj(1)));
  in.store_result(m);
  if (withModels && m) { Z3_model_inc_ref(c, m); printf("model %u:\n%s", checksDone, Z3_model_to_string(c, m)); }
}

static void eval(z3_replayer &in) {
  Z3_context c = context(in);
  Z3_ast *to = reinterpret_cast<Z3_ast *>(in.get_obj_addr(4));
  bool ok = Z3_model_eval(c, static_cast<Z3_model>(in.get_obj(1)), static_cast<Z3_ast>(in.get_obj(2)), in.get_bool(3), to);
  valuesAsked++;
  if (!onlyAnswers) printf("value %u: %s\n", valuesAsked, ok ? Z3_ast_to_string(c, *to) : "none");
}

static void numeral(z3_replayer &in) { printf("number: %s\n", Z3_get_numeral_string(context(in), static_cast<Z3_ast>(in.get_obj(1)))); }
static void truth(z3_replayer &in) { printf("truth: %d\n", static_cast<int>(Z3_get_bool_value(context(in), static_cast<Z3_ast>(in.get_obj(1))))); }
static void astText(z3_replayer &in) { printf("text: %s\n", Z3_ast_to_string(context(in), static_cast<Z3_ast>(in.get_obj(1)))); }
static void solverText(z3_replayer &in) { printf("solver: %s\n", Z3_solver_to_string(context(in), static_cast<Z3_solver>(in.get_obj(1)))); }
static void paramsText(z3_replayer &in) { printf("parameters: %s\n", Z3_params_to_string(context(in), static_cast<Z3_params>(in.get_obj(1)))); }
static void parameter(z3_replayer &in) { const char *name = in.get_str(0); Z3_string *to = in.get_str_addr(1); bool ok = Z3_global_param_get(name, to); printf("parameter %s: %s\n", name, ok ? *to : "none"); }
static void error(z3_replayer &in) { Z3_error_code e = Z3_get_error_code(context(in)); if (e != Z3_OK) printf("error %d: %s\n", static_cast<int>(e), Z3_get_error_msg(context(in), e)); }
/// The solver is still there: what it has done in all.
static void solverEnd(z3_replayer &in) { Z3_context c = context(in); Z3_solver s = static_cast<Z3_solver>(in.get_obj(1)); if (asked.erase(s)) { printf("the end of a solver\n"); statistics(c, s); written(); } Z3_solver_dec_ref(c, s); }
static void end(z3_replayer &in) { Z3_context c = context(in); Z3_del_context(c); in.gone(c); }

int main(int argc, char **argv) {
  const char *file = nullptr;
  for (int i = 1; i < argc; i++)
    if (!strcmp(argv[i], "-m")) withMemory = true;
    else if (!strcmp(argv[i], "-M")) withModels = true;
    else if (!strcmp(argv[i], "-t")) withTimes = true;
    else if (!strcmp(argv[i], "-a")) onlyAnswers = true;
    else if (!strcmp(argv[i], "-f")) atOnce = true;
    else if (!strcmp(argv[i], "-l") && i + 1 < argc) checkLimit = static_cast<unsigned>(atoi(argv[++i]));
    else file = argv[i];
  FILE *f = file ? fopen(file, "r") : nullptr;
  if (!f) { fprintf(stderr, "usage: replay [-m] [-M] [-t] [-a] [-f] [-l MS] LOG\n"); return 2; }
  z3_replayer in(f);
  int code = 0;
  double began = now();
  try {
    register_z3_replayer_cmds(in);
    in.instead("Z3_solver_check", check);
    in.instead("Z3_solver_check_assumptions", checkAssumptions);
    in.instead("Z3_solver_get_model", model);
    in.instead("Z3_model_eval", eval);
    in.instead("Z3_get_numeral_string", numeral);
    in.instead("Z3_get_bool_value", truth);
    in.instead("Z3_ast_to_string", astText);
    in.instead("Z3_solver_to_string", solverText);
    in.instead("Z3_params_to_string", paramsText);
    in.instead("Z3_global_param_get", parameter);
    in.instead("Z3_get_error_code", error);
    in.instead("Z3_solver_dec_ref", solverEnd);
    in.instead("Z3_del_context", end);
    if (!in.parse()) printf("the log ends in the middle of a call\n");
  }
  catch (bad_log &e) { printf("line %zu of the log: %s\n", in.get_line(), e.what.c_str()); code = 1; }
  printf("%zu calls, %zu of them skipped; %u checks: %u sat, %u unsat, %u unknown; %u values\n", in.calls + in.skipped, in.skipped, checksDone, answersSeen[2], answersSeen[0], answersSeen[1], valuesAsked);
  if (withTimes) fprintf(stderr, "%.3f s in all, %.3f s of it checks\n", now() - began, searchedFor);
  return code;
}
