// Checks that nothing got lost on the way from C++ to Blood.
//
//   audit NAMES BLOOD-DIRECTORY SOURCE-DIRECTORY FILE.bc...
//
// Each FILE.bc is what Clang makes of an original source file without optimization, with the same options and headers as
// for the translator (clang++ -O0 -gline-tables-only -fno-builtin-memcpy ... -emit-llvm -c, and `__builtin_memmove` and the like
// defined as `stla_memmove`, so that Clang does not make instructions of them). So it says independently of the translator which functions a function
// calls, how often it throws, how many handlers it has, and which texts it uses. NAMES is the file `names.txt` that the
// translator writes: the C++ name of each function and its name in Blood. The same things are then counted in the Blood
// code, and every call, throw, handler or text that is there less often than in Clang's code is printed.
//
// With -flto -fvisibility=hidden -fwhole-program-vtables Clang also writes down for each virtual call which class the
// object belongs to, and for each table of virtual functions which classes it is for. Then a third thing is checked: whether
// each `dynamic_cast`, `typeid`, `throw`, handler and virtual call asks for the class that it asks for in C++. In Blood a class is a
// number there. What a number means is not taken from the translator, but from the places where the numbers stand. The
// program ends with 1 when one of them asks for another class, or when a class has two numbers.
//
//   clang++ -std=c++20 -O1 audit.cpp $(llvm-config --cxxflags --ldflags --libs core irreader support demangle) -o audit

#include "llvm/Demangle/Demangle.h"
#include "llvm/IR/Constants.h"
#include "llvm/IR/DebugInfoMetadata.h"
#include "llvm/IR/InstIterator.h"
#include "llvm/IR/Instructions.h"
#include "llvm/IR/LLVMContext.h"
#include "llvm/IR/Module.h"
#include "llvm/IR/Operator.h"
#include "llvm/IRReader/IRReader.h"
#include "llvm/Support/SourceMgr.h"
#include <filesystem>
#include <fstream>
#include <functional>
#include <iostream>
#include <map>
#include <regex>
#include <set>
#include <sstream>
#include <string>
#include <unordered_map>
#include <unordered_set>
#include <vector>
using std::string;

/// What one function does.
struct Does {
  std::map<string, int> calls;       // by the name of the function that is called
  // The same for calls that only an exception on its way out comes to, with the functions that this exception can come from.
  std::map<string, std::pair<int, std::set<string>>> unwinding;
  std::map<string, int> texts;
  std::map<string, std::set<string>> textsLate;
  int indirect = 0, throws = 0, handlers = 0, calls_total = 0;
  std::vector<std::set<string>> caught;     // for each handler: the calls out of which its exceptions can come
  std::vector<std::set<string>> lateThrows, lateIndirect;     // the same for what stands in handlers
  std::map<int, std::set<string>> late;     // the late blocks that calls in other late blocks refer to
  bool dispatchFails = false;               // whether an exception can come out of a call through a pointer or table
  bool seen = false, fails = false;
  bool ends = false;                        // whether it calls something that never returns, except for `throw`
  // Which classes it asks for: `c` for dynamic_cast, `h` for a handler, `i` for typeid, `t` for throw. In Blood the class is a number.
  struct Ask { char kind; string what; int slot; bool late; std::set<string> from; };
  std::vector<Ask> asks, methods;           // methods: virtual calls, the class of the method and its place in the table
  std::vector<std::pair<string, int>> made; // the tables that it puts into objects
  std::vector<std::pair<string, int>> dispatchers;
  // Global variables, and functions that are used as a value: how often, without what only an exception comes to. `idle`: how often only as an
  // argument of a function that may change nothing.
  struct Use { int sure = 0; std::vector<std::set<string>> late; std::map<string, int> argument; };
  std::map<string, Use> uses;
};

/// An assignment that does nothing but copy all parts of an object, one after the other, as the one of `std::pair`. The port copies the bytes at once.
bool copiesParts(const llvm::Function &F, int depth = 0) {
  if (F.isDeclaration() || F.size() != 1 || depth > 8 || !F.getName().contains("aS")) return false;
  for (auto &I : F.getEntryBlock()) {
    if (llvm::isa<llvm::AllocaInst>(I) || llvm::isa<llvm::LoadInst>(I) || llvm::isa<llvm::StoreInst>(I) || llvm::isa<llvm::GetElementPtrInst>(I) || llvm::isa<llvm::ReturnInst>(I)) continue;
    if (llvm::isa<llvm::TruncInst>(I) || llvm::isa<llvm::ZExtInst>(I) || llvm::isa<llvm::ICmpInst>(I)) continue;      // a `bool` is one bit in a variable and a byte in memory
    auto *C = llvm::dyn_cast<llvm::CallBase>(&I);
    auto *G = C ? C->getCalledFunction() : nullptr;
    if (!G || !(G->getName().starts_with("llvm.memcpy") || G->getName().starts_with("llvm.dbg") || G->getName().starts_with("llvm.threadlocal") || copiesParts(*G, depth + 1))) return false;
  }
  return true;
}

/// The tables of virtual functions as Clang writes them.
struct Tables {
  /// The first value of a global variable: bytes, and the places with an address in them. `k`: v a variable, f a function, s a text, t a table.
  struct Place { uint64_t at; char k; string what; int64_t add; };
  struct First { std::vector<uint8_t> bytes, open; std::vector<Place> places; };
  std::map<string, First> first;
  struct Base { string type; long at; bool usable; };
  std::map<string, std::vector<Base>> bases;                // from `_ZTI...`: the direct base classes
  struct Point { string table; uint64_t at; };
  std::map<string, std::vector<string>> entries;            // numbers, types (`_ZTI...`) and functions, with what a small function adds to `this`
  std::map<string, std::vector<Point>> of;                  // for each class: at which places of which tables its functions begin
};
/// `_ZThn40_N1A1fEv` is a small function that subtracts 40 from `this` and calls `_ZN1A1fEv`; `_ZTc` also changes the result.
static string withoutThunk(const string &s, string &adjust) {
  if (s.compare(0, 4, "_ZTh") != 0 && s.compare(0, 4, "_ZTc") != 0) return s;
  size_t i = s[3] == 'c' ? 4 : 3;
  for (int k = s[3] == 'c' ? 2 : 1; k; k--) { size_t e = s.find('_', i); string n = s.substr(i + 1, e - i - 1); if (n[0] == 'n') n[0] = '-'; adjust += (adjust.empty() ? "" : " ") + n; i = e + 1; }
  return "_Z" + s.substr(i);
}

/// Clang has several copies of a constructor and of a destructor, which do the same when there are no virtual base classes.
static string canonical(string s) {
  for (const char *p : {"C2E", "C2I", "D2E", "CI2"}) for (size_t i = s.find(p); i != string::npos; i = s.find(p, i + 1)) s[p[1] == 'I' ? i + 2 : i + 1] = '1';
  return s;
}
/// What the runtime has for functions that the compiler calls by itself.
static const std::map<string, std::vector<const char *>> own = {
  {"_Znwm", {"c.malloc"}}, {"_Znam", {"c.malloc"}}, {"_ZdlPv", {"c.free"}}, {"_ZdlPvm", {"c.free"}}, {"_ZdaPv", {"c.free"}}, {"_ZdaPvm", {"c.free"}},
  {"__cxa_allocate_exception", {"rt.exception"}}, {"__cxa_atexit", {"rt.atexit"}}, {"__cxa_pure_virtual", {"rt.bad_call"}}, {"__dynamic_cast", {"rt.dyn_top", "rt.dyn_cast", "rt.dyn_ref"}}, {"__cxa_bad_cast", {"rt.dyn_ref"}},
  {"_Z26notify_assertion_violationPKciS0_", {"rt.notify_assertion_violation"}}, {"_Z18invoke_exit_actionj", {"rt.invoke_exit_action"}},
  {"stla_memmove", {"c.memmove"}}, {"stla_memcpy", {"c.memmove", "c.memcpy"}}, {"memcpy", {"c.memmove"}}, {"stla_memset", {"c.memset"}}, {"stla_memcmp", {"c.memcmp"}}, {"stla_strlen", {"c.strlen"}},
  {"llvm.ctlz.i32", {"rt.clz32"}}, {"llvm.ctlz.i64", {"rt.clz64"}}, {"llvm.cttz.i32", {"rt.ctz32"}}, {"llvm.cttz.i64", {"rt.ctz64"}}, {"llvm.ctpop.i32", {"rt.popcount32"}}, {"llvm.ctpop.i64", {"rt.popcount64"}},
  {"llvm.fabs.f64", {"c.fabs"}}, {"llvm.bswap.i32", {"rt.bswap32"}}, {"llvm.bswap.i64", {"rt.bswap64"}},
  {"_ZSt19uncaught_exceptionsv", {"rt.uncaught"}}, {"_ZSt9terminatev", {"rt.terminate_now"}},
};
/// Without a counterpart: they belong to how Clang does exceptions and static variables.
static const std::set<string> none = {"__clang_call_terminate", "__cxa_end_catch", "__cxa_free_exception", "__cxa_guard_acquire", "__cxa_guard_release", "__cxa_guard_abort", "__cxa_get_exception_ptr",
  "__cxa_bad_typeid"};     // `typeid(*p)` for a null pointer: the port stops there
static bool isDestructor(const string &s) { return s.find("D1Ev") != string::npos || s.find("D0Ev") != string::npos; }

/// Clang numbers the lambdas of a file in the order in which it comes to them, and the translator in another one. So in
/// the names of functions the line of the lambda stands instead of its number.
using Lines = std::unordered_map<string, int>;
/// A lambda in a name, with the function around it: `N3nla4core5checkEj$_6` for `_ZZN3nla4core5checkEjENK3$_6clEv`.
static string lambdaAt(const string &s, size_t i) {
  size_t e = i > 0 && isdigit((unsigned char)s[i - 1]) ? i - 1 : i;
  if (e >= 3 && s.compare(e - 3, 3, "ENK") == 0) e -= 3; else if (e >= 1 && s[e - 1] == 'E') e--;
  size_t n = i + 2;
  while (n < s.size() && isdigit((unsigned char)s[n])) n++;
  size_t z = e ? s.rfind('Z', e - 1) : string::npos;
  z = z == string::npos ? 0 : z + 1;
  return s.substr(z, e - z) + s.substr(i, n - i);
}
/// Where the types in the name of the function around a lambda are shortened to `S3_`, its line is not found by that name.
/// The number `$_6` alone has to do then, if only one function of the file has a lambda with this number.
static void remember(Lines &lines, const string &lambda, int line) {
  lines[lambda] = line;
  auto n = lines.try_emplace(lambda.substr(lambda.find("$_")), line);
  if (n.first->second != line) n.first->second = 0;
}
/// Puts such lambdas in the order of their lines if all of them are known, else in the order of their numbers.
template <class T, class F> static void sortLambdas(std::vector<T> &v, const Lines &lines, F name) {
  auto number = [&](const T &t) { string s = name(t); return std::atoi(s.c_str() + s.find("$_") + 2); };
  auto line = [&](const T &t) { auto l = lines.find("$_" + std::to_string(number(t))); return l == lines.end() ? 0 : l->second; };
  bool all = std::all_of(v.begin(), v.end(), [&](const T &t) { return line(t) != 0; });
  std::sort(v.begin(), v.end(), [&](const T &a, const T &b) { return all && line(a) != line(b) ? line(a) < line(b) : number(a) < number(b); });
}
static string plain(const string &s, const Lines &lines) {
  size_t bar = s.find('|');
  string r;
  for (size_t i = bar == string::npos ? 0 : bar + 1; i < s.size(); i++) {
    r += s[i];
    if (s[i] != '_' || !i || s[i - 1] != '$') continue;
    if (r.size() > 2 && isdigit((unsigned char)r[r.size() - 3])) r.erase(r.size() - 3, 1);      // the length of the name, `4$_10`
    auto l = lines.find(lambdaAt(s, i - 1));
    while (i + 1 < s.size() && isdigit((unsigned char)s[i + 1])) i++;
    r += l == lines.end() ? "?" : std::to_string(l->second);
  }
  return r;
}
/// The lambda whose own function this is, or nothing.
static string lambdaOf(const string &s) {
  for (size_t i = s.find("$_"); i != string::npos; i = s.find("$_", i + 1)) {
    size_t e = i + 2;
    while (e < s.size() && isdigit((unsigned char)s[e])) e++;
    if (s.compare(e, 2, "cl") == 0 && s.find("ENK", e) == string::npos) return lambdaAt(s, i);
  }
  return "";
}

static const llvm::Function *target(const llvm::Value *v) {
  v = v->stripPointerCastsAndAliases();
  return llvm::dyn_cast<llvm::Function>(v);
}

static void texts(const llvm::Value *v, std::map<string, int> &out) {
  auto *g = llvm::dyn_cast<llvm::GlobalVariable>(v->stripPointerCasts());
  if (!g || !g->hasInitializer() || !g->isConstant() || !g->getName().starts_with(".str")) return;
  auto *d = llvm::dyn_cast<llvm::ConstantDataArray>(g->getInitializer());
  if (d && d->isString()) out[d->getAsString().str()]++;
}

/// The arguments of a call in Blood's code; `i` is where its `(` stands.
static std::vector<string> arguments(const string &t, size_t i) {
  std::vector<string> r(1);
  int depth = 0;
  for (; i < t.size(); i++) {
    if (t[i] == '"') { size_t e = i + 1; while (e < t.size() && t[e] != '"') e += t[e] == '\\' ? 2 : 1; r.back() += t.substr(i, e - i + 1); i = e; continue; }
    if (t[i] == '(' || t[i] == '{' || t[i] == '[') { if (depth++) r.back() += t[i]; continue; }
    if (t[i] == ')' || t[i] == '}' || t[i] == ']') { if (!--depth) break; r.back() += t[i]; continue; }
    if (t[i] == ',' && depth == 1) { r.emplace_back(); while (i + 1 < t.size() && t[i + 1] == ' ') i++; continue; }
    r.back() += t[i];
  }
  return r;
}

/// The tables in Blood, which are lists of numbers, and the functions that look a number up and call what it stands for.
struct Numbers {
  std::map<string, uint64_t> address;                        // T_...
  std::map<uint64_t, std::vector<long>> tables;
  struct Look { long slot = -1; std::map<long, std::pair<string, string>> calls; };      // number -> function, and what is added to `this` and to the result
  std::map<string, Look> looks;
  std::map<string, long> functions;                          // F_...
  std::vector<uint8_t> memory;                               // what the memory begins with
  std::map<long, std::map<long, long>> parts;                // class that is asked for -> class of the object -> where the part is
  uint64_t word(uint64_t at) const { uint64_t r = 0; for (int i = 7; i >= 0; i--) r = r << 8 | (at + i < memory.size() ? memory[at + i] : 0); return r; }
  void read(const string &statics, const string &dispatch) {
    string l;
    std::map<string, string> images;
    for (std::ifstream in(statics); std::getline(in, l);) {
      if (l.compare(0, 12, "pub const T_") == 0) { size_t c = l.find(':'); address[l.substr(10, c - 10)] = std::strtoull(l.c_str() + l.find('=') + 1, nullptr, 10); continue; }
      if (l.compare(0, 12, "pub const F_") == 0) { size_t c = l.find(':'); functions[l.substr(12, c - 12)] = std::strtol(l.c_str() + l.find('=') + 1, nullptr, 10); continue; }
      if (l.compare(0, 18, "pub const rt.IMAGE") == 0) {
        string &b = images[l.substr(10, l.find(':') - 10)];
        for (size_t i = l.find("b\"") + 2; i < l.size() && l[i] != '"'; i++) {
          if (l[i] != '\\') { b += l[i]; continue; }
          const char c = l[++i];
          if (c == 'x') { b += char(std::stoi(l.substr(i + 1, 2), nullptr, 16)); i += 2; } else b += c == 'n' ? '\n' : c == 't' ? '\t' : c == 'r' ? '\r' : c;
        }
        continue;
      }
      if (size_t p = l.find("mem.put("); p != string::npos) {
        const uint64_t at = std::strtoull(l.c_str() + p + 8, nullptr, 10);
        const string &b = images[l.substr(l.find(", ", p) + 2, l.rfind(')') - l.find(", ", p) - 2)];
        if (memory.size() < at + b.size()) memory.resize(at + b.size());
        std::copy(b.begin(), b.end(), memory.begin() + long(at));
        continue;
      }
      if (l.compare(0, 19, "pub const rt.TABLES") != 0) continue;
      size_t i = l.find('"') + 1;
      while (i < l.size() && l[i] != '"') {
        size_t e = l.find("\\n", i);
        std::istringstream w(l.substr(i, e - i));
        uint64_t at; long n;
        w >> at;
        while (w >> n) tables[at].push_back(n);
        i = e + 2;
      }
    }
    Look *k = nullptr;
    const std::regex one(R"( *([0-9]+) => (?:\{ let r = )?([\w.]+)\((.*))"), minus(R"(^a[0-9]+ ([-+]) ([0-9]+)$)"), result(R"(else \{ r \+ ([0-9]+) \})");
    bool inParts = false;
    for (std::ifstream in(dispatch); std::getline(in, l);) {
      if (l.compare(0, 24, "pub fn rt.class_part(fro") == 0) { inParts = true; continue; }
      if (inParts) {
        if (l == "}") { inParts = false; continue; }
        size_t a = l.find(" => match from_ { ");
        if (a == string::npos) continue;
        auto &to = parts[std::atol(l.c_str())];
        std::istringstream w(l.substr(a + 18));
        std::vector<long> from;
        for (string x; w >> x && x != "_";) if (x == "=>") { w >> x; for (long f : from) to[f] = std::atol(x.c_str()); from.clear(); } else if (x != "|") from.push_back(std::atol(x.c_str()));
        continue;
      }
      if (size_t f = l.find("pub fn "); f != string::npos) { k = &looks[l.substr(f + 7, l.find('(', f + 7) - f - 7)]; continue; }
      if (!k) continue;
      if (size_t m = l.find("match mem.u64(mem.u64("); m != string::npos) { k->slot = std::atol(l.c_str() + l.find("), ", m) + 3) / 8; continue; }
      std::smatch m;
      if (!std::regex_search(l, m, one, std::regex_constants::match_continuous)) continue;
      string add, back;
      std::smatch x;
      for (auto &a : arguments(l, size_t(m.position(3)) - 1)) if (std::regex_match(a, x, minus)) { add = (x[1] == "-" ? "-" : "") + x[2].str(); break; }
      if (std::regex_search(l, x, result)) back = (add.empty() ? "0 " : " ") + x[1].str();
      k->calls[std::stol(m[1])] = {m[2], add + back};
    }
  }
};

int main(int argc, char **argv) {
  if (argc < 5) { std::cerr << "audit NAMES BLOOD-DIRECTORY SOURCE-DIRECTORY FILE.bc...\n"; return 2; }
  string root = string(argv[3]) + "/";
  // ---- names
  std::unordered_map<string, string> bloodName, kind;     // by C++ name
  std::unordered_map<string, std::vector<string>> keysOf; // by the part after the file name, for functions of one file only
  std::unordered_map<string, string> key;                 // by Blood name
  std::unordered_map<string, string> textOf;              // of a constant S_...
  std::unordered_map<string, string> inits;               // initializers of variables, and the source file that has them
  std::unordered_map<string, string> variables, variable; // of global variables: C++ name by Blood name, and the other way round
  std::unordered_map<string, string> headerVariable;      // of a variable that a header defines for each file and that never changes
  // Clang numbers lambdas in the order in which it comes to them, and so does the translator, but these are not the same.
  // So they are known by file and line, and by their name without the number.
  std::unordered_map<string, std::vector<string>> lambdas;
  std::unordered_map<string, Lines> linesOf;
  std::vector<string> numbered;
  {
    std::ifstream in(argv[1]);
    string l;
    while (std::getline(in, l)) {
      size_t a = l.find('\t'), b = l.find('\t', a + 1);
      size_t c = l.find('\t', b + 1);
      string k = canonical(l.substr(0, a)), n = l.substr(a + 1, b - a - 1), w = l.substr(b + 1, c == string::npos ? c : c - b - 1), at = c == string::npos ? "" : l.substr(c + 1);
      if (w == "text") {
        string t;
        for (size_t i = 0; i + 1 < k.size(); i += 2) t += char(std::stoi(k.substr(i, 2), nullptr, 16));
        textOf[n] = t;
        continue;
      }
      if (w == "init") { inits[n] = at; key[n] = k; continue; }
      if (w == "variable") { variables[n] = k; variable[k] = n; if (k[0] == '@') headerVariable[k.substr(k.find('|') + 1)] = k; continue; }
      // Destructors that share a function of their own belong to the function whose variables they destroy.
      if (size_t p = k.find("$cleanup"); p != string::npos) { key[n] = k.substr(0, p); continue; }
      if (k.find("$_") != string::npos) {
        // The lines come after the names, so this waits.
        numbered.push_back(k);
        if (string n = lambdaOf(k); !n.empty()) remember(linesOf[k.substr(0, k.find('|'))], n, std::atoi(at.c_str() + at.rfind(':') + 1));
      }
      bloodName[k] = n, kind[k] = w, key[n] = k;
      size_t bar = k.find('|');
      if (bar != string::npos) keysOf[k.substr(bar + 1)].push_back(k);
    }
    for (auto &k : numbered) lambdas[k.substr(0, k.find('|') + 1) + plain(k, linesOf[k.substr(0, k.find('|'))])].push_back(k);
    for (auto &p : lambdas) if (p.first.find('?') != string::npos) sortLambdas(p.second, linesOf[p.first.substr(0, p.first.find('|'))], [](const string &k) { return k; });
  }
  // ---- Clang's code
  Tables theirs;
  std::set<string> constant;                // variables that never change; Clang often takes only their value
  std::set<string> lists;                   // arrays; Clang names one several times for one loop over it
  std::unordered_map<string, Does> cxx;
  std::set<string> wholes;                    // assignments that only copy all parts
  std::unordered_map<string, std::set<string>> filesOf;
  std::map<string, int> instructions;      // what Clang has instructions of its own for
  std::set<string> shared;
  std::unordered_map<const llvm::Function *, string> known;
  auto keyOf = [&](const llvm::Function *f, const string &tu) {
    string n = canonical(f->getName().str());
    if (n.find("$_") != string::npos) if (auto l = known.find(f); l != known.end()) return l->second;
    // Two functions of one file with the same mangled name get a number from Clang: `.1`.
    if (size_t dot = n.find('.'); dot != string::npos && n.compare(0, 2, "_Z") == 0) n.erase(dot);
    if (bloodName.count(n)) return n;
    if (bloodName.count(tu + "|" + n)) return tu + "|" + n;
    auto it = keysOf.find(n);
    if (it != keysOf.end()) for (auto &k : it->second) if (k[0] == '@') return k;
    return f->hasLocalLinkage() ? tu + "|" + n : n;
  };
  for (int i = 4; i < argc; i++) {
    llvm::LLVMContext C;
    llvm::SMDiagnostic e;
    auto M = llvm::parseIRFile(argv[i], e, C);
    if (!M) { std::cerr << "cannot read " << argv[i] << "\n"; return 2; }
    string tu = std::filesystem::path(argv[i]).filename().string();
    tu.resize(tu.size() - 3);
    for (char &c : tu) if (c == '!') c = '/';
    known.clear();
    std::unordered_map<const llvm::Metadata *, int> unnamed;
    auto ofFile = [&](const llvm::GlobalValue *g) { return (g->hasLocalLinkage() ? tu + "|" : "") + g->getName().str(); };
    /// A class in the notes about types: its name, or for a class that only this file knows a number.
    auto classOf = [&](const llvm::Metadata *m) {
      if (auto *s = llvm::dyn_cast<llvm::MDString>(m)) return s->getString().str();
      return tu + "#" + std::to_string(unnamed.try_emplace(m, unnamed.size()).first->second);
    };
    auto typeOf = [&](const llvm::Value *v) { auto *g = llvm::dyn_cast<llvm::GlobalVariable>(v->stripPointerCasts()); return g && g->getName().starts_with("_ZTI") ? ofFile(g) : string(); };
    Lines lines;
    for (auto &F : *M) if (auto *P = F.getSubprogram()) if (string n = lambdaOf(canonical(F.getName().str())); !n.empty()) remember(lines, n, P->getLine());
    std::map<string, std::vector<std::pair<int, const llvm::Function *>>> here;
    for (auto &F : *M) if (F.getName().contains("$_")) {
      string n = canonical(F.getName().str());
      here[tu + "|" + plain(n, lines)].push_back({std::atoi(n.c_str() + n.find("$_") + 2), &F});
    }
    for (auto &p : here) {
      if (p.first.find('?') == string::npos) std::sort(p.second.begin(), p.second.end());
      else sortLambdas(p.second, lines, [](const std::pair<int, const llvm::Function *> &f) { return f.second->getName().str(); });
      auto it = lambdas.find(p.first);
      if (it != lambdas.end()) for (size_t k = 0; k < p.second.size() && k < it->second.size(); k++) known[p.second[k].second] = it->second[k];
    }
    for (auto &G : M->globals()) if (G.getName().starts_with("_ZTI") && G.hasInitializer()) {
      auto *I = llvm::dyn_cast<llvm::ConstantStruct>(G.getInitializer());
      auto r = theirs.bases.try_emplace(ofFile(&G));
      if (!I || !r.second) continue;
      auto number = [&](unsigned i) { return long(llvm::cast<llvm::ConstantInt>(I->getOperand(i))->getSExtValue()); };
      if (I->getNumOperands() == 3) { if (string b = typeOf(I->getOperand(2)); !b.empty()) r.first->second.push_back({b, 0, true}); }
      else for (unsigned i = 4; i + 1 < I->getNumOperands(); i += 2) r.first->second.push_back({typeOf(I->getOperand(i)), number(i + 1) >> 8, (number(i + 1) & 3) == 2});     // public, and not virtual
    }
    for (auto &G : M->globals()) {
      if (!G.getName().starts_with("_ZTV") || !G.hasInitializer()) continue;
      string name = ofFile(&G);
      if (theirs.entries.count(name)) continue;
      auto &es = theirs.entries[name];
      std::function<void(const llvm::Constant *)> add = [&](const llvm::Constant *c) {
        if (llvm::isa<llvm::ConstantAggregate>(c)) { for (auto &o : c->operands()) add(llvm::cast<llvm::Constant>(o)); return; }
        if (auto *z = llvm::dyn_cast<llvm::ConstantAggregateZero>(c)) { for (unsigned i = 0; i < z->getElementCount().getFixedValue(); i++) add(z->getElementValue(i)); return; }
        if (c->isNullValue()) { es.push_back("0"); return; }
        if (auto *E = llvm::dyn_cast<llvm::ConstantExpr>(c); E && E->getOpcode() == llvm::Instruction::IntToPtr) { es.push_back(std::to_string(llvm::cast<llvm::ConstantInt>(E->getOperand(0))->getSExtValue())); return; }
        if (string t = typeOf(c); !t.empty()) { es.push_back(t); return; }
        auto *F = target(c);
        if (!F) { es.push_back("?"); return; }
        string adjust, n = withoutThunk(canonical(F->getName().str()), adjust);
        if (n == F->getName().str() || adjust.empty()) n = keyOf(F, tu); else if (!bloodName.count(n) && bloodName.count(tu + "|" + n)) n = tu + "|" + n;
        es.push_back(n + (adjust.empty() ? "" : " " + adjust));
      };
      add(G.getInitializer());
      llvm::SmallVector<llvm::MDNode *, 8> notes;
      G.getMetadata(llvm::LLVMContext::MD_type, notes);
      for (auto *n : notes) theirs.of[classOf(n->getOperand(1).get())].push_back({name, llvm::cast<llvm::ConstantInt>(llvm::cast<llvm::ConstantAsMetadata>(n->getOperand(0))->getValue())->getZExtValue() / 8});
    }
    for (auto &G : M->globals()) {
      if (!G.hasInitializer() || G.hasPrivateLinkage() || G.getName().starts_with("_ZT") || G.getName().starts_with("_ZGV") || G.getName().starts_with("llvm.")) continue;
      string n = G.getName().str();
      if (!variable.count(n)) { if (variable.count(tu + "|" + n)) n = tu + "|" + n; else if (auto h = headerVariable.find(n); h != headerVariable.end()) n = h->second; else continue; }
      if (theirs.first.count(n)) continue;
      const auto &L = M->getDataLayout();
      Tables::First f;
      f.bytes.resize(L.getTypeAllocSize(G.getValueType()));
      f.open.resize(f.bytes.size());
      std::function<void(const llvm::Constant *, uint64_t)> put = [&](const llvm::Constant *c, uint64_t at) {
        const uint64_t size = L.getTypeStoreSize(c->getType());
        if (llvm::isa<llvm::UndefValue>(c)) { for (uint64_t i = 0; i < size; i++) f.open[at + i] = 1; return; }
        if (c->isNullValue()) return;
        llvm::APInt bits;
        if (auto *I = llvm::dyn_cast<llvm::ConstantInt>(c)) bits = I->getValue();
        else if (auto *D = llvm::dyn_cast<llvm::ConstantFP>(c)) bits = D->getValueAPF().bitcastToAPInt();
        else if (auto *S = llvm::dyn_cast<llvm::ConstantStruct>(c)) { auto *l = L.getStructLayout(S->getType()); for (unsigned i = 0; i < S->getNumOperands(); i++) put(S->getOperand(i), at + l->getElementOffset(i)); return; }
        else if (auto *D = llvm::dyn_cast<llvm::ConstantDataSequential>(c)) { for (unsigned i = 0; i < D->getNumElements(); i++) put(D->getElementAsConstant(i), at + i * D->getElementByteSize()); return; }
        else if (llvm::isa<llvm::ConstantAggregate>(c)) { const uint64_t one = L.getTypeAllocSize(c->getOperand(0)->getType()); for (unsigned i = 0; i < c->getNumOperands(); i++) put(llvm::cast<llvm::Constant>(c->getOperand(i)), at + i * one); return; }
        else {
          llvm::APInt add(64, 0);
          auto *b = c->stripAndAccumulateConstantOffsets(L, add, true);
          Tables::Place p{at, '?', "", add.getSExtValue()};
          if (auto *F = llvm::dyn_cast<llvm::Function>(b)) p.k = 'f', p.what = keyOf(F, tu);
          else if (auto *V = llvm::dyn_cast<llvm::GlobalVariable>(b)) {
            string m = V->getName().str();
            auto *D = V->hasInitializer() ? llvm::dyn_cast<llvm::ConstantDataArray>(V->getInitializer()) : nullptr;
            if (V->hasPrivateLinkage() && D && D->isString()) p.k = 's', p.what = D->getAsString().str();
            else if (V->hasPrivateLinkage() && V->hasInitializer() && V->getInitializer()->isNullValue()) p.k = 's', p.what = string(L.getTypeAllocSize(V->getValueType()), '\0');
            else if (V->getName().starts_with("_ZTV")) p.k = 't', p.what = ofFile(V);
            else { if (!variable.count(m)) { if (variable.count(tu + "|" + m)) m = tu + "|" + m; else if (auto h = headerVariable.find(m); h != headerVariable.end()) m = h->second; } p.k = 'v', p.what = m; }
          }
          f.places.push_back(p);
          return;
        }
        for (uint64_t i = 0; i < size; i++) f.bytes[at + i] = uint8_t(bits.extractBitsAsZExtValue(std::min<uint64_t>(8, bits.getBitWidth() - 8 * i), 8 * i));
      };
      put(G.getInitializer(), 0);
      theirs.first[n] = f;
    }
    for (auto &G : M->globals()) if (G.isConstant()) constant.insert(G.hasLocalLinkage() ? tu + "|" + G.getName().str() : G.getName().str());
    for (auto &F : *M) {
      if (F.isDeclaration()) continue;
      string k = keyOf(&F, tu);
      if (copiesParts(F)) wholes.insert(k);
      bool start = F.getName().starts_with("__cxx_global_var_init") || F.getName().starts_with("_GLOBAL__");
      if (start) {
        // A variable in a header has its initializer in every file that uses it, and the first one counts.
        if (F.hasComdat()) {
          string v = "start with " + F.getComdat()->getName().str();
          shared.insert(v);
          if (cxx[v].seen) continue;
          k = v;
        } else { k = "start of " + tu; std::replace(k.begin(), k.end(), '/', '_'); }
      }
      Does &d = cxx[k];
      if (d.seen && !start) continue;     // an inline function that another file had, too
      // The complete constructor only calls the other one, or is the same.
      if (!start && F.size() == 1 && (F.getName().contains("C1E") || F.getName().contains("D1Ev"))) {
        const llvm::Function *only = nullptr;
        for (auto &I : llvm::instructions(F)) if (auto *B = llvm::dyn_cast<llvm::CallBase>(&I)) only = target(B->getCalledOperand());
        if (only && only != &F && canonical(only->getName().str()) == canonical(F.getName().str())) continue;
      }
      d.seen = true;
      // What the function comes to without an exception.
      std::unordered_set<const llvm::BasicBlock *> normal{&F.getEntryBlock()};
      std::vector<const llvm::BasicBlock *> todo{&F.getEntryBlock()};
      while (!todo.empty()) {
        auto *b = todo.back();
        todo.pop_back();
        for (unsigned s = 0; s < b->getTerminator()->getNumSuccessors(); s++) {
          auto *n = b->getTerminator()->getSuccessor(s);
          if (auto *V = llvm::dyn_cast<llvm::InvokeInst>(b->getTerminator()); V && n == V->getUnwindDest()) continue;
          if (normal.insert(n).second) todo.push_back(n);
        }
      }
      // For each block that only exceptions come to: from which calls, and whether these stand in such a block themselves.
      std::unordered_map<const llvm::BasicBlock *, std::set<string>> from;
      std::unordered_map<const llvm::BasicBlock *, int> number;
      auto late = [&](const llvm::BasicBlock *b) { auto r = number.try_emplace(b, number.size()); return r.first->second; };
      for (auto &I : llvm::instructions(F)) if (auto *V = llvm::dyn_cast<llvm::InvokeInst>(&I)) {
        auto *T = target(V->getCalledOperand());
        string who = T ? keyOf(T, tu) : "?";
        // `name@7`: the call stands in the late block 7, and counts when the program can come there.
        if (!normal.count(I.getParent())) who += "@" + std::to_string(late(I.getParent()));
        std::vector<const llvm::BasicBlock *> todo{V->getUnwindDest()};
        while (!todo.empty()) {
          auto *b = todo.back();
          todo.pop_back();
          if (normal.count(b) || !from[b].insert(who).second) continue;
          for (unsigned s = 0; s < b->getTerminator()->getNumSuccessors(); s++) todo.push_back(b->getTerminator()->getSuccessor(s));
        }
      }
      for (auto &p : from) d.late[late(p.first)] = p.second;
      const llvm::Instruction *at = nullptr;
      std::function<void(const llvm::Value *, bool, const string &)> look = [&](const llvm::Value *v, bool called, const string &callee) {
        auto use = [&](const string &n) {
          auto &u = d.uses[n];
          if (!normal.count(at->getParent())) { u.late.push_back(from[at->getParent()]); return; }
          u.sure++;
          if (!callee.empty()) u.argument[callee]++;
        };
        if (auto *A = llvm::dyn_cast<llvm::GlobalAlias>(v)) v = A->getAliaseeObject();
        if (auto *E = llvm::dyn_cast<llvm::ConstantExpr>(v)) { for (auto &o : E->operands()) look(o.get(), false, ""); return; }
        if (auto *g = llvm::dyn_cast<llvm::Function>(v)) { if (!called) use("f " + keyOf(g, tu)); return; }
        auto *g = llvm::dyn_cast<llvm::GlobalVariable>(v);
        if (!g) return;
        string n = g->getName().str();
        if (size_t dot = n.find('.'); dot != string::npos && n.compare(0, 2, "_Z") == 0) n.erase(dot);
        for (const char *w : {"_ZTI", "_ZTV", "_ZTS", "_ZGV", ".str"}) if (n.compare(0, strlen(w), w) == 0) return;
        // The parts of a list without a name, and what belongs to the C library.
        if (g->hasPrivateLinkage()) { if (g->hasInitializer()) for (auto &o : g->getInitializer()->operands()) look(o.get(), false, ""); return; }
        if (n == "__dso_handle" || n == "stdin" || n == "stdout" || n == "stderr") return;
        if (!variable.count(n)) { if (variable.count(tu + "|" + n)) n = tu + "|" + n; else if (auto h = headerVariable.find(n); h != headerVariable.end()) n = h->second; }
        if (g->isConstant()) constant.insert(n);
        if (g->getValueType()->isArrayTy()) lists.insert(n);
        use("v " + n);
      };
      for (auto &I : llvm::instructions(F)) {
        auto *Call = llvm::dyn_cast<llvm::CallBase>(&I);
        auto *Callee = Call ? target(Call->getCalledOperand()) : nullptr;
        const string callee = Callee && !Callee->getName().starts_with("__cxa_") && !Callee->getName().starts_with("llvm.") ? keyOf(Callee, tu) : "";
        at = &I;
        if (!llvm::isa<llvm::LandingPadInst>(I)) for (auto &op : I.operands()) look(op.get(), Call && &op == &Call->getCalledOperandUse(), callee);
        if (normal.count(I.getParent())) for (auto &op : I.operands()) texts(op.get(), d.texts);
        else { std::map<string, int> t; for (auto &op : I.operands()) texts(op.get(), t); for (auto &x : t) d.textsLate[x.first].insert(from[I.getParent()].begin(), from[I.getParent()].end()); }
        auto *B = llvm::dyn_cast<llvm::CallBase>(&I);
        {
          bool late = !normal.count(I.getParent());
          auto why = [&]() { return late ? from[I.getParent()] : std::set<string>(); };
          auto *T = B ? target(B->getCalledOperand()) : nullptr;
          string n = T ? T->getName().str() : "";
          if (n == "__dynamic_cast") d.asks.push_back({'c', typeOf(B->getArgOperand(2)), 0, late, why()});
          else if (n == "__cxa_throw") d.asks.push_back({'t', typeOf(B->getArgOperand(1)), 0, late, why()});
          else if (n.compare(0, 18, "llvm.eh.typeid.for") == 0) d.asks.push_back({'h', typeOf(B->getArgOperand(0)), 0, late, why()});
          else if (n == "llvm.type.test") {
            int slot = -1;
            for (auto *U : B->getArgOperand(0)->users()) if (auto *G = llvm::dyn_cast<llvm::GetElementPtrInst>(U)) if (auto *C = llvm::dyn_cast<llvm::ConstantInt>(G->getOperand(1))) slot = int(C->getSExtValue());
            d.methods.push_back({'v', classOf(llvm::cast<llvm::MetadataAsValue>(B->getArgOperand(1))->getMetadata()), slot, late, why()});
          } else if (!llvm::isa<llvm::LandingPadInst>(I)) for (auto &op : I.operands()) if (string t = typeOf(op.get()); !t.empty()) d.asks.push_back({'i', t, 0, late, why()});
          if (auto *St = llvm::dyn_cast<llvm::StoreInst>(&I)) if (auto *E = llvm::dyn_cast<llvm::GEPOperator>(St->getValueOperand())) if (auto *V = llvm::dyn_cast<llvm::GlobalVariable>(E->getPointerOperand()); V && V->getName().starts_with("_ZTV")) {
            llvm::APInt at(64, 0);
            if (E->accumulateConstantOffset(M->getDataLayout(), at)) d.made.push_back({ofFile(V), int(at.getSExtValue())});
          }
        }
        if (!B) continue;
        auto *T = target(B->getCalledOperand());
        if (B->doesNotReturn() && !(T && T->getName().starts_with("__c"))) d.ends = true;
        if (!T) { if (!B->isInlineAsm()) { d.indirect++; if (!normal.count(I.getParent())) d.lateIndirect.push_back(from[I.getParent()]); } continue; }
        string n = T->getName().str();
        if (n.compare(0, 5, "llvm.") == 0 && !own.count(n)) { if (normal.count(I.getParent())) instructions[n]++; continue; }
        // What only an exception comes to counts when there can be one.
        bool late = !normal.count(I.getParent());
        if (n == "__cxa_throw" || n == "__cxa_rethrow") { d.throws++; if (late) d.lateThrows.push_back(from[I.getParent()]); continue; }
        if (n == "__cxa_begin_catch") { d.handlers++; d.caught.push_back(from[I.getParent()]); continue; }
        if (none.count(n) || n.compare(0, 21, "__cxx_global_var_init") == 0) continue;
        if (normal.count(I.getParent())) d.calls[keyOf(T, tu)]++;
        else { auto &w = d.unwinding[keyOf(T, tu)]; w.first++; auto &f = from[I.getParent()]; w.second.insert(f.begin(), f.end()); }
        d.calls_total++;
      }
    }
  }
  // ---- Blood
  std::unordered_map<string, Does> blood;
  std::vector<string> files;
  for (auto &p : std::filesystem::recursive_directory_iterator(argv[2])) if (p.path().extension() == ".blood" && p.path().string().find("/.blood/") == string::npos && p.path().string().find("/runtime/") == string::npos) files.push_back(p.path().string());
  auto word = [](char c) { return isalnum((unsigned char)c) || c == '_' || c == '.'; };
  std::unordered_map<string, string> bodies;
  std::map<string, uint64_t> lies;          // the address of each global variable
  std::unordered_map<string, std::set<string>> params;
  std::unordered_set<string> canFail, dispatchers, nothing;
  for (auto &f : files) {
    std::ifstream in(f);
    string l, name;
    while (std::getline(in, l)) {
      if (name.empty()) {
        if (l.compare(0, 10, "pub const ") == 0) if (auto v = variables.find(l.substr(10, l.find(':') - 10)); v != variables.end()) lies[v->second] = std::strtoull(l.c_str() + l.find('=') + 1, nullptr, 10);
        size_t a = l.find("fn ");
        if (a == string::npos || l.empty() || (l[0] != '@' && l.compare(0, 3, "pub") != 0 && l.compare(0, 2, "fn") != 0)) continue;
        a += 3;
        size_t b = l.find('(', a);
        if (b == string::npos) continue;
        name = l.substr(a, b - a);
        size_t open = l.find(") ", b);
        if (l.find("fails { Ex }") != string::npos) canFail.insert(name);
        // Blood checks that such a function changes nothing: it gets no memory that it could write to, and no system.
        else if (l.find("mut ") == string::npos && l.find("move mem") == string::npos && l.find("needs {") == string::npos) nothing.insert(name);
        if (f.size() > 15 && f.compare(f.size() - 15, 15, "/dispatch.blood") == 0) dispatchers.insert(name);
        bodies[name] += l.substr(open == string::npos ? b : open) + "\n";
        for (size_t c = b; (c = l.find(": ", c + 1)) != string::npos && (open == string::npos || c < open);) { size_t s = c; while (s > b && word(l[s - 1])) s--; params[name].insert(l.substr(s, c - s)); }
        if (l.size() > 1 && l.back() == '}' && std::count(l.begin(), l.end(), '{') == std::count(l.begin(), l.end(), '}')) name.clear();
        continue;
      }
      if (l == "}") { name.clear(); continue; }
      size_t c = l.find_first_not_of(' ');
      if (c != string::npos && l.compare(c, 2, "//") == 0) continue;
      bodies[name] += l + "\n";
    }
  }
  for (auto &p : bodies) {
    string name = p.first;
    auto it = key.find(name);
    if (it == key.end()) continue;
    string owner = it->second;
    if (auto i = inits.find(name); i != inits.end()) {
      owner = i->second.substr(0, i->second.rfind('.'));
      owner = "start of " + owner;
      string v = "start with " + it->second.substr(0, it->second.rfind("$init"));
      if (shared.count(v)) owner = v;
    }
    Does &d = blood[owner];
    d.seen = true;
    d.fails |= canFail.count(name) != 0;
    const string &t = p.second;
    // A variable of the function can have the name of a global one.
    std::set<string> locals = params[name];
    for (const char *w : {"let ", "for "}) for (size_t at = 0; (at = t.find(w, at)) != string::npos;) { at += 4; size_t e = at; while (e < t.size() && word(t[e])) e++; locals.insert(t.substr(at, e - at)); }
    for (size_t i = 0; i < t.size();) {
      if (t[i] == '"') { i++; while (i < t.size() && t[i] != '"') i += t[i] == '\\' ? 2 : 1; i++; continue; }
      if (t[i] == '\'') { size_t e = t[i + 1] == '\\' ? t.find('\'', i + 3) : i + 2; if (e < t.size() && t[e] == '\'') { i = e + 1; continue; } }
      if (!word(t[i])) { i++; continue; }
      size_t j = i;
      while (j < t.size() && word(t[j])) j++;
      string w = t.substr(i, j - i);
      if (w.compare(0, 2, "S_") == 0) if (auto x = textOf.find(w); x != textOf.end()) d.texts[x->second]++;
      if (w.compare(0, 2, "F_") == 0) { auto f = key.find(w.substr(2)); d.uses["f " + (f == key.end() ? w.substr(2) : f->second)].sure++; }
      else if (auto v = variables.find(w); v != variables.end() && !locals.count(w)) d.uses["v " + v->second].sure++;
      if (w.compare(0, 2, "T_") == 0) { size_t e = j; while (e < t.size() && (t[e] == ' ' || t[e] == '+')) e++; d.made.push_back({w, std::atoi(t.c_str() + e)}); }
      if (j < t.size() && t[j] == '(') {
        // A handler asks with `if`; for its variable the same call stands there once more.
        const char k = w == "rt.dyn_cast" || w == "rt.dyn_ref" ? 'c' : w == "rt.catch_as" ? (i >= 3 && t.compare(i - 3, 3, "if ") == 0 ? 'h' : 0) : w == "rt.exception" ? 't' : w.compare(0, 14, "cxx.type_info.") == 0 ? 'i' : 0;
        // The class is the second argument; `==` of two `type_info` can have it on both sides.
        if (k) { auto v = arguments(t, j); for (size_t n = 0; n < v.size(); n++) if ((n == 1 || k == 'i') && !v[n].empty() && v[n].find_first_not_of("0123456789") == string::npos) d.asks.push_back({k, v[n], 0, false, {}}); }
        if (dispatchers.count(w)) d.dispatchers.push_back({w, 0});
      }
      if (w == "fail" ) d.throws++;
      if (w == "rt.begin_catch") d.handlers++;
      if (w == "rt.absent" && t.compare(j, 17, "(\"an exception in") == 0) d.throws++;
      if (j < t.size() && t[j] == '(') {
        if (size_t dot = w.find('.'); dot != string::npos && w.compare(0, 2, "c.") != 0 && w.compare(0, 3, "rt.") != 0 && !key.count(w) && key.count(w.substr(dot + 1))) w = w.substr(dot + 1);
        auto k = key.find(w);
        if (k != key.end()) d.calls[k->second]++, d.calls_total++;
        else if (w.compare(0, 2, "c.") == 0 || w.compare(0, 3, "rt.") == 0) d.calls[w]++;
        else if (dispatchers.count(w)) d.indirect++, d.dispatchFails |= canFail.count(w) != 0;
      }
      i = j;
    }
  }
  Numbers ours;
  ours.read(string(argv[2]) + "/gen/static.blood", string(argv[2]) + "/gen/dispatch.blood");
  // ---- the comparison
  long functions = 0, calls = 0, throws = 0, handlers = 0, indirect = 0, missing = 0, only = 0, unwinding = 0, needless = 0, resolved = 0, uses = 0, lostTexts = 0, needlessHandlers = 0, without = 0, whole = 0, tables = 0;
  std::map<string, std::pair<int, string>> lost;
  std::map<string, int> notThere;
  auto show = [](const string &k) { size_t bar = k.find('|'); return llvm::demangle(bar == string::npos ? k : k.substr(bar + 1)); };
  std::ofstream list("audit.txt");
  /// Whether an exception can come out of a call.
  bool through = false;
  const Does *here = nullptr;
  std::set<int> asking;
  std::function<bool(const string &)> comes = [&](const string &w0) {
    string w = w0;
    if (size_t at = w0.rfind('@'); at != string::npos && at) {
      int b = std::atoi(w0.c_str() + at + 1);
      if (!asking.insert(b).second) return false;
      bool can = false;
      if (auto l = here->late.find(b); l != here->late.end()) for (auto &x : l->second) can |= comes(x);
      asking.erase(b);
      if (!can) return false;
      w.resize(at);
    }
    auto f = blood.find(w); return (w == "?" && through) || w == "__cxa_throw" || w == "__cxa_rethrow" || (f != blood.end() && f->second.fails); };
  for (auto &p : cxx) {
    auto it = blood.find(p.first);
    if (it == blood.end()) { only++; notThere[(kind.count(p.first) ? kind[p.first] + ": " : string()) + p.first]++; continue; }
    functions++;
    const Does &a = p.second, &b = it->second;
    through = b.dispatchFails;
    here = &a;
    auto idly = [&](const std::vector<std::set<string>> &v) { int n = 0; for (auto &c : v) { bool can = false; for (auto &w : c) can |= comes(w); n += !can; } return n; };
    for (auto &c : a.calls) {
      calls += c.second;
      auto w = b.calls.find(c.first);
      int n = w == b.calls.end() ? 0 : w->second;
      // Newer headers of the GNU C library call `strtol` by the name `__isoc23_strtol`.
      if (!n) { auto x = b.calls.find("c." + (c.first.compare(0, 9, "__isoc23_") == 0 ? c.first.substr(9) : c.first)); if (x != b.calls.end()) n = x->second; }
      if (auto o = own.find(c.first); o != own.end()) for (auto *q : o->second) { auto x = b.calls.find(q); if (x != b.calls.end()) n += x->second; }
      if (n >= c.second || (n && isDestructor(c.first))) continue;
      if (auto k = bloodName.find(c.first); k != bloodName.end() && nothing.count(k->second)) { without += c.second - n; continue; }
      // Clang knows the class of an object that is not reached through a pointer; the port looks at its table all the same.
      if (auto k = kind.find(c.first); k != kind.end() && k->second == "virtual" && b.indirect - a.indirect >= c.second - n) { tables += c.second - n; continue; }
      if (wholes.count(c.first)) { whole += c.second - n; continue; }
      auto &l = lost[c.first];
      l.first += c.second - n;
      if (l.second.empty()) l.second = p.first;
      list << "call\t" << show(p.first) << "\t" << show(c.first) << "\t" << c.second << "\t" << n << "\t" << (kind.count(c.first) ? kind[c.first] : "-") << "\n";
      missing++;
    }
    // On the way out of an exception: Blood has the calls once, as `defer` or `errdefer`, and only where one can come.
    for (auto &c : a.unwinding) {
      unwinding += c.second.first;
      bool can = false;
      for (auto &w : c.second.second) can |= comes(w);
      if (!can || (!b.fails && !b.handlers)) { needless += c.second.first; continue; }
      int n = b.calls.count(c.first) + b.calls.count("c." + c.first);
      if (auto o = own.find(c.first); o != own.end()) for (auto *q : o->second) n += b.calls.count(q);
      if (!n) { missing++; auto &l = lost[c.first]; l.first++; l.second = p.first; list << "unwinding\t" << show(p.first) << "\t" << show(c.first) << "\t" << c.second.first << "\t0\n"; }
    }
    for (auto &c : a.textsLate) if (uses++; !b.texts.count(c.first)) for (auto &w : c.second) if (comes(w)) { lostTexts++; list << "text\t" << show(p.first) << "\t" << c.first << "\n"; break; }
    for (auto &c : a.texts) {
      uses += c.second;
      auto w = b.texts.find(c.first);
      if (w == b.texts.end()) { lostTexts++; string t; for (char x : c.first) t += x == '\n' ? "\\n" : x == '\t' ? " " : x ? string(1, x) : ""; list << "text\t" << show(p.first) << "\t" << t << "\n"; }
    }
    indirect += a.indirect; throws += a.throws; handlers += a.handlers;
    // A virtual method that only one class of the program has is called directly.
    int direct = 0;
    for (auto &c : b.calls) if (auto k = kind.find(c.first); k != kind.end() && (k->second == "virtual" || isDestructor(c.first))) { auto w = a.calls.find(c.first); direct += std::max(0, c.second - (w == a.calls.end() ? 0 : w->second)); }
    resolved += std::max(0, a.indirect - b.indirect);
    if (b.indirect + direct + idly(a.lateIndirect) < a.indirect) list << "indirect\t" << show(p.first) << "\t\t" << a.indirect << "\t" << b.indirect << "\n";
    if (b.throws + idly(a.lateThrows) < a.throws) list << "throw\t" << show(p.first) << "\t\t" << a.throws << "\t" << b.throws << "\n";
    // Without a handler: when nothing that it stands around throws.
    if (b.handlers < a.handlers && b.handlers + idly(a.caught) >= a.handlers) needlessHandlers += a.handlers - b.handlers;
    else if (b.handlers < a.handlers) list << "handler\t" << show(p.first) << "\t\t" << a.handlers << "\t" << b.handlers << "\n";
  }
  // Functions that only Blood has: nobody calls them, except for others of them.
  long extra = 0;
  std::map<string, string> called;
  std::set<string> justBlood;
  for (auto &p : blood) if (auto k = kind.find(p.first); !cxx.count(p.first) && k != kind.end() && k->second != "stub") justBlood.insert(p.first);
  for (auto &p : cxx) if (auto it = blood.find(p.first); it != blood.end()) for (auto &c : it->second.calls) if (justBlood.count(c.first)) called.try_emplace(c.first, p.first);
  for (auto &f : justBlood) { extra++; list << "function only in Blood\t" << f << "\t" << show(f) << "\t" << (called.count(f) ? "called by " + show(called[f]) : "") << "\n"; }
  std::cout << "  only in Blood: " << extra << " functions, " << called.size() << " of them called by a function that both have\n";
  // Functions that only Clang has.
  std::map<string, int> why;
  std::set<string> inStart;
  for (auto &p : notThere) {
    const string n = p.first.substr(p.first.rfind(": ") == string::npos ? 0 : p.first.rfind(": ") + 2);
    const string m = n.substr(n.find('|') == string::npos ? 0 : n.find('|') + 1);
    bool start = n.compare(0, 6, "start ") == 0;
    why[start ? "initializers of variables, which the port has as numbers" : m.compare(0, 4, "_ZTh") == 0 || m.compare(0, 4, "_ZTv") == 0 ? "small functions that adjust `this`, which the port does where it looks at the table" :
        m.compare(0, 4, "_ZTW") == 0 || m.compare(0, 4, "_ZTH") == 0 ? "access to thread_local variables" : isDestructor(m) ? "destructors that nobody calls" : m == "__clang_call_terminate" ? "how Clang ends the program" : "OTHER"]++;
    if (start) for (auto &c : cxx[n].calls) inStart.insert(show(c.first));
  }
  for (auto &p : instructions) list << "not looked at\t" << p.first << "\t" << p.second << "\n";
  for (auto &p : why) std::cout << "  only in Clang's code: " << p.second << " " << p.first << "\n";
  for (auto &c : inStart) list << "in initializers\t" << c << "\n";
  for (auto &p : notThere) list << "function\t" << p.first << "\t" << show(p.first) << "\n";
  std::cout << functions << " functions in both, " << only << " only in Clang's code; in these Clang has " << calls << " calls, " << indirect << " calls through pointers and tables (" << resolved << " with only one possible target), " << throws << " throws, " << uses << " uses of texts, " << handlers << " handlers (" << needlessHandlers << " around code out of which no exception comes), and " << unwinding << " calls only for exceptions (" << needless << " of them in functions out of which none comes)\n";
  std::vector<std::pair<int, string>> top;
  for (auto &p : lost) top.push_back({p.second.first, show(p.first) + "   e.g. in " + show(p.second.second)});
  std::sort(top.rbegin(), top.rend());
  std::cout << tables << " direct calls of virtual methods go through the table; " << without << " calls are left out because nobody uses the result and the function changes nothing; " << whole << " assignments of pairs and of classes with pairs copy all bytes at once\n";
  std::cout << missing << " places where Blood has fewer calls of a function, " << top.size() << " functions; " << lostTexts << " places without a text that Clang has\n";
  for (size_t i = 0; i < top.size() && i < 60; i++) std::cout << top[i].first << "\t" << top[i].second.substr(0, 230) << "\n";
  // The functions that are not ported: each has to stop the program with its name, and to do nothing else.
  std::ifstream stubs(string(argv[2]) + "/gen/absent.blood");
  const std::regex stops(R"(pub fn .* \{ rt\.absent\("[^"]+", mem\)(; (-?[0-9.]+[a-z0-9]*|false))? \})");
  int all = 0, wrong = 0;
  for (string l; std::getline(stubs, l);) if (l.compare(0, 7, "pub fn ") == 0) { all++; if (!std::regex_match(l, stops)) { wrong++; std::cout << "does more than stop: " << l << "\n"; } }
  std::cout << all << " functions that are not ported, " << all - wrong << " of them only stop the program with their name\n";

  // ---- which class each of them asks for
  int bad = 0;
  auto wrongly = [&](const string &what) { if (bad++ < 40) std::cout << "  WRONG: " << what << "\n"; list << "class\t" << what << "\n"; };
  auto plainly = [&](const string &k) { size_t at = k.find("_Z"); return at == string::npos ? k : k.substr(0, at) + llvm::demangle(k.substr(at)); };
  // One thing in C++, one in Blood: the first place counts, and every other place has to say the same.
  struct Pairs { std::map<string, std::map<string, string>> there, back; void add(const string &a, const string &b, const string &where) { there[a].try_emplace(b, where); back[b].try_emplace(a, where); } };
  Pairs tableOf, types, numbers;
  auto once = [&](Pairs &p, const char *what) {
    for (auto *m : {&p.there, &p.back}) for (auto &x : *m) if (x.second.size() > 1) { string t = string(what) + " " + plainly(x.first) + " is"; for (auto &y : x.second) t += " " + plainly(y.first) + " (" + y.second + ")"; wrongly(t); }
  };
  auto line = [&](const string &t) -> const std::vector<long> * { auto a = ours.address.find(t); if (a == ours.address.end()) return nullptr; auto l = ours.tables.find(a->second); return l == ours.tables.end() ? nullptr : &l->second; };
  long filled = 0;
  std::map<string, string> unwritten;       // tables that Clang does not write, because nobody makes an object of the class
  std::map<string, string> tableNamed;      // by the name of the class
  for (auto &t : theirs.entries) { size_t bar = t.first.rfind('|'); string n = show(t.first); if (n.compare(0, 11, "vtable for ") == 0) tableNamed[(bar == string::npos ? "" : t.first.substr(0, bar + 1)) + n.substr(11)] = t.first; }
  for (auto &p : cxx) {
    auto it = blood.find(p.first);
    if (it == blood.end()) continue;
    // Not every `T_...` is a table, a variable can have such a name.
    auto &tables = it->second.made;
    tables.erase(std::remove_if(tables.begin(), tables.end(), [&](auto &x) { return !ours.address.count(x.first); }), tables.end());
    // A destructor without anything to do needs no table; the port puts it into the object all the same.
    if (p.second.made.empty()) {
      const size_t bar = p.first.rfind('|');
      const string whole = show(p.first), file = bar == string::npos ? "" : p.first.substr(0, bar + 1), c = whole.substr(0, whole.rfind("::~"));
      for (auto &x : tables) {
        auto t = tableNamed.find(file + c);
        if (whole.rfind("::~") == string::npos) wrongly(whole + ": only Blood puts the table " + x.first + " into an object");
        else if (t != tableNamed.end()) tableOf.add(t->second, x.first, whole), filled++;
        else if (auto u = unwritten.try_emplace(file + c, x.first); !u.second && u.first->second != x.first) wrongly("the table of " + c + " is " + u.first->second + " and " + x.first);
      }
      continue;
    }
    // Clang puts a table into an object twice if a base class gets something of the object itself; the first one is overwritten.
    auto first = [](const std::vector<std::pair<string, int>> &v) { std::vector<std::pair<string, int>> r; for (auto &x : v) if (std::find(r.begin(), r.end(), x) == r.end()) r.push_back(x); return r; };
    const auto a = first(p.second.made), b = first(it->second.made);
    if (a.size() != b.size()) { wrongly(show(p.first) + ": Clang puts " + std::to_string(a.size()) + " tables into objects, Blood " + std::to_string(b.size())); continue; }
    for (size_t i = 0; i < a.size(); i++) { filled++; if (a[i].second != b[i].second) wrongly(show(p.first) + ": another place of the table " + a[i].first); tableOf.add(a[i].first, b[i].first, show(p.first)); }
  }
  once(tableOf, "the table");
  // The tables, entry by entry.
  long places = 0;
  for (auto &p : tableOf.there) for (auto &q : p.second) {
    auto *l = line(q.first);
    auto t = theirs.entries.find(p.first);
    if (!l || t == theirs.entries.end()) { wrongly("no table " + q.first + " for " + p.first); continue; }
    if (l->size() != t->second.size()) { wrongly("the table " + p.first + " has another length"); continue; }
    for (size_t i = 0; i < l->size(); i++) {
      const string &e = t->second[i], where = p.first + " at " + std::to_string(i);
      places++;
      if (e.find("_ZTI") != string::npos && e.compare(e.find("_ZTI"), 4, "_ZTI") == 0 && e.find("_ZTI") == (e.find('|') == string::npos ? 0 : e.find('|') + 1)) types.add(e, std::to_string((*l)[i]), "in its table");
      else if (e.compare(0, 6, "__cxa_") == 0) { if ((*l)[i]) wrongly(where + ": a pure function has a number"); }
      else if (e.find_first_not_of("-0123456789") == string::npos) { if (std::stol(e) != (*l)[i]) wrongly(where + ": " + e + " and " + std::to_string((*l)[i])); }
      else numbers.add(e, std::to_string((*l)[i]), where);
    }
  }
  once(numbers, "the function");
  // Classes that nobody makes an object of: Clang writes nothing for them, the port has their tables all the same.
  std::set<string> unused;
  std::set<long> never;
  for (auto &t : ours.address) if (!tableOf.back.count(t.first)) { unused.insert(t.first); if (auto *l = line(t.first)) for (long n : *l) if (!numbers.back.count(std::to_string(n))) never.insert(n); }
  for (auto &t : unused) list << "table only in Blood\t" << t << "\n";
  // The numbers in the functions that look them up have to call what the tables say.
  long entries = 0;
  for (auto &k : ours.looks) for (auto &c : k.second.calls) {
    auto n = numbers.back.find(std::to_string(c.first));
    if (n == numbers.back.end()) { if (k.second.slot >= 0 && !never.count(c.first)) wrongly(k.first + ": no table has " + std::to_string(c.first)); continue; }
    entries++;
    auto f = key.find(c.second.first);
    string is = (f == key.end() ? "?" : f->second) + (c.second.second.empty() ? "" : " " + c.second.second), has = n->second.begin()->first;
    if (is != has && !(c.second.first.compare(0, 2, "c.") == 0 || c.second.first.compare(0, 3, "rt.") == 0)) wrongly(k.first + ": " + std::to_string(c.first) + " calls " + is + " and stands for " + has);
  }
  // What the global variables begin with.
  long begins_ = 0, bytes = 0;
  std::set<string> starts;
  for (auto &i : inits) if (auto k = key.find(i.first); k != key.end()) starts.insert(k->second.substr(0, k->second.rfind("$init")));
  std::map<uint64_t, string> at;
  for (auto &v : lies) at[v.second] = v.first;
  for (auto &f : theirs.first) {
    auto l = lies.find(f.first);
    if (l == lies.end()) { wrongly("Blood does not have the variable " + plainly(f.first)); continue; }
    // Clang knows the value of an object whose constructor does nothing but set numbers; in the port the constructor runs at the start.
    if (starts.count(f.first)) continue;
    begins_++, bytes += long(f.second.bytes.size());
    auto has = [&](uint64_t i) { return l->second + i < ours.memory.size() ? ours.memory[l->second + i] : 0; };
    std::vector<uint8_t> skip = f.second.open;
    for (auto &p : f.second.places) {
      for (int i = 0; i < 8; i++) skip[p.at + i] = 1;
      const uint64_t is = ours.word(l->second + p.at);
      bool right = false;
      if (p.k == 'v') { auto v = lies.find(p.what); right = v != lies.end() && v->second + uint64_t(p.add) == is; }
      else if (p.k == 't') { auto t = tableOf.there.find(p.what); right = t != tableOf.there.end() && ours.address[t->second.begin()->first] + uint64_t(p.add) == is; }
      else if (p.k == 's') { right = is + p.what.size() - uint64_t(p.add) <= ours.memory.size(); for (uint64_t i = uint64_t(p.add); right && i < p.what.size(); i++) right = ours.memory[is + i - uint64_t(p.add)] == uint8_t(p.what[i]); }
      else if (p.k == 'f') { auto b = bloodName.find(p.what); auto n = b == bloodName.end() ? ours.functions.end() : ours.functions.find(b->second); right = n != ours.functions.end() && uint64_t(n->second) == is; }
      if (!right) wrongly("the variable " + plainly(f.first) + " has something else at " + std::to_string(p.at) + " than " + p.k + " " + plainly(p.what));
    }
    for (uint64_t i = 0; i < f.second.bytes.size(); i++) if (!skip[i] && f.second.bytes[i] != has(i)) { wrongly("the variable " + plainly(f.first) + " begins with something else, at " + std::to_string(i)); break; }
  }
  // Of a variable that Clang has only as a number, and that holds the address of another one, the other one counts.
  auto instead = [&](const string &n) { auto l = lies.find(n); if (l == lies.end()) return n; auto t = at.find(ours.word(l->second)); return t == at.end() || !constant.count(t->second) ? n : t->second; };
  // The same for functions that are used as a value, and which of them, and which global variables, each function uses.
  long values = 0, looked = 0, more = 0;
  std::map<long, string> isFunction;
  for (auto &f : ours.functions) if (!isFunction.try_emplace(f.second, f.first).second) wrongly("two functions have the number " + std::to_string(f.second));
  for (auto &k : ours.looks) if (k.second.slot < 0) for (auto &c : k.second.calls) {
    auto f = isFunction.find(c.first);
    if (f == isFunction.end()) continue;
    values++;
    if (f->second != c.second.first) wrongly(k.first + ": " + std::to_string(c.first) + " calls " + c.second.first + " and stands for " + f->second);
  }
  std::set<string> begun, everywhere, begins;
  for (auto &p : cxx) for (auto &x : p.second.uses) if (x.first[0] == 'v') everywhere.insert(x.first.substr(2));
  for (auto &i : inits) if (auto k = key.find(i.first); k != key.end() && k->second.size() > 5) begins.insert(k->second.substr(0, k->second.rfind("$init")));
  for (auto &p : blood) if (p.first.compare(0, 6, "start ") == 0) for (auto &x : p.second.uses) begun.insert(x.first);
  for (auto &p : cxx) {
    auto it = blood.find(p.first);
    if (it == blood.end()) continue;
    here = &p.second;
    through = it->second.dispatchFails;
    {
      std::map<string, Does::Use> uses;
      for (auto &x : it->second.uses) { const string n = x.first.substr(2); uses[x.first[0] == 'v' && !everywhere.count(n) && !begins.count(n) ? "v " + instead(n) : x.first].sure += x.second.sure; }
      it->second.uses = uses;
    }
    string missing, added;
    for (auto &x : p.second.uses) {
      const Does::Use &u = x.second;
      const string n = x.first.substr(2);
      looked += u.sure;
      auto b = it->second.uses.find(x.first);
      const int has = b == it->second.uses.end() ? 0 : b->second.sure;
      // Of a variable that never changes its value is enough, but then everywhere in the function. An argument of functions that change
      // nothing, such as `lock` for a program without threads, is left out.
      int need = x.first[0] == 'v' && constant.count(n) && !has ? 0 : u.sure;
      for (auto &w : u.argument) if (auto k = bloodName.find(w.first); need && k != bloodName.end() && nothing.count(k->second)) need -= w.second;
      if (lists.count(n) && need > 1) need = 1;
      if (!need && !has) for (auto &f : u.late) for (auto &w : f) if (comes(w) && !constant.count(n)) need = 1;
      // What a header defines for each file begins once in the port.
      if (has >= need || (p.first.compare(0, 6, "start ") == 0 && begun.count(x.first) && n[0] == '@')) continue;
      missing += " " + plainly(x.first) + " (" + std::to_string(need) + "/" + std::to_string(has) + ")";
    }
    // More than Clang has: a variable whose value Clang knows, whether a static variable has its value yet, or it stands behind something
    // that never returns, or behind a `return`. Then Blood also has calls there that Clang has nowhere in this function.
    bool rest = p.second.ends;
    for (auto &c : it->second.calls) rest |= key.size() && c.first.find("_Z") != string::npos && !p.second.calls.count(c.first) && !p.second.unwinding.count(c.first);
    // Two that never change: one in Clang's code, another one in Blood.
    string mine, his;
    for (auto &x : p.second.uses) if (x.first[0] == 'v' && constant.count(x.first.substr(2)) && x.second.sure && !it->second.uses.count(x.first)) his += " " + plainly(x.first);
    for (auto &x : it->second.uses) if (const string n = x.first.substr(2); x.first[0] == 'v' && !p.second.uses.count(x.first) && (constant.count(n) || (!everywhere.count(n) && !begins.count(n) && n.find("$guard") == string::npos))) mine += " " + plainly(x.first);
    if (!mine.empty() && !his.empty()) wrongly(show(p.first) + ": Clang uses" + his + ", Blood" + mine);
    for (auto &x : it->second.uses) {
      if (p.second.uses.count(x.first)) continue;
      const string n = x.first.substr(2);
      more += x.second.sure;
      if (const size_t g = n.find("$guard"); g != string::npos && p.second.uses.count("v " + n.substr(0, g))) continue;
      // A constant that Clang has nowhere as a variable, only as a number. Static variables of functions and what begins with a call are none.
      const bool folded = !everywhere.count(n) && n.find("_ZZ") == string::npos && !begins.count(n);
      if (rest || (x.first[0] == 'v' && (constant.count(n) || folded))) continue;
      added += " " + plainly(x.first);
    }
    if (!missing.empty() || !added.empty()) wrongly(show(p.first) + ":" + (missing.empty() ? "" : " Clang uses more often" + missing) + (added.empty() ? "" : " only Blood uses" + added));
  }
  // Casts, handlers, typeid and throw. First where a function has only one class, then the rest, with what is known by then.
  std::map<char, long> count;
  std::vector<std::pair<const string *, std::pair<std::vector<string>, std::vector<string>>>> later;
  long behind = 0;
  for (auto &p : cxx) {
    auto it = blood.find(p.first);
    if (it == blood.end()) continue;
    here = &p.second;
    through = it->second.dispatchFails;
    for (char kind : {'c', 'h', 'i', 't'}) {
      std::vector<string> a, b, idle;
      for (auto &x : p.second.asks) if (x.kind == kind) { bool can = !x.late; for (auto &w : x.from) can |= comes(w); (can ? a : idle).push_back(x.what); }
      for (auto &x : it->second.asks) if (x.kind == kind) b.push_back(x.what);
      if (a.empty() && b.empty()) continue;
      count[kind] += a.size();
      if (b.size() == a.size() + idle.size()) a.insert(a.end(), idle.begin(), idle.end());
      if (a.size() > b.size()) { wrongly(show(p.first) + ": Clang asks for " + std::to_string(a.size()) + " classes, Blood for " + std::to_string(b.size()) + " (" + kind + ")"); continue; }
      if (a.size() == b.size() && std::set<string>(a.begin(), a.end()).size() == 1 && std::set<string>(b.begin(), b.end()).size() == 1) types.add(a[0], b[0], show(p.first)); else later.push_back({&p.first, {a, b}});
    }
  }
  // Where a function asks for several classes, what the others have shown says which number is which. So it goes round as long as something new comes.
  for (bool more = true, last = false; more || !last;) {
    last = !more;
    more = false;
    for (auto &p : later) {
      auto &a = p.second.first, &b = p.second.second;
      for (size_t i = 0; i < b.size();) {
        auto k = types.back.find(b[i]);
        auto f = k == types.back.end() ? a.end() : std::find_if(a.begin(), a.end(), [&](const string &x) { return k->second.count(x); });
        if (f == a.end()) { i++; continue; }
        a.erase(f), b.erase(b.begin() + i);
      }
      // What is left in Blood stands behind something that never returns, such as `UNREACHABLE()`: Clang leaves that out.
      if (a.empty()) { behind += b.size(); b.clear(); continue; }
      if (a.size() == 1 && b.size() == 1) { types.add(a[0], b[0], show(*p.first)); a.clear(), b.clear(); more = true; continue; }
      if (!last) continue;
      string t = show(*p.first) + ": in Blood nothing asks for";
      for (auto &x : a) t += " " + plainly(x);
      wrongly(t);
    }
  }
  once(types, "the type");
  // What a class is derived from, for each class that something asks for and each that an object can have.
  long kinds = 0, unsaid = 0;
  bool unknown = false;
  std::function<void(const string &, long, std::vector<long> &, const string &)> search = [&](const string &from, long at, std::vector<long> &found, const string &to) {
    if (from == to) { found.push_back(at); return; }
    auto b = theirs.bases.find(from);
    // Clang writes this where the class has its first virtual function. The file for that may not be in the port.
    if (b == theirs.bases.end()) { unknown |= from.compare(0, 5, "_ZTIN") == 0 || (from.size() > 6 && isdigit((unsigned char)from[4])); return; }
    for (auto &x : b->second) if (x.usable) search(x.type, at + x.at, found, to);
  };
  std::set<string> wanted;
  for (auto &p : cxx) if (blood.count(p.first)) for (auto &x : p.second.asks) if (x.kind == 'c' || x.kind == 'h') wanted.insert(x.what);
  for (auto &to : wanted) {
    auto t = types.there.find(to);
    if (t == types.there.end()) continue;
    const long number = std::atol(t->second.begin()->first.c_str());
    for (auto &from : types.there) {
      const long k = std::atol(from.second.begin()->first.c_str());
      if (from.first == to) continue;
      std::vector<long> found;
      unknown = false;
      search(from.first, 0, found, to);
      if (unknown) { unsaid++; continue; }
      const long is = found.size() == 1 ? found[0] : -1;
      long has = -1;
      if (auto p = ours.parts.find(number); p != ours.parts.end()) if (auto q = p->second.find(k); q != p->second.end()) has = q->second;
      kinds++;
      if (is != has) wrongly("a " + plainly(from.first) + " has the part " + plainly(to) + " at " + std::to_string(is) + ", in Blood at " + std::to_string(has));
    }
  }
  // Virtual calls: every function that the tables have at this place for this class has to be among those that the call can come to, and no other.
  long methods = 0, idle = 0, alone = 0, pointers = 0, nobody = 0;
  for (auto &p : cxx) {
    auto it = blood.find(p.first);
    if (it == blood.end() || p.second.methods.empty()) continue;
    here = &p.second;
    through = it->second.dispatchFails;
    std::map<std::pair<long, std::set<long>>, std::vector<string>> need;
    std::map<std::pair<long, std::set<long>>, int> have;
    for (auto &x : it->second.dispatchers) { auto k = ours.looks.find(x.first); if (k == ours.looks.end() || k->second.slot < 0) continue; std::set<long> s; for (auto &c : k->second.calls) if (!never.count(c.first)) s.insert(c.first); have[{k->second.slot, s}]++; }
    for (auto &x : p.second.methods) {
      bool can = !x.late;
      for (auto &w : x.from) can |= comes(w);
      if (x.slot < 0) { pointers++; continue; }
      if (!can) { idle++; continue; }
      std::set<long> s;
      if (auto o = theirs.of.find(x.what); o != theirs.of.end()) for (auto &q : o->second) { auto t = tableOf.there.find(q.table); if (t == tableOf.there.end()) continue; auto *l = line(t->second.begin()->first); if (l && q.at + x.slot < l->size() && (*l)[q.at + x.slot]) s.insert((*l)[q.at + x.slot]); }
      if (s.empty()) { nobody++; continue; }
      need[{x.slot, s}].push_back(x.what);
      methods++;
    }
    for (auto &n : need) {
      int k = int(n.second.size()) - (have.count(n.first) ? have[n.first] : 0);
      if (k <= 0) continue;
      // Only one function can be meant: it is called directly.
      if (n.first.second.size() == 1) if (auto f = numbers.back.find(std::to_string(*n.first.second.begin())); f != numbers.back.end()) {
        const string &g = f->second.begin()->first;
        auto c = it->second.calls.find(g); auto had = p.second.calls.find(g);
        if (c != it->second.calls.end() && c->second - (had == p.second.calls.end() ? 0 : had->second) >= k) { alone += k; continue; }
      }
      string t = show(p.first) + ": a virtual call of " + plainly(n.second[0]) + " at " + std::to_string(n.first.first) + ", which can come to " + std::to_string(n.first.second.size()) + " functions; Blood has at this place";
      bool any = false;
      for (auto &h : have) if (h.first.first == n.first.first) { any = true; t += " " + std::to_string(h.first.second.size()); }
      wrongly(t + (any ? "" : " nothing"));
    }
  }
  std::cout << "which class is asked for: " << count['c'] << " dynamic_cast, " << count['i'] << " typeid, " << count['t'] << " throw, "  << count['h'] << " handlers (" << behind << " more in Blood behind calls that never return), " << types.there.size() << " classes; " << methods << " virtual calls (" << alone << " of them direct, "
             << idle << " more only behind an exception that does not come, " << nobody << " for classes that have no object, " << pointers << " through pointers to members), " << filled << " places that put a table into an object, " << tableOf.there.size() << " tables with " << places << " entries (" << unused.size() << " more for classes that nobody uses), " << entries << " numbers in the functions that look them up, " << values << " in those for calls through pointers, " << begins_ << " global variables that begin with the same " << bytes << " bytes, " << looked << " uses of a global variable or of a function as a value (" << more << " more in Blood), " << kinds << " pairs of a class that is asked for and a class of an object (" << unsaid << " more of which these files do not say what the class is derived from): "
            << (bad ? std::to_string(bad) + " WRONG" : "all like in Clang's code") << "\n";
  return bad ? 1 : 0;
}
