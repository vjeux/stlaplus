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
//   clang++ -std=c++20 -O1 audit.cpp $(llvm-config --cxxflags --ldflags --libs core irreader support demangle) -o audit

#include "llvm/Demangle/Demangle.h"
#include "llvm/IR/Constants.h"
#include "llvm/IR/DebugInfoMetadata.h"
#include "llvm/IR/InstIterator.h"
#include "llvm/IR/Instructions.h"
#include "llvm/IR/LLVMContext.h"
#include "llvm/IR/Module.h"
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
};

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

int main(int argc, char **argv) {
  if (argc < 5) { std::cerr << "audit NAMES BLOOD-DIRECTORY SOURCE-DIRECTORY FILE.bc...\n"; return 2; }
  string root = string(argv[3]) + "/";
  // ---- names
  std::unordered_map<string, string> bloodName, kind;     // by C++ name
  std::unordered_map<string, std::vector<string>> keysOf; // by the part after the file name, for functions of one file only
  std::unordered_map<string, string> key;                 // by Blood name
  std::unordered_map<string, string> textOf;              // of a constant S_...
  std::unordered_map<string, string> inits;               // initializers of variables, and the source file that has them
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
  std::unordered_map<string, Does> cxx;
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
    for (auto &F : *M) {
      if (F.isDeclaration()) continue;
      string k = keyOf(&F, tu);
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
      for (auto &I : llvm::instructions(F)) {
        if (normal.count(I.getParent())) for (auto &op : I.operands()) texts(op.get(), d.texts);
        else { std::map<string, int> t; for (auto &op : I.operands()) texts(op.get(), t); for (auto &x : t) d.textsLate[x.first].insert(from[I.getParent()].begin(), from[I.getParent()].end()); }
        auto *B = llvm::dyn_cast<llvm::CallBase>(&I);
        if (!B) continue;
        auto *T = target(B->getCalledOperand());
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
  std::unordered_set<string> canFail, dispatchers, nothing;
  for (auto &f : files) {
    std::ifstream in(f);
    string l, name;
    while (std::getline(in, l)) {
      if (name.empty()) {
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
    for (size_t i = 0; i < t.size();) {
      if (t[i] == '"') { i++; while (i < t.size() && t[i] != '"') i += t[i] == '\\' ? 2 : 1; i++; continue; }
      if (t[i] == '\'') { size_t e = t[i + 1] == '\\' ? t.find('\'', i + 3) : i + 2; if (e < t.size() && t[e] == '\'') { i = e + 1; continue; } }
      if (!word(t[i])) { i++; continue; }
      size_t j = i;
      while (j < t.size() && word(t[j])) j++;
      string w = t.substr(i, j - i);
      if (w.compare(0, 2, "S_") == 0) if (auto x = textOf.find(w); x != textOf.end()) d.texts[x->second]++;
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
  // ---- the comparison
  long functions = 0, calls = 0, throws = 0, handlers = 0, indirect = 0, missing = 0, only = 0, unwinding = 0, needless = 0, resolved = 0, uses = 0, lostTexts = 0, needlessHandlers = 0, without = 0, tables = 0;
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
  std::cout << tables << " direct calls of virtual methods go through the table; " << without << " calls are left out because nobody uses the result and the function changes nothing\n";
  std::cout << missing << " places where Blood has fewer calls of a function, " << top.size() << " functions; " << lostTexts << " places without a text that Clang has\n";
  for (size_t i = 0; i < top.size() && i < 60; i++) std::cout << top[i].first << "\t" << top[i].second.substr(0, 230) << "\n";
  // The functions that are not ported: each has to stop the program with its name, and to do nothing else.
  std::ifstream stubs(string(argv[2]) + "/gen/absent.blood");
  const std::regex stops(R"(pub fn .* \{ rt\.absent\("[^"]+", mem\)(; (-?[0-9.]+[a-z0-9]*|false))? \})");
  int all = 0, wrong = 0;
  for (string l; std::getline(stubs, l);) if (l.compare(0, 7, "pub fn ") == 0) { all++; if (!std::regex_match(l, stops)) { wrong++; std::cout << "does more than stop: " << l << "\n"; } }
  std::cout << all << " functions that are not ported, " << all - wrong << " of them only stop the program with their name\n";
}
