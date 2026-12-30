// The second phase: puts the pieces of all C++ files together, finds out what each function needs, and writes Blood.
#include "link.h"
#include "ir.h"
#include <algorithm>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <functional>
#include <iostream>
#include <map>
#include <regex>
#include <set>
#include <sstream>
#include <unordered_map>

namespace fs = std::filesystem;
using std::map;
using std::set;
using std::string;
using std::to_string;
using std::vector;

namespace {

/// A piece of a function's text: plain, or a mark with arguments.
struct Node { char k = 0; string t; int a = -1, b = -1; vector<vector<Node>> args; };
using Nodes = vector<Node>;

struct Runtime { bool sp = false, fails = false, needs = false; int mem = 0; };

struct Func {
  ir::Fn f;
  Nodes body;
  bool fail = false, sp = false, needs = false;
  int mem = 0;
  string name;
  int origin = 0;                 // unit
  bool small = false;             // becomes part of its callers
  int cost = 0;                   // of a call, see `weight`
};

/// A function that finds out at run time which one to call.
struct Dispatch { string name; bool virt = false; int sym = -1, type = -1; vector<string> ptypes; string rtype; int thisAt = 0; struct Cand { int id; int sym; int64_t adj, ret; }; vector<Cand> cands; bool fail = false, sp = false, needs = false; int mem = 1; bool pure0 = false; };

struct Linker {
  string out, ns = "x", root, program = "a.out";
  vector<string> unitFiles, runtimeFiles;
  string absentFile, absentKeys;
  string namesFile;
  set<string> counted;       // counters of the arrays that are being built, where that can fail
  set<std::pair<const Func *, string>> arrived;   // marks of `--audit` that came through to the text            // where to list the functions that are not ported
  vector<std::pair<string, string>> sources;       // how a file is shown -> where it is

  vector<ir::Sym> syms;
  std::unordered_map<string, int> symIdx, recIdx, strIdx, constIdx, typeIdx, ftypeIdx;
  vector<ir::Rec> recs;
  vector<string> strings;
  vector<ir::Const> consts;
  vector<ir::TypeId> types;
  vector<ir::FType> ftypes;
  vector<Func> funcs;
  std::unordered_map<int, int> funcOf;             // symbol -> index in funcs
  vector<ir::Var> vars;
  std::unordered_map<int, int> varOf;
  vector<int> inits;                               // in the order of the files
  std::unordered_map<int, string> initIn;           // the file of the translator's results that each came from
  map<string, Runtime> runtime;
  map<int, Dispatch> virt, ptr;
  map<std::tuple<int, int64_t, int64_t>, int> ids; // numbers of functions
  vector<std::tuple<int, int64_t, int64_t>> byId;
  set<int> liveTables;                             // classes whose table is used
  set<int> taken;                                  // functions whose address is taken
  set<int> usedStrings, usedConsts, usedRecs, stubs;
  map<int, set<int>> usedFields;
  map<int, uint64_t> strAt, varAt, tableAt;
  uint64_t top = 20480; // see runtime/mem.blood

  [[noreturn]] void die(const string &s) { std::cerr << "link: " << s << std::endl; exit(1); }

  // ---------------------------------------------------------------- reading

  struct Maps { vector<int> sym, rec, str, con, type, ftype; };

  Nodes parse(const string &s, size_t &i, const Maps &m, bool inner) {
    Nodes r;
    string t;
    auto flush = [&] { if (!t.empty()) { Node n; n.t = t; r.push_back(n); t.clear(); } };
    while (i < s.size()) {
      char c = s[i];
      if (inner && (c == ir::SEP || c == ir::CLOSE)) break;
      if (c != ir::OPEN) { t += c; i++; continue; }
      flush();
      Node n;
      n.k = s[++i];
      i++;
      string p;
      while (s[i] != ir::SEP && s[i] != ir::CLOSE) p += s[i++];
      while (s[i] == ir::SEP) { i++; n.args.push_back(parse(s, i, m, true)); }
      i++;
      switch (n.k) {
        case 'C': case 'V': case 'F': case 'G': n.a = m.sym.at(stoi(p)); break;
        case 'P': n.a = m.ftype.at(stoi(p)); break;
        case 'S': n.a = m.str.at(stoi(p)); break;
        case 'K': case 'Z': case 'L': case 'W': n.a = m.rec.at(stoi(p)); break;
        case 'T': n.a = m.rec.at(stoi(p)); n.b = stoi(p.substr(p.find(';') + 1)); break;
        case 'O': { n.a = m.rec.at(stoi(p)); string f = p.substr(p.find(';') + 1); n.b = f[0] == 'b' ? -1 - stoi(f.substr(1)) : stoi(f); break; }
        case 'N': case 'A': n.a = m.con.at(stoi(p)); break;
        case 'I': n.a = m.type.at(stoi(p)); break;
        default: n.t = p;
      }
      r.push_back(n);
    }
    flush();
    return r;
  }
  Nodes parse(const string &s, const Maps &m) { size_t i = 0; return parse(s, i, m, false); }
  string remap(const string &s, const Maps &m) { return s.find(ir::OPEN) == string::npos ? s : plain(parse(s, m)); }
  /// Back to text with marks, now with numbers of the whole program.
  string plain(const Nodes &ns) {
    string r;
    for (auto &n : ns) {
      if (!n.k) { r += n.t; continue; }
      r += ir::OPEN; r += n.k; r += n.a >= 0 ? to_string(n.a) : n.t;
      for (auto &x : n.args) { r += ir::SEP; r += plain(x); }
      r += ir::CLOSE;
    }
    return r;
  }

  /// A type has a name from Clang's mangler, which is its key here, and one from Clang's printer. Each has to belong to one of the other,
  /// in all files together. Otherwise one class would count as two, and a `dynamic_cast` to it would find no object.
  std::unordered_map<string, string> textOf, keyOf;
  int mixups = 0;
  void mixed(const string &what) { std::cerr << "link: " << what << std::endl; mixups++; }
  void one(const string &key, const string &text, const string &file) {
    if (text.empty()) return;
    auto a = textOf.try_emplace(key, text), b = keyOf.try_emplace(text, key);
    if (a.first->second != text) mixed("the class " + key + " has two names, " + a.first->second + " and " + text + ", in " + file);
    if (b.first->second != key) mixed("two classes have the name " + text + ": " + b.first->second + " and " + key + ", in " + file);
  }

  void load(const string &file, int unit) {
    std::ifstream in(file, std::ios::binary);
    if (!in) die("cannot read " + file);
    std::stringstream ss;
    ss << in.rdbuf();
    string data = ss.str();
    ir::In i{data};
    ir::Unit u;
    ir::read(u, i);
    Maps m;
    m.rec.resize(u.recs.size());
    for (auto &r : u.recs) one(r.key, r.text, file);
    for (auto &t : u.types) one(t.key, t.text, file);
    for (size_t k = 0; k < u.recs.size(); k++) {
      auto r = recIdx.try_emplace(u.recs[k].key, recs.size());
      m.rec[k] = r.first->second;
      if (r.second) recs.emplace_back();
    }
    for (size_t k = 0; k < u.types.size(); k++) {
      auto r = typeIdx.try_emplace(u.types[k].key, types.size());
      m.type.push_back(r.first->second);
      if (r.second) { ir::TypeId t = u.types[k]; if (t.rec >= 0) t.rec = m.rec[t.rec]; types.push_back(t); }
    }
    Maps early = m;
    for (auto &t : u.ftypes) {
      auto r = ftypeIdx.try_emplace(t.key, ftypes.size());
      m.ftype.push_back(r.first->second);
      if (r.second) { ir::FType f = t; for (auto &p : f.ptypes) p = remap(p, early); f.rtype = remap(f.rtype, early); f.casts.clear(); ftypes.push_back(f); }
    }
    for (auto &s : u.syms) {
      auto r = symIdx.try_emplace(s.key, syms.size());
      m.sym.push_back(r.first->second);
      ir::Sym g = s;
      if (g.parent >= 0) g.parent = m.rec[g.parent];
      for (auto &p : g.ptypes) p = remap(p, early);
      g.rtype = remap(g.rtype, early);
      if (r.second) syms.push_back(g); else if (g.pure) syms[r.first->second].pure = true;
    }
    for (size_t i = 0; i < u.ftypes.size(); i++) {
      auto &casts = ftypes[m.ftype[i]].casts;
      for (int f : u.ftypes[i].casts) if (std::find(casts.begin(), casts.end(), m.sym[f]) == casts.end()) casts.push_back(m.sym[f]);
    }
    for (auto &s : u.strings) { auto r = strIdx.try_emplace(s, strings.size()); m.str.push_back(r.first->second); if (r.second) strings.push_back(s); }
    for (auto &c : u.consts) {
      auto r = constIdx.try_emplace(c.key, consts.size());
      m.con.push_back(r.first->second);
      if (r.second) consts.push_back(c); else if (consts[r.first->second].value != c.value) mixed("the constant " + c.key + " is " + consts[r.first->second].value + " and " + c.value + ", in " + file);
    }
    // A class that several files know has to be the same in all of them.
    auto shape = [](const ir::Rec &r) { string s = to_string(r.size) + " bytes"; for (auto &f : r.fields) s += ", " + f.name + " at " + to_string(f.offset); for (auto &b : r.bases) s += ", a base class at " + to_string(b.offset); return s; };
    for (size_t k = 0; k < u.recs.size(); k++) {
      ir::Rec r = u.recs[k];
      ir::Rec &g = recs[m.rec[k]];
      if (g.size && r.size && shape(g) != shape(r)) mixed("the class " + r.key + " has " + shape(g) + ", and " + shape(r) + " in " + file);
      if (g.key.empty() || (g.size == 0 && r.size) || (g.vtable.empty() && !r.vtable.empty())) {
        for (auto &b : r.bases) b.rec = m.rec[b.rec];
        for (auto &f : r.fields) { if (f.rec >= 0) f.rec = m.rec[f.rec]; f.type = remap(f.type, early); }
        for (auto &e : r.vtable) { if (e.kind == 1) e.sym = m.sym[e.sym]; if (e.kind == 2) e.sym = m.type[e.sym]; }
        for (auto &p : r.points) p.first.first = m.rec[p.first.first];
        g = r;
      }
    }
    for (auto &f : u.fns) {
      int s = m.sym[f.sym];
      if (funcOf.count(s) || instead.count(syms[s].name)) continue;
      funcOf[s] = funcs.size();
      Func g;
      g.f = f;
      g.f.sym = s;
      g.origin = unit;
      g.body = parse(f.body, m);
      for (auto &p : g.f.params) p.type = remap(p.type, early);
      g.f.ret = remap(f.ret, early);
      g.f.body.clear();
      funcs.push_back(std::move(g));
    }
    for (auto &v : u.vars) {
      int s = m.sym[v.sym];
      if (varOf.count(s)) continue;
      varOf[s] = vars.size();
      ir::Var g = v;
      g.sym = s;
      for (auto &r : g.relocs) r.target = r.kind == 'S' ? m.str[r.target] : m.sym[r.target];
      if (g.init >= 0) { g.init = m.sym[g.init]; inits.push_back(g.init); initIn[g.init] = std::filesystem::path(file).filename().string(); }
      vars.push_back(g);
    }
  }

  void loadRuntime(const string &file) {
    std::ifstream in(file);
    if (!in) die("cannot read " + file);
    static const std::regex sig(R"(pub fn ((?:c|rt)\.\w+)\((.*?)\)(?: -> [\w()]+)?((?: needs \{[^}]*\})?)((?: fails \{[^}]*\})?) *\{)");
    string l;
    while (std::getline(in, l)) {
      std::smatch m;
      if (!std::regex_search(l, m, sig)) continue;
      Runtime r;
      string ps = m[2];
      r.mem = ps.find("move mem: [u8]") != string::npos ? 2 : ps.find("mem: [u8]") != string::npos ? 1 : 0;
      r.sp = ps.find("sp: u64") != string::npos;
      r.needs = m[3].length() != 0;
      r.fails = m[4].length() != 0;
      runtime[m[1]] = r;
    }
  }

  // ---------------------------------------------------------------- what is used

  void walk(const Nodes &ns, const std::function<void(const Node &)> &g) { for (auto &n : ns) { if (n.k) g(n); for (auto &a : n.args) walk(a, g); } }

  /// The runtime's function for a C function without a body here.
  set<string> instead;  // functions for which the runtime has its own version
  const Runtime *external(int s, string &name) {
    if (funcOf.count(s)) return nullptr;
    if (syms[s].key == "_ZSt19uncaught_exceptionsv") name = "rt.uncaught";
    else if (syms[s].key == "_ZSt9terminatev") name = "rt.terminate_now";
    else if (instead.count(syms[s].name)) name = "rt." + syms[s].name;
    else {
      // The GNU C library calls some functions `__isoc23_strtol` and so on, depending on its version.
      name = syms[s].key;
      for (const char *w : {"__builtin_", "__isoc23_"}) if (name.compare(0, strlen(w), w) == 0) { name.erase(0, strlen(w)); break; }
      name = "c." + name;
    }
    auto it = runtime.find(name);
    return it == runtime.end() ? nullptr : &it->second;
  }

  int number(int s, int64_t adj, int64_t ret) {
    auto r = ids.try_emplace({s, adj, ret}, byId.size() + 1);
    if (r.second) byId.push_back({s, adj, ret});
    return r.first->second;
  }

  void collect() {
    for (auto &f : funcs) walk(f.body, [&](const Node &n) {
      switch (n.k) {
        case 'S': usedStrings.insert(n.a); break;
        case 'T': liveTables.insert(n.a); break;
        case 'F': taken.insert(n.a); break;
        case 'N': case 'A': usedConsts.insert(n.a); break;
        case 'V': virt[n.a]; break;
        case 'P': ptr[n.a]; break;
        case 'Z': case 'K': case 'L': case 'W': usedRecs.insert(n.a); break;
        case 'O': usedRecs.insert(n.a); usedFields[n.a].insert(n.b); break;
        case 'C': { string x; if (!funcOf.count(n.a) && !external(n.a, x)) stubs.insert(n.a); break; }
      }
    });
    for (auto &v : vars) for (auto &r : v.relocs) { if (r.kind == 'S') usedStrings.insert(r.target); if (r.kind == 'F') taken.insert(r.target); }
    for (auto &p : virt) {
      Dispatch &d = p.second;
      const ir::Sym &s = syms[p.first];
      d.virt = true;
      d.sym = p.first;
      d.ptypes = s.ptypes;
      d.rtype = s.rtype;
      d.thisAt = s.ptypes.size() && s.rtype.empty() && retInMemory(s) ? 1 : 0;
      for (int c : liveTables) {
        const ir::Rec &r = recs[c];
        set<uint64_t> seen;
        for (auto &q : r.points) {
          if (q.first.first != s.parent || !seen.insert(q.second).second) continue;
          size_t at = q.second + s.slot;
          if (at >= r.vtable.size()) die("table of " + r.name + " is too short for " + s.name);
          auto &e = r.vtable[at];
          if (e.kind == 3) continue;
          if (e.kind != 1) die("slot of " + s.name + " in " + r.name + " is not a function");
          int id = number(e.sym, e.thisAdj, e.retAdj);
          bool dup = false;
          for (auto &x : d.cands) dup |= x.id == id;
          if (!dup) d.cands.push_back({id, e.sym, e.thisAdj, e.retAdj});
          string x;
          if (!funcOf.count(e.sym) && !external(e.sym, x)) stubs.insert(e.sym);
        }
      }
      std::sort(d.cands.begin(), d.cands.end(), [](auto &a, auto &b) { return a.id < b.id; });
    }
    for (int s : taken) { number(s, 0, 0); string x; if (!funcOf.count(s) && !external(s, x)) stubs.insert(s); }
    for (auto &p : ptr) {
      Dispatch &d = p.second;
      d.type = p.first;
      d.ptypes = ftypes[p.first].ptypes;
      d.rtype = ftypes[p.first].rtype;
      for (int s : taken) if (!isDtor(s) && syms[s].type == ftypes[p.first].key && syms[s].parent < 0) d.cands.push_back({ids[{s, 0, 0}], s, 0, 0});
      // Methods through pointers to members, and functions made of lambdas.
      for (int s : ftypes[p.first].casts) if (taken.count(s) && syms[s].type != ftypes[p.first].key) d.cands.push_back({ids[{s, 0, 0}], s, 0, 0});
      for (int s : taken) if (!isDtor(s) && syms[s].type == ftypes[p.first].key && syms[s].parent >= 0) d.cands.push_back({ids[{s, 0, 0}], s, 0, 0});
      std::sort(d.cands.begin(), d.cands.end(), [](auto &a, auto &b) { return a.id < b.id; });
    }
    // Destructors of thrown and of static objects.
    Dispatch &d = ptr[-1];
    d.type = -1;
    d.ptypes = {"u64"};
    for (int s : taken) if (isDtor(s)) d.cands.push_back({ids[{s, 0, 0}], s, 0, 0});
    std::sort(d.cands.begin(), d.cands.end(), [](auto &a, auto &b) { return a.id < b.id; });
    // Tables also name functions that no call here can reach through them; they get numbers too.
    for (int c : liveTables) for (auto &e : recs[c].vtable) if (e.kind == 1) number(e.sym, e.thisAdj, e.retAdj);
  }
  bool isDtor(int s) { const string &n = syms[s].name; return n.size() > 5 && n.compare(n.size() - 5, 5, ".dtor") == 0; }
  bool retInMemory(const ir::Sym &s) { size_t n = s.ptypes.size(); (void)n; return s.rtype.empty() && memRet.count(&s - &syms[0]); }
  set<int> memRet;

  // ---------------------------------------------------------------- what each function needs

  struct Need { bool fail = false, sp = false, needs = false; int mem = 0; void operator|=(const Need &o) { fail |= o.fail; sp |= o.sp; needs |= o.needs; mem = std::max(mem, o.mem); } };

  Need callee(int s) {
    auto it = funcOf.find(s);
    if (it != funcOf.end()) { Func &f = funcs[it->second]; return {f.fail, f.sp, f.needs, f.mem}; }
    string x;
    if (auto *r = external(s, x)) return {r->fails, r->sp, r->needs, r->mem};
    return stubNeed;
  }
  Need stubNeed{false, false, true, 1};
  Need runtimeNeed(const string &n) {
    auto it = runtime.find(n);
    if (it == runtime.end()) die("no function " + n + " in the runtime");
    return {it->second.fails, it->second.sp, it->second.needs, it->second.mem};
  }
  Need dispatch(const Dispatch &d) { return {d.fail, d.sp, d.needs, d.mem}; }

  /// Whether a text changes the memory, as a call or within a block.
  static bool changes(const string &s) { for (const char *w : {"mut mem", "mem.set_", "mem.copy_object(", "mem.zero("}) if (s.find(w) != string::npos) return true; return false; }
  static bool writes(const string &op) { return op.compare(0, 4, "set_") == 0 || op == "copy_object" || op == "zero"; }

  Need need(const Nodes &ns) {
    Need r;
    for (auto &n : ns) {
      switch (n.k) {
        case 0: break;
        case 'C': r |= callee(n.a); break;
        case 'V': r |= dispatch(virt[n.a]); break;
        case 'P': r |= dispatch(ptr[n.a]); break;
        case 'R': r |= runtimeNeed(n.t); break;
        case 'J': r.fail = n.a < 0; r.mem = std::max(r.mem, r.fail ? 2 : 1); r.needs = true; break;
        case 'L': r.mem = std::max(r.mem, 1); break;
        case 'W': r.mem = 2; break;
        case 'M': r.mem = std::max(r.mem, writes(n.t) ? 2 : 1); break;
        case 'Y': {
          Need b = need(n.args[0]), h = need(n.args[1]);
          bool f = b.fail;
          b.fail = false;
          r |= b;
          if (f) r |= h;
          continue;
        }
        case 'E': { Need b = need(n.args[0]); b.fail = false; if (false) r |= b; r.mem = std::max(r.mem, b.mem); r.sp |= b.sp; r.needs |= b.needs; continue; }
        case 'Q': { Need b = need(n.args[1]); if (b.fail) r |= need(n.args[0]); r |= b; continue; }
        case 'X': { Need b = need(n.args[1]); if (b.fail) r |= need(n.args[0]); r |= b; continue; }
        default: break;
      }
      for (auto &a : n.args) r |= need(a);
    }
    return r;
  }

  /// Functions up to this weight become part of their callers. With more the program gets longer but not quicker: what
  /// it loses in the processor's instruction cache is as much as what it gains.
  static constexpr int SMALL = 8;
  /// How much a function does, roughly in instructions, with the small functions that it calls and that become part of it.
  int weight(const Nodes &ns) {
    int n = 0;
    for (auto &x : ns) {
      if (!x.k) {
        if (x.t.find("while ") != string::npos || x.t.find("loop {") != string::npos) return 1000;
        n += std::count(x.t.begin(), x.t.end(), '\n');
      }
      if (x.k == 'C') {
        auto it = funcOf.find(x.a);
        n += it == funcOf.end() ? 3 : smallWeight(it->second);
      } else n += x.k == 'M' ? 1 : x.k == 'L' || x.k == 'W' ? 2 : x.k == 'V' || x.k == 'P' ? 6 : 0;
      for (auto &a : x.args) n += weight(a);
      if (n >= 1000) return 1000;
    }
    return n;
  }
  /// Marks a function when it is small, and says what a call of it costs. One that calls itself, also through others, is not small.
  int smallWeight(int i) {
    Func &f = funcs[i];
    if (f.cost < 0) f.cost = 3;  // calls itself
    if (!f.cost) {
      f.cost = -1;
      int n = weight(f.body);
      if (f.cost < 0 && n <= SMALL) f.small = true, f.cost = std::max(n, 1);
      else f.cost = 3;
    }
    return f.cost;
  }

  /// Functions of the program in which an exception stops it, because it cannot happen there; the configuration names them.
  set<string> stops;
  void stopInstead(Nodes &ns, int f) {
    for (auto &n : ns) {
      if (n.k == 'J') n.a = f;
      for (auto &a : n.args) stopInstead(a, f);
    }
  }

  void analyze() {
    for (auto &f : funcs) {
      const string &n = syms[f.f.sym].name;
      size_t p = n.rfind('.');
      if (stops.count(p == string::npos ? n : n.substr(p + 1))) stopInstead(f.body, f.f.sym);
    }
    for (size_t i = 0; i < funcs.size(); i++) smallWeight(i);
    for (auto &f : funcs) { f.mem = f.f.mem & ir::MEM_WRITE ? 2 : f.f.mem ? 1 : 0; f.sp = f.f.frame > 0; }
    bool changed = true;
    while (changed) {
      changed = false;
      for (auto &f : funcs) {
        Need n = need(f.body);
        if (f.f.noexcept_) n.fail = false;
        if (n.fail != f.fail && n.fail) { f.fail = true; changed = true; }
        if (n.sp && !f.sp) { f.sp = true; changed = true; }
        if (n.needs && !f.needs) { f.needs = true; changed = true; }
        if (n.mem > f.mem) { f.mem = n.mem; changed = true; }
      }
      auto step = [&](Dispatch &d) {
        Need n;
        for (auto &c : d.cands) n |= callee(c.sym);
        n.mem = std::max(n.mem, 1);
        n.needs = true;
        if (d.type == -1 && !d.virt) n.fail = false;
        if ((n.fail && !d.fail) || (n.sp && !d.sp) || (n.needs && !d.needs) || n.mem > d.mem) changed = true;
        d.fail |= n.fail; d.sp |= n.sp; d.needs |= n.needs; d.mem = std::max(d.mem, n.mem);
      };
      for (auto &p : virt) step(p.second);
      for (auto &p : ptr) step(p.second);
    }
    for (auto &f : funcs) if (f.f.value && (f.mem || f.sp || f.fail || f.needs)) die("function without memory needs some: " + syms[f.f.sym].name);
  }

  // ---------------------------------------------------------------- names

  set<string> names;
  std::unordered_map<int, string> symName;
  static string hash(const string &s) { uint64_t h = 1469598103934665603ull; for (unsigned char c : s) h = (h ^ c) * 1099511628211ull; char b[20]; snprintf(b, sizeof b, "%08x", unsigned(h ^ h >> 32)); return b; }
  string shorten(const string &n, const string &key) { return n.size() <= 110 ? n : n.substr(0, 92) + "_" + hash(key); }
  string unique(string n, const string &key) {
    n = shorten(n, key);
    if (names.insert(n).second) return n;
    for (int i = 2;; i++) { string m = n + "_" + to_string(i); if (names.insert(m).second) return m; }
  }

  map<int, string> recName, constName, strName;

  void nameAll() {
    // The parameters of the functions in gen/dispatch.blood that call others: no function has one of these names.
    names.insert("f");
    for (int k = 0; k < 40; k++) names.insert("a" + to_string(k));
    for (auto &r : runtime) names.insert(r.first);
    // Classes first, by their place in the source.
    vector<int> rs(usedRecs.begin(), usedRecs.end());
    std::sort(rs.begin(), rs.end(), [&](int a, int b) { return std::tie(recs[a].file, recs[a].offset, recs[a].key) < std::tie(recs[b].file, recs[b].offset, recs[b].key); });
    for (int r : rs) recName[r] = unique(recs[r].name, recs[r].key);
    for (int r : rs) {
      names.insert(recName[r] + ".sizeof");
      // The functions that read and write a class that is a value in Blood are called `ld`, `st` and `zero`.
      if (recs[r].value == 2) for (const char *n : {".ld", ".st", ".zero"}) unique(recName[r] + n, recs[r].key + n);
      for (int f : usedFields[r]) fieldNames[{r, f}] = unique(recName[r] + "." + (f < 0 ? "base_" + lastPart(recs[recs[r].bases[-1 - f].rec].name) : recs[r].fields[f].name), recs[r].key + to_string(f));
    }
    map<string, vector<int>> same;
    vector<int> all;
    for (auto &f : funcs) all.push_back(f.f.sym);
    for (int s : stubs) all.push_back(s);
    for (int s : all) same[base(s)].push_back(s);
    for (auto &p : same) {
      auto &v = p.second;
      std::sort(v.begin(), v.end(), [&](int a, int b) { auto k = [&](int s) { auto it = funcOf.find(s); return it == funcOf.end() ? std::make_tuple(syms[s].file, 0u, syms[s].key) : std::make_tuple(funcs[it->second].f.file, funcs[it->second].f.offset, syms[s].key); }; return k(a) < k(b); });
      for (int s : v) symName[s] = unique(v.size() == 1 ? p.first : p.first + syms[s].suffix, syms[s].key);
    }
    for (int c : usedConsts) constName[c] = unique(consts[c].name, consts[c].key);
    for (auto &v : vars) symName[v.sym] = unique(syms[v.sym].name, syms[v.sym].key);
  }
  /// The name of a member starts with the name its class got here.
  string base(int s) {
    const ir::Sym &y = syms[s];
    if (y.parent >= 0) {
      auto it = recName.find(y.parent);
      const string &old = recs[y.parent].name;
      if (it != recName.end() && it->second != old && y.name.compare(0, old.size(), old) == 0) return it->second + y.name.substr(old.size());
    }
    return y.name;
  }
  map<std::pair<int, int>, string> fieldNames;
  string fieldName(int r, int f) { return fieldNames.at({r, f}); }
  static string lastPart(const string &s) { size_t p = s.rfind('.'); return p == string::npos ? s : s.substr(p + 1); }

  static string stringName(const string &s, const string &key) {
    string r = "S_";
    for (char c : s) { if (r.size() > 34) break; if (isalnum((unsigned char)c)) r += c; else if (r.back() != '_') r += '_'; }
    while (r.back() == '_' && r.size() > 2) r.pop_back();
    if (r == "S_") r += "x";
    return r + "_" + hash(key).substr(0, 4);
  }

  // ---------------------------------------------------------------- the static part of memory

  void place() {
    auto align = [&](uint64_t a) { top = (top + a - 1) / a * a; };
    vector<int> ss(usedStrings.begin(), usedStrings.end());
    for (int s : ss) { strAt[s] = top; top += strings[s].size(); strName[s] = unique(stringName(strings[s], strings[s]), strings[s]); }
    align(16);
    for (int c : liveTables) { tableAt[c] = top; top += 8 * recs[c].vtable.size(); }
    align(16);
    // Variables without a definition: the C library's, or ones that are not ported.
    static const map<string, uint64_t> c = {{"stdin", 16400}, {"stdout", 16408}, {"stderr", 16416}, {"environ", 16424}};
    std::set<int> need;
    for (auto &f : funcs) walk(f.body, [&](const Node &n) { if (n.k == 'G' && !varOf.count(n.a)) need.insert(n.a); });
    for (auto &v : vars) for (auto &r : v.relocs) if (r.kind == 'G' && !varOf.count(r.target)) need.insert(r.target);
    for (int s : need) {
      auto it = c.find(syms[s].key);
      if (it == c.end()) { std::cerr << "variable without a definition: " << syms[s].name << std::endl; varAt[s] = top; top += 64; } else varAt[s] = it->second;
      if (!symName.count(s)) symName[s] = unique(syms[s].name, syms[s].key);
      externs.push_back(s);
    }
    for (auto &v : vars) { align(std::max<uint64_t>(v.align, 1)); varAt[v.sym] = top; top += std::max<uint64_t>(v.size, 1); }
    align(4096);
  }
  vector<int> externs;

  // ---------------------------------------------------------------- text

  struct Ctx { const Func *f; string sp; };

  string hidden(const Need &n, const Ctx &x, bool first) {
    string s;
    if (n.mem) { s += (first ? "" : ", ") + string(n.mem == 2 ? "mut mem" : "mem"); first = false; }
    if (n.sp) s += (first ? "" : ", ") + x.sp;
    return s;
  }
  /// How a function is called from another one. In `A.f`, Blood takes `f` for the function itself.
  string from(const string &name, const Ctx &x) {
    if (!x.f || name.find('.') != string::npos) return name;
    return lastPart(symName.at(x.f->f.sym)) == name ? ns + "." + name : name;
  }
  string call(const string &name0, const Node &n, const Need &d, const Ctx &x) {
    string name = from(name0, x), s = name + "(";
    for (size_t i = 0; i < n.args.size(); i++) s += (i ? ", " : "") + text(n.args[i], x);
    return s + hidden(d, x, n.args.empty()) + ")" + (d.fail ? "?" : "");
  }

  string text(const Nodes &ns, const Ctx &x) {
    string s;
    for (auto &n : ns) switch (n.k) {
      case 0: s += n.t; break;
      case 'C': {
        string e;
        if (external(n.a, e)) s += call(e, n, callee(n.a), x); else s += call(symName.at(n.a), n, callee(n.a), x);
        break;
      }
      case 'V': {
        Dispatch &d = virt[n.a];
        if (d.cands.size() == 1 && d.cands[0].adj == 0 && d.cands[0].ret == 0) { s += call(symName.at(d.cands[0].sym), n, callee(d.cands[0].sym), x); break; }
        s += call(d.name, n, dispatch(d), x);
        break;
      }
      case 'P': s += call(ptr[n.a].name, n, dispatch(ptr[n.a]), x); break;
      case 'R': s += call(n.t, n, runtimeNeed(n.t), x); break;
      case 'F': s += "F_" + symName.at(n.a); break;
      case 'G': s += symName.at(n.a); break;
      case 'S': s += strName.at(n.a); break;
      case 'T': s += "T_" + recName1(n.a) + (n.b ? " + " + to_string(8 * n.b) : ""); break;
      case 'K': s += recName1(n.a); break;
      case 'Z': s += recName1(n.a) + ".sizeof"; break;
      case 'O': if (tagging) { s += '\1'; placeOf[fieldName(n.a, n.b)] = place(n.a, n.b); } s += fieldName(n.a, n.b); break;
      case 'N': s += constName.at(n.a); break;
      case '#': arrived.insert({x.f, n.t}); break;
      case 'A': { const string &c = constName.at(n.a); s += (c.find('.') == string::npos && islower((unsigned char)c[0]) ? this->ns + "." : string()) + c; break; }
      case 'I': s += to_string(n.a + 1); break;
      case 'L': s += recName1(n.a) + ".ld(" + text(n.args[0], x) + ", mem)"; break;
      case 'W': s += recName1(n.a) + ".st(" + text(n.args[0], x) + ", " + text(n.args[1], x) + ", mut mem)"; break;
      case 'M': {
        // The memory is lent to the operation before its operands are computed. If one of them changes memory, it comes first.
        vector<string> a;
        bool first = false;
        const string &op = n.t;
        size_t start = op.compare(0, 4, "set_") == 0 ? 4 : 0;
        bool scalar = op != "copy_object" && op != "zero", bits = op.compare(start, 5, "bits_") == 0;
        int outer = tagging;
        for (auto &y : n.args) { tagging = scalar && a.empty(); a.push_back(text(y, x)); first |= changes(a.back()); }
        tagging = outer;
        string at;
        if (scalar) at = splitPlace(a[0]);
        if (scalar && at.empty() && (start || bits)) at = "0";
        static const char *const names[] = {"p", "v", "w", "n"};
        string lets, l;
        auto early = [&](size_t i) { return first && a[i].find("mem") != string::npos; };
        for (size_t i = 0; i < a.size(); i++) {
          string n = i < 4 ? names[i] : "x" + to_string(i);
          if (early(i)) {
            // What comes after must not use a variable of this name.
            auto used = [&](const string &n) { for (size_t j = 0; j < a.size(); j++) if ((j > i || !early(j)) && hasWord(a[j], n)) return true; return false; };
            for (int k = 1; used(n); k++) n = names[i % 4] + to_string(k);
            lets += "let " + n + " = " + a[i] + "; ";
          }
          l += (i ? ", " : "") + (early(i) ? n : a[i]);
          if (!i && !at.empty()) l += ", " + at;
        }
        l = "mem." + n.t + "(" + l + ")";
        s += !first ? l : writes(n.t) ? "{ " + lets + l + " }" : "({ " + lets + l + " })";
        break;
      }
      case 'J': s += n.a >= 0 ? "rt.absent(\"an exception in " + symName.at(n.a) + "\", mem)" : text(n.args[0], x); break;
      case 'E': if (x.f && (x.f->fail || need(x.f->body).fail)) s += text(n.args[0], x); break;
      case 'Q': if (need(n.args[1]).fail) s += "{ errdefer " + text(n.args[0], x) + "; " + text(n.args[1], x) + " }"; else s += text(n.args[1], x); break;
      case 'X': {
        bool f = need(n.args[1]).fail;
        if (f && !n.t.empty()) counted.insert(n.t);
        s += (f ? text(n.args[0], x) : string()) + text(n.args[1], x) + (f ? text(n.args[2], x) : string());
        counted.erase(n.t);
        break;
      }
      case 'U': if (counted.count(n.t)) s += text(n.args[0], x); break;
      case 'Y': {
        size_t p = n.t.find(';');
        string pad = n.t.substr(0, p), e = n.t.substr(p + 1);
        string b = text(n.args[0], x);
        if (need(n.args[0]).fail) s += pad + "try {\n" + b + pad + "} catch { Ex { v: " + e + " } => {\n" + text(n.args[1], x) + pad + "} }";
        else s += pad + "{\n" + b + pad + "}";
        break;
      }
      default: die(string("mark ") + n.k);
    }
    return s;
  }
  string recName1(int r) { auto it = recName.find(r); if (it != recName.end()) return it->second; return recName[r] = unique(recs[r].name, recs[r].key); }

  uint64_t place(int r, int f) { return f < 0 ? recs[r].bases[-1 - f].offset : recs[r].fields[f].offset; }
  std::unordered_map<string, uint64_t> placeOf;
  int tagging = 0;                          // places of fields get a mark in front, so that `splitPlace` knows them
  /// Takes the constant part off the end of an address: the place of the field in its object.
  /// Places from 64 KB on stay in the address, see BEHIND in runtime/mem.blood.
  string splitPlace(string &a) {
    string at;
    uint64_t sum = 0;
    auto clean = [](string s) { s.erase(std::remove(s.begin(), s.end(), '\1'), s.end()); return s; };
    while (true) {
      int d = 0;
      size_t plus = string::npos;
      bool other = false;
      for (size_t i = 0; i < a.size(); i++) {
        char c = a[i];
        if (c == '(' || c == '[' || c == '{') d++;
        else if (c == ')' || c == ']' || c == '}') d--;
        else if (!d && c == ' ') {
          if (a.compare(i, 3, " + ") == 0) plus = i;
          else if (a.compare(i, 3, " - ") != 0 && a.compare(i, 3, " * ") != 0 && a.compare(i, 3, " / ") != 0 && a.compare(i, 3, " % ") != 0 && !(i && strchr("+-*/%", a[i - 1]))) other = true;
        }
      }
      if (other || plus == string::npos) break;
      string t = a.substr(plus + 3);
      bool number = t.size() <= 4 && t.find_first_not_of("0123456789") == string::npos;
      bool field = t[0] == '\1' && t.find_first_of(" ()[]{},", 1) == string::npos;
      if (!number && !field) break;
      sum += number ? std::stoull(t) : placeOf.at(t.substr(1));
      if (sum > 65536 - 16) break;
      at = clean(t) + (at.empty() ? "" : " + " + at);
      a.erase(plus);
    }
    a = clean(a);
    return at;
  }

  static bool hasWord(const string &s, const string &w) {
    auto part = [](char c) { return isalnum((unsigned char)c) || c == '_' || c == '.'; };
    for (size_t i = s.find(w); i != string::npos; i = s.find(w, i + 1)) if ((!i || !part(s[i - 1])) && (i + w.size() >= s.size() || !part(s[i + w.size()]) || s[i + w.size()] == '.')) return true;
    return false;
  }

  static string dropEmpty(const string &s) {
    string r;
    size_t i = 0;
    while (i < s.size()) { size_t j = s.find('\n', i); if (j == string::npos) j = s.size(); if (s.find_first_not_of(' ', i) < j) r += s.substr(i, j - i) + "\n"; i = j + 1; }
    return r;
  }
  string ty(const string &t) { if (t.find(ir::OPEN) == string::npos) return t; Ctx x{nullptr, ""}; Maps m; for (size_t i = 0; i < recs.size(); i++) m.rec.push_back(i); return text(parse(t, m), x); }

  string rowOf(const Need &n) { return string(n.needs ? " needs { Os }" : "") + (n.fail ? " fails { Ex }" : ""); }
  string signature(const string &name, const vector<ir::Param> &ps, const Need &n, const string &ret) {
    string s = "pub fn " + name + "(";
    bool first = true;
    for (auto &p : ps) { s += (first ? "" : ", ") + p.name + ": " + ty(p.type); first = false; }
    if (n.mem) { s += (first ? "" : ", ") + string(n.mem == 2 ? "mut mem: [u8]" : "mem: [u8]"); first = false; }
    if (n.sp) s += (first ? "" : ", ") + string("sp: u64");
    return s + ")" + (ret.empty() ? "" : " -> " + ty(ret)) + rowOf(n);
  }

  string function(Func &f) {
    Ctx x{&f, f.f.frame ? "fp" : "sp"};
    string b = dropEmpty(text(f.body, x));
    if (f.f.noexcept_ && need(f.body).fail) {
      string t = "    try {\n";
      std::istringstream in(b);
      string l;
      while (std::getline(in, l)) t += "    " + l + "\n";
      b = t + "    } catch { Ex { v } => { rt.terminate(v, mem) } }\n";
      if (!f.f.ret.empty()) b += "    return " + zero(f.f.ret) + "\n";
      f.mem = std::max(f.mem, 1);
      f.needs = true;
    }
    string attr;
    if (f.f.value || f.small) attr = "@inline(always) ";
    else if (f.f.inline_ && b.size() < 1200) attr = "@inline ";
    string s = attr + "@overflow(wrap) " + signature(symName.at(f.f.sym), f.f.params, {f.fail, f.sp, f.needs, f.mem}, f.f.ret) + " {\n";
    if (f.f.frame) s += "    let fp = sp - " + to_string(f.f.frame) + "\n";
    return s + b + "}\n";
  }
  string zero(const string &t) { return t == "bool" ? "false" : t[0] == 'f' ? "0.0" : t.find(ir::OPEN) != string::npos ? ty(t) + ".zero" : "0"; }

  // ---------------------------------------------------------------- output

  struct Item { uint32_t at, order; string text; };
  map<string, vector<Item>> files;
  map<string, vector<std::pair<uint32_t, uint32_t>>> covered;

  void put(const string &file, uint32_t at, uint32_t order, const string &t) { files[file].push_back({at, order, t}); }

  void record(int r) {
    const ir::Rec &c = recs[r];
    string s = "// " + c.kind + " " + recName[r] + "\n";
    if (c.value == 2) {
      s += "@derive(Copy, Eq) pub struct " + recName[r] + " { ";
      string ld, st, z;
      for (size_t i = 0; i < c.fields.size(); i++) {
        auto &f = c.fields[i];
        bool nested = f.rec >= 0 && recs[f.rec].value == 2;
        string t = ty(f.type);
        s += (i ? ", " : "") + string("pub ") + f.name + ": " + t;
        string a = f.offset ? "a + " + to_string(f.offset) : "a", b = f.offset ? "a, " + to_string(f.offset) : "a";
        ld += (i ? ", " : "") + f.name + ": " + (nested ? t + ".ld(" + a + ", mem)" : "mem." + t + "(" + b + ")");
        st += (i ? "; " : "") + (nested ? t + ".st(" + a + ", v." + f.name + ", mut mem)" : "mem.set_" + t + "(" + (f.offset ? b : "a, 0") + ", v." + f.name + ")");
        z += (i ? ", " : "") + f.name + ": " + (nested ? t + ".zero" : t == "bool" ? "false" : t[0] == 'f' ? "0.0" : "0");
      }
      s += " }\n";
      s += "@inline(always) @overflow(wrap) pub fn " + recName[r] + ".ld(a: u64, mem: [u8]) -> " + recName[r] + " { " + recName[r] + " { " + ld + " } }\n";
      s += "@inline(always) @overflow(wrap) pub fn " + recName[r] + ".st(a: u64, v: " + recName[r] + ", mut mem: [u8]) { " + st + " }\n";
      s += "pub const " + recName[r] + ".zero: " + recName[r] + " = " + recName[r] + " { " + z + " }\n";
    }
    if (c.size) s += "pub const " + recName[r] + ".sizeof: u64 = " + to_string(c.size) + "\n";
    for (int f : usedFields[r]) {
      uint64_t o = f < 0 ? c.bases[-1 - f].offset : c.fields[f].offset;
      s += "pub const " + fieldName(r, f) + ": u64 = " + to_string(o) + (f >= 0 ? "  // " + ty(c.fields[f].type) : "") + "\n";
    }
    put(c.file, c.offset, 0, s);
  }

  static string clean(string s) { for (char &c : s) if ((unsigned char)c >= 128 || (c < 32 && c != '\n')) c = c == '\t' ? ' ' : '?'; return s; }

  /// Comments between functions, from the original file.
  void comments(const string &shown, vector<Item> &items) {
    string path;
    for (auto &d : sources) if (shown.compare(0, d.first.size(), d.first) == 0) { path = d.second + shown.substr(d.first.size()); break; }
    std::ifstream in(path, std::ios::binary);
    if (path.empty() || !in) return;
    std::stringstream ss;
    ss << in.rdbuf();
    string s = ss.str();
    auto &cov = covered[shown];
    auto inside = [&](size_t i) { for (auto &c : cov) if (i >= c.first && i < c.second) return true; return false; };
    size_t i = 0;
    while (i < s.size()) {
      char c = s[i];
      if (c == '"' || c == '\'') {
        if (c == '\'' && i && isalnum((unsigned char)s[i - 1]) && i + 1 < s.size() && isalnum((unsigned char)s[i + 1])) { i++; continue; }   // 1'000
        size_t j = i + 1;
        while (j < s.size() && s[j] != c && s[j] != '\n') { if (s[j] == '\\') j++; j++; }
        i = j + 1;
        continue;
      }
      if (c == '/' && i + 1 < s.size() && (s[i + 1] == '/' || s[i + 1] == '*')) {
        size_t j = s[i + 1] == '/' ? s.find('\n', i) : s.find("*/", i + 2);
        if (j == string::npos) j = s.size(); else if (s[i + 1] == '*') j += 2;
        if (!inside(i)) {
          string t = s.substr(i, j - i), o;
          bool block = t[1] == '*';
          if (block) t = t.substr(2, t.size() - 4); else t = t.substr(2);
          std::istringstream ls(t);
          string l;
          bool first = true;
          while (std::getline(ls, l)) {
            while (!l.empty() && isspace((unsigned char)l.back())) l.pop_back();
            size_t k = l.find_first_not_of(" \t");
            if (block && k != string::npos && l[k] == '*' && !first) l = l.substr(k + 1);
            if (first) { k = 0; while (k < l.size() && (l[k] == '/' || l[k] == '*' || l[k] == '!')) k++; l = l.substr(k); }
            if (!l.empty() && l[0] != ' ') l = " " + l;
            if (!(block && l.empty() && first)) o += "//" + clean(l) + "\n";
            first = false;
          }
          while (o.size() >= 3 && o.compare(o.size() - 3, 3, "//\n") == 0 && block) o.resize(o.size() - 3);
          if (!o.empty()) items.push_back({uint32_t(i), 0, o});
        }
        i = j;
        continue;
      }
      i++;
    }
  }

  static string quote(const string &b) {
    string r;
    char h[8];
    for (unsigned char c : b) {
      if (c == '"' || c == '\\') { r += '\\'; r += char(c); }
      else if (c == '\n') r += "\\n"; else if (c == '\t') r += "\\t"; else if (c == '\r') r += "\\r";
      else if (c >= 32 && c < 127) r += char(c);
      else { snprintf(h, sizeof h, "\\x%02x", c); r += h; }
    }
    return r;
  }

  /// The memory goes from function to function as a slice by value. In the texts up to here, `mut mem` says that a call changes it.
  static string byValue(const string &s) {
    static const string W = "mut mem", P = ": [u8]";
    string t;
    size_t i = 0;
    for (size_t at; (at = s.find(W, i)) != string::npos; i = at + W.size()) t.append(s, i, at - i).append(s.compare(at + W.size(), P.size(), P) == 0 ? "move mem" : "mem");
    return t.append(s, i);
  }

  /// How much the program does, for a limit that does not depend on the clock. The configuration names a variable of the program with a number, and what
  /// each round of a loop and each call of a function that calls itself adds to it. A loop that calls nothing with the memory only moves numbers around, and
  /// whoever allocated them was counted. The program looks at the variable itself.
  string countsAs;
  vector<string> uncounted;
  string countRounds(const string &name, const string &t) {
    if (countsAs.empty() || name.compare(0, 8, "runtime/") == 0) return t;
    for (auto &d : uncounted) if (name.compare(0, d.size(), d) == 0) return t;
    vector<string> in, o;
    { std::istringstream is(t); string l; while (std::getline(is, l)) in.push_back(l); }
    auto word = [](char c) { return isalnum((unsigned char)c) || c == '_' || c == '.'; };
    // Whether a line calls something with the memory. A line that begins with `mem.` only writes to it.
    auto calls = [](const string &l) {
      size_t k = l.find_first_not_of(' ');
      if (k == string::npos || l.compare(k, 4, "mem.") == 0) return false;
      for (const char *e : {", mem)", ", mem, sp)", ", mem, fp)"}) if (l.find(e) != string::npos) return true;
      return false;
    };
    bool writes = false;
    size_t body = 0;
    string f;
    auto close = [&] {
      if (body && !f.empty()) {
        bool itself = false;
        for (size_t i = body; i < o.size() && !itself; i++)
          for (size_t p = 0; (p = o[i].find(f + "(", p)) != string::npos; p++) if (!p || !word(o[i][p - 1])) { itself = true; break; }
        if (itself) o.insert(o.begin() + body, "    " + countsAs);
      }
      body = 0;
    };
    for (size_t i = 0; i < in.size(); i++) {
      const string &l = in[i];
      size_t k = l[0] == ' ' || l[0] == '/' || l[0] == '}' ? string::npos : l.find("fn ");
      o.push_back(l);
      if (k != string::npos && (!k || l[k - 1] == ' ') && l.find('(', k) != string::npos) {
        o.pop_back(); close(); o.push_back(l);
        f = l.substr(k + 3, l.find('(', k) - k - 3);
        writes = l.find("move mem: [u8]") != string::npos;
        if (writes && l.back() == '{') body = o.size();
        continue;
      }
      if (!writes || l.empty() || l.back() != '{') continue;
      size_t at = l.find_first_not_of(' '), c = l.find(": ", at), from = at;
      if (c != string::npos && std::all_of(l.begin() + at, l.begin() + c, [](char x) { return isalnum((unsigned char)x) || x == '_'; })) from = c + 2;
      if (l.compare(from, string::npos, "loop {") != 0 && !(l.compare(from, 6, "while ") == 0 && l[l.size() - 2] == ' ')) continue;
      bool any = false;
      for (size_t j = i + 1; j < in.size() && !any; j++) {
        size_t a = in[j].find_first_not_of(' ');
        if (a != string::npos && a <= at && in[j][a] == '}') break;
        any = calls(in[j]);
      }
      if (any) o.push_back(string(at + 4, ' ') + countsAs);
    }
    close();
    string r;
    r.reserve(t.size() + t.size() / 8);
    for (auto &l : o) r += l + "\n";
    return r;
  }

  /// The C library, C++'s library and the runtime have names such as `c.malloc`, `cxx.string` and `rt.run`. Where they are defined, the namespace comes first: Blood would take them for names of the whole program, and two such
  /// programs can be parts of one. Where they are used they stay short.
  string withNamespace(const string &t) {
    string r;
    r.reserve(t.size() + t.size() / 16);
    for (size_t b = 0; b < t.size();) {
      size_t e = t.find('\n', b), p = b;
      if (e == string::npos) e = t.size();
      auto word = [&](const char *w) { size_t n = std::strlen(w); if (t.compare(p, n, w)) return false; p += n; return true; };
      while (p < e && t[p] == '@') {
        while (p < e && t[p] != ' ' && t[p] != '(') p++;
        if (p < e && t[p] == '(') p = std::min(e, t.find(')', p) + 1);
        while (p < e && t[p] == ' ') p++;
      }
      word("pub ");
      if (word("fn ") || word("const ") || word("struct ") || word("enum ")) for (const char *k : {"c.", "rt.", "cxx."}) if (!t.compare(p, std::strlen(k), k)) { r.append(t, b, p - b); r += ns + "."; b = p; break; }
      r.append(t, b, e + 1 - b);
      b = e + 1;
    }
    return r;
  }
  void writeFile(const string &name, const string &internal) {
    const string t = withNamespace(name.compare(0, 8, "runtime/") == 0 ? internal : countRounds(name, byValue(internal)));
    fs::path p = fs::path(out) / name;
    fs::create_directories(p.parent_path());
    // Files that did not change keep their time.
    { std::ifstream in(p, std::ios::binary); if (in) { std::stringstream ss; ss << in.rdbuf(); if (ss.str() == t) { written.insert(p.lexically_normal().string()); return; } } }
    std::ofstream f(p, std::ios::binary);
    f << t;
    written.insert(p.lexically_normal().string());
  }
  set<string> written;

  void emitAll() {
    for (auto &p : virt) p.second.name = unique(symName.count(p.first) ? symName[p.first] + ".v" : base(p.first) + ".v", syms[p.first].key + "v");
    int k = 0;
    for (auto &p : ptr) p.second.name = p.first < 0 ? "rt.call_dtor" : unique("call_ptr" + to_string(++k), ftypes[p.first].key);
    vector<string> body;
    // Rendering can still find that a function needs more, so signatures come from a second pass.
    for (auto &f : funcs) (void)function(f);
    for (auto &f : funcs) {
      put(f.f.file, f.f.offset, 10 + f.f.order, function(f));
      if (f.f.end > f.f.begin) covered[f.f.file].push_back({f.f.begin, f.f.end + 1});
    }
    for (auto &p : recName) if (!recs[p.first].key.empty()) record(p.first);
    for (int c : usedConsts) put(consts[c].file, consts[c].offset, 1, "pub const " + constName[c] + ": " + ty(consts[c].type) + " = " + consts[c].value + "\n");
    for (auto &v : vars) put(v.file, v.offset, 2, "pub const " + symName[v.sym] + ": u64 = " + to_string(varAt[v.sym]) + "  // " + clean(ty(v.type)) + "\n");
    for (auto &f : files) {
      if (f.first.empty()) continue;
      auto items = f.second;
      comments(f.first, items);
      std::stable_sort(items.begin(), items.end(), [](const Item &a, const Item &b) { return std::tie(a.at, a.order) < std::tie(b.at, b.order); });
      string t = "namespace " + ns + "\n\n// Translated from " + f.first + "\n\n";
      bool wasComment = true;
      uint32_t at = ~0u;
      for (auto &i : items) {
        bool c = i.text.compare(0, 2, "//") == 0 && i.order == 0 && i.text.find("\npub") == string::npos && i.text.find("\n@") == string::npos;
        if (!wasComment && i.at != at) t += "\n";
        t += i.text;
        wasComment = c;
        at = i.at;
      }
      writeFile(f.first + ".blood", t);
    }
    if (files.count("")) { string t = "namespace " + ns + "\n\n"; for (auto &i : files[""]) t += i.text + "\n"; writeFile("other.blood", t); }
    writeFile("gen/dispatch.blood", dispatchText());
    writeFile("gen/static.blood", staticText());
    writeFile("gen/absent.blood", stubText());
    if (!exported.empty()) writeFile("runtime/exports.blood", exportText());
    // The runtime, in the namespace of this program.
    for (auto &r : runtimeFiles) {
      std::ifstream in(r);
      std::stringstream ss;
      ss << in.rdbuf();
      string t = ss.str();
      for (auto &q : {std::make_pair(string("namespace NAMESPACE"), "namespace " + ns), std::make_pair(string("namespace memory\n"), "namespace " + ns + "\n"), std::make_pair(string("\"PROGRAM\\0\""), "\"" + program + "\\0\"")}) for (size_t at; (at = t.find(q.first)) != string::npos;) t.replace(at, q.first.size(), q.second);
      if (fs::path(r).filename() == "os.blood") for (auto &l : system) {
        // One of that name may be there already: then this one takes its place.
        size_t at = t.find("\n    " + l.substr(0, l.find('(') + 1));
        if (at == string::npos) t.insert(t.rfind('}'), "    " + l + "\n");
        else t.replace(at + 5, t.find('\n', at + 1) - at - 5, l);
      }
      writeFile("runtime/" + fs::path(r).filename().string(), t);
    }
  }

  string dispatchText() {
    string s = "namespace " + ns + "\n\n// Calls of virtual functions and through pointers to functions: the number in an object's table says which one.\n\n";
    auto one = [&](Dispatch &d) {
      vector<ir::Param> ps;
      if (!d.virt) ps.push_back({"f", "u64"});
      for (size_t i = 0; i < d.ptypes.size(); i++) ps.push_back({"a" + to_string(i), d.ptypes[i]});
      Need n = dispatch(d);
      if (d.type == -1 && !d.virt) n = {false, true, true, 2}, d.sp = true;
      string self = "a" + to_string(d.thisAt);
      s += "@overflow(wrap) " + signature(d.name, ps, n, d.rtype) + " {\n";
      s += "    match " + (d.virt ? "mem.u64(mem.u64(" + self + "), " + to_string(8 * syms[d.sym].slot) + ")" : string("f")) + " {\n";
      Ctx x{nullptr, "sp"};
      for (auto &c : d.cands) {
        auto it = funcOf.find(c.sym);
        string e;
        const Runtime *r = external(c.sym, e);
        string nm = r ? e : symName.at(c.sym);
        string a;
        size_t skip = 0;
        const Func *g = it == funcOf.end() ? nullptr : &funcs[it->second];
        // A function without memory takes what its references point to.
        for (size_t i = skip; i < d.ptypes.size(); i++) {
          string v = "a" + to_string(i);
          if (int(i) == d.thisAt && d.virt && c.adj) v += c.adj < 0 ? " - " + to_string(-c.adj) : " + " + to_string(c.adj);
          if (g && g->f.value && i < g->f.params.size() && ty(g->f.params[i].type) != ty(d.ptypes[i])) v = g->f.params[i].type.find(ir::OPEN) != string::npos ? ty(g->f.params[i].type) + ".ld(" + v + ", mem)" : "mem." + g->f.params[i].type + "(" + v + ")";
          a += (i ? ", " : "") + v;
        }
        Need q = callee(c.sym);
        string call = nm + "(" + a + hidden(q, x, d.ptypes.empty()) + ")" + (q.fail ? "?" : "");
        if (c.ret) call = "{ let r = " + call + "; if r == 0 { 0u64 } else { r + " + to_string(c.ret) + " } }";
        s += "        " + to_string(c.id) + " => " + call + ",\n";
      }
      s += "        _ => { rt.bad_call(\"" + (d.name.size() > 2 && d.name.compare(d.name.size() - 2, 2, ".v") == 0 ? d.name.substr(0, d.name.size() - 2) : d.name) + "\", " + string(d.virt ? self : "f") + ", mem)" + (d.rtype.empty() ? "" : "; " + (zero(d.rtype) == "0" ? "0" + d.rtype : zero(d.rtype))) + " }\n    }\n}\n\n";
    };
    for (auto &p : virt) one(p.second);
    for (auto &p : ptr) one(p.second);
    // Which classes a class is derived from, for exceptions and dynamic_cast. Only classes that the program asks for.
    set<int> asked;
    for (auto &f : funcs) walk(f.body, [&](const Node &n) { if (n.k == 'I') asked.insert(n.a); });
    set<int> named = asked;
    int exception = -1;
    for (size_t i = 0; i < types.size(); i++) if (types[i].key == "_ZTSSt9exception") { exception = int(i); asked.insert(exception); }
    s += "/// Where the part of type `to` lies in an object of type `from`, or -1.\npub fn rt.class_part(from_: u64, to: u64) -> i64 {\n    if from_ == to { return 0 }\n    match to {\n";
    for (int to : asked) {
      if (types[to].rec < 0) continue;
      map<int64_t, string> at;
      for (size_t i = 0; i < types.size(); i++) {
        if (int(i) == to || types[i].rec < 0) continue;
        int64_t o = -1;
        std::function<void(int, int64_t)> go = [&](int r, int64_t k) { if (r == types[to].rec && o < 0) o = k; for (auto &b : recs[r].bases) go(b.rec, k + b.offset); };
        go(types[i].rec, 0);
        if (o >= 0) { string &l = at[o]; l += (l.empty() ? "" : " | ") + to_string(i + 1); }
      }
      if (at.empty()) continue;
      s += "        " + to_string(to + 1) + " => match from_ { ";
      for (auto &q : at) s += q.second + " => " + to_string(q.first) + ", ";
      s += "_ => -1 },  // " + clean(types[to].name) + "\n";
    }
    s += "        _ => -1,\n    }\n}\n";
    // The name of a type as GNU's C++ library prints it when nobody catches an exception.
    s += "/// What the C++ library says when nobody catches this exception.\n@cold pub fn rt.thrown(e: u64, mem: [u8]) -> str needs { Os } {\n    let n = match mem.u64(e - 32) {\n";
    for (int t : named) {
      string n = clean(types[t].name);
      if (n.find_first_of("\"\\$") == string::npos) s += "        " + to_string(t + 1) + " => \"" + n + "\",\n";
    }
    s += "        t => \"$t\",\n    }\n    let m = \"terminate called after throwing an instance of '$n'\\n\"\n";
    bool what = false;
    for (auto &p : virt) what |= syms[p.first].key == "_ZNKSt9exception4whatEv";
    if (what && exception >= 0) s += "    let k = rt.class_part(mem.u64(e - 32), " + to_string(exception + 1) + ")\n    if k >= 0 { let w = mem.text(cxx.exception.what.v(e + k.to_u64(), mem)); return \"$m  what():  $w\\n\" }\n";
    s += "    m\n}\n";
    return s;
  }

  string stubText() {
    string s = "namespace " + ns + "\n\n// Functions that are not ported, because nothing that the TLA+ tools do needs them. They stop the program and say which one it was.\n\n";
    vector<int> v(stubs.begin(), stubs.end());
    std::sort(v.begin(), v.end(), [&](int a, int b) { return symName[a] < symName[b]; });
    for (int i : v) {
      vector<ir::Param> ps;
      for (size_t k = 0; k < syms[i].ptypes.size(); k++) ps.push_back({"a" + to_string(k), syms[i].ptypes[k]});
      absentKeys += syms[i].key + " " + syms[i].file + "\n";
      s += signature(symName[i], ps, stubNeed, syms[i].rtype) + " { rt.absent(\"" + clean(syms[i].name) + "\", mem)" + (syms[i].rtype.empty() ? "" : "; " + (zero(syms[i].rtype) == "0" ? "0" + syms[i].rtype : zero(syms[i].rtype))) + " }\n";
    }
    return s;
  }

  /// Functions that other programs call, each with its name there: `exports` in the configuration. And the function that is asked what to do with an exception that has come out of one of them.
  vector<std::pair<string, string>> exported;
  string escaped;
  /// Functions of the system that only this program needs: `system` in the configuration.
  vector<string> system;

  string exportText() {
    string s = "namespace " + ns + "\n\n// What other programs can call. They hand over the memory with its length first, and each call begins with an empty stack.\n\n";
    map<string, int> at;
    for (auto &f : funcs) at[syms[f.f.sym].key] = f.f.sym;
    auto find = [&](const string &n) { auto it = at.find(n); if (it == at.end()) die("no function " + n + " to export"); return it->second; };
    // Generated code hands the memory on by value, so it does not say how.
    auto rest = [&](const Need &n, bool first) { return string(n.mem ? string(first ? "" : ", ") + "mem" : "") + (n.sp ? string(first && !n.mem ? "" : ", ") + "sp" : ""); };
    int h = find(escaped);
    Need c = callee(h);
    s += "/// An exception that has come out of a function.\npub fn rt.escaped(e: u64, move mem: [u8], sp: u64) needs { Os } {\n    rt.begin_catch(e, mem)\n    ";
    s += (c.fail ? "try { " : "") + symName.at(h) + "(" + rest(c, true) + ")" + (c.fail ? "? } catch { Ex { v } => { rt.terminate(v, mem) } }" : "") + "\n    rt.end_catch(e, mem, sp)\n}\n\n";
    for (auto &e : exported) {
      if (e.first == "-") {
        s += "/// Sets new memory up, with so many bytes for the stack.\n@export(\"" + e.second + "\") pub fn rt.out_" + e.second + "(mut mem: [u8], stack: u64) needs { Os } { rt.run_" + e.second + "(stack, move mem) }\n";
        s += "fn rt.run_" + e.second + "(stack: u64, move mem: [u8]) needs { Os } { let sp = rt.library(stack, mem); " + (startFails ? "try { rt.start(mem, sp)? } catch { Ex { v } => { rt.terminate(v, mem) } }" : "rt.start(mem, sp)") + " }\n";
        continue;
      }
      int i = find(e.first);
      Need n = callee(i);
      string ps, as, r = ty(syms[i].rtype), z = syms[i].rtype.empty() ? "()" : zero(syms[i].rtype);
      for (size_t k = 0; k < syms[i].ptypes.size(); k++) { string a = "a" + to_string(k); ps += ", " + a + ": " + ty(syms[i].ptypes[k]); as += (k ? ", " : "") + a; }
      string ret = (r.empty() ? "" : " -> " + r) + " needs { Os }", call = symName.at(i) + "(" + as + rest(n, as.empty()) + ")";
      s += "@export(\"" + e.second + "\") pub fn rt.out_" + e.second + "(mut mem: [u8]" + ps + ")" + ret + " { rt.run_" + e.second + "(" + as + (as.empty() ? "" : ", ") + "move mem) }\n";
      s += "@inline fn rt.run_" + e.second + "(" + (ps.empty() ? "" : ps.substr(2) + ", ") + "move mem: [u8])" + ret + " { let sp = rt.stackTop(mem); " + (n.fail ? "try { " + call + "? } catch { Ex { v } => { rt.escaped(v, mem, sp); " + z + " } }" : call) + " }\n";
    }
    return s;
  }

  string staticText() {
    string s = "namespace " + ns + "\n\n// What memory holds when the program starts: strings, tables of virtual functions, variables with an initial value.\n\n";
    s += "pub const rt.STATIC_END: u64 = " + to_string(top) + "\n\n";
    for (auto &p : strAt) s += "pub const " + strName[p.first] + ": u64 = " + to_string(p.second) + "\n";
    s += "\n";
    for (auto &p : tableAt) s += "pub const T_" + recName1(p.first) + ": u64 = " + to_string(p.second) + "\n";
    s += "\n";
    for (int e : externs) s += "pub const " + symName[e] + ": u64 = " + to_string(varAt[e]) + "\n";
    for (int f : taken) s += "pub const F_" + symName.at(f) + ": u64 = " + to_string(ids[{f, 0, 0}]) + "\n";
    // Strings, in pieces.
    string calls;
    int k = 0;
    auto piece = [&](uint64_t at, const string &b) {
      string n = "rt.IMAGE" + to_string(++k);
      s += "pub const " + n + ": [u8; " + to_string(b.size()) + "] = b\"" + quote(b) + "\"\n";
      calls += "    mem.put(" + to_string(at) + ", " + n + ")\n";
    };
    s += "\n";
    string cur;
    uint64_t at = 0;
    for (auto &p : strAt) {
      if (!cur.empty() && (at + cur.size() != p.second || cur.size() > 4000)) { piece(at, cur); cur.clear(); }
      if (cur.empty()) at = p.second;
      cur += strings[p.first];
    }
    if (!cur.empty()) piece(at, cur);
    // Tables: a line with the address and the numbers for each class.
    vector<string> tables(1);
    for (auto &p : tableAt) {
      string l = to_string(p.second);
      for (auto &e : recs[p.first].vtable) l += " " + to_string(e.kind == 0 ? e.value : e.kind == 1 ? ids[{e.sym, e.thisAdj, e.retAdj}] : e.kind == 2 ? e.sym + 1 : 0);
      if (tables.back().size() > 6000) tables.emplace_back();
      tables.back() += l + "\\n";
    }
    int t = 0;
    for (auto &x : tables) if (!x.empty()) { string n = "rt.TABLES" + to_string(++t); s += "pub const " + n + ": str = \"" + x + "\"\n"; calls += "    mem.numbers(" + n + ")\n"; }
    for (auto &v : vars) {
      if (v.bytes.empty()) continue;
      string b = v.bytes;
      for (auto &r : v.relocs) {
        uint64_t x = r.add + (r.kind == 'S' ? strAt.at(r.target) : r.kind == 'G' ? varAt.at(r.target) : ids[{r.target, 0, 0}]);
        for (int i = 0; i < 8; i++) b[r.offset + i] = char(x >> (8 * i));
      }
      // Long runs of zeros need no text.
      size_t i = 0;
      while (i < b.size()) {
        while (i < b.size() && !b[i]) i++;
        if (i >= b.size()) break;
        size_t j = i, last = i;
        while (j < b.size() && j - last < 64 && j - i < 4000) { if (b[j]) last = j; j++; }
        piece(varAt[v.sym] + i, b.substr(i, last + 1 - i));
        i = last + 1;
      }
    }
    s += "\npub fn rt.load_static(mut mem: [u8]) {\n" + calls + "}\n\n";
    s += "/// Runs the initializers of all variables in the order of the files.\npub fn rt.start(mut mem: [u8], sp: u64) needs { Os }";
    string b;
    bool fail = false;
    for (int i : inits) { Need n = callee(i); Ctx x{nullptr, "sp"}; b += "    " + symName.at(i) + "(" + hidden(n, x, true) + ")" + (n.fail ? "?" : "") + "\n"; fail |= n.fail; }
    s += string(fail ? " fails { Ex }" : "") + " {\n" + b + "}\n";
    startFails = fail;
    int mainSym = -1;
    for (auto &f : funcs) if (syms[f.f.sym].key == "main") mainSym = f.f.sym;
    if (mainSym >= 0) {
      Need n = callee(mainSym);
      Func &m = funcs[funcOf[mainSym]];
      Ctx x{nullptr, "sp"};
      s += "\npub fn rt.program(argc: i32, argv: u64, mut mem: [u8], sp: u64) -> i32 needs { Os } fails { Ex } {\n    rt.start(mut mem, sp)" + string(fail ? "?" : "") + "\n    " + symName[mainSym] + "(" + (m.f.params.size() ? "argc, argv" : "") + hidden(n, x, m.f.params.empty()) + ")" + (n.fail ? "?" : "") + "\n}\n";
    }
    return s;
  }
  bool startFails = false;

  int run(const vector<string> &args) {
    for (size_t i = 0; i < args.size(); i++) {
      const string &a = args[i];
      if (a == "-o") out = args[++i];
      else if (a == "--namespace") ns = args[++i];
      else if (a == "--runtime") runtimeFiles.push_back(args[++i]);
      else if (a == "--program") program = args[++i];
      else if (a == "--stops") stops.insert(args[++i]);
      else if (a == "--counts") { std::istringstream w(args[++i]); string v, n, d; w >> v >> n; while (w >> d) uncounted.push_back(d); countsAs = "mem.set_u64(" + v + ", 0, mem.u64(" + v + ") + " + n + ")"; }
      else if (a == "--instead") instead.insert(args[++i]);
      else if (a == "--absent") absentFile = args[++i];
      else if (a == "--export") { string n = args[++i]; exported.push_back({n, args[++i]}); }
      else if (a == "--escaped") escaped = args[++i];
      else if (a == "--system") system.push_back(args[++i]);
      else if (a == "--names") namesFile = args[++i];
      else if (a == "--source") { string d = args[++i]; size_t e = d.find('='); sources.push_back({d.substr(0, e), d.substr(e + 1)}); }
      else if (a[0] == '@') { std::ifstream in(a.substr(1)); string l; while (in >> l) unitFiles.push_back(l); }
      else unitFiles.push_back(a);
    }
    for (auto &r : runtimeFiles) loadRuntime(r);
    int k = 0;
    for (auto &f : unitFiles) load(f, k++);
    if (mixups) die("files do not agree about names, see above");
    for (size_t i = 0; i < syms.size(); i++) {
      // Whether the first parameter is the place of the result.
      auto it = funcOf.find(i);
      if (it != funcOf.end() && !funcs[it->second].f.params.empty() && funcs[it->second].f.params[0].name == "ret") memRet.insert(i);
      else if (syms[i].func && syms[i].parent >= 0 && syms[i].rtype.empty()) { const string &t = syms[i].type; if (t.compare(0, 10, "this void ") != 0 && t.compare(0, 5, "void ") != 0) memRet.insert(i); }
    }
    collect();
    analyze();
    nameAll();
    place();
    emitAll();
    if (!absentFile.empty()) std::ofstream(absentFile) << absentKeys;
    if (!namesFile.empty()) {
      // For tests/audit.cpp: the C++ name of each function and variable, its name in Blood, and what it is.
      std::ofstream o(namesFile);
      for (auto &f : funcs) o << syms[f.f.sym].key << "\t" << symName.at(f.f.sym) << "\t" << (f.f.value ? "value" : syms[f.f.sym].isVirtual ? "virtual" : "function") << "\t" << f.f.file << ":" << f.f.line << "\n";
      for (int s : stubs) o << syms[s].key << "\t" << symName.at(s) << "\tstub\n";
      for (int i : inits) o << syms[i].key << "\t" << symName.at(i) << "\tinit\t" << initIn[i] << "\n";
      for (auto &v : vars) o << syms[v.sym].key << "\t" << symName.at(v.sym) << "\tvariable\n";
      for (auto &p : strName) { for (unsigned char c : strings[p.first]) o << "0123456789abcdef"[c >> 4] << "0123456789abcdef"[c & 15]; o << "\t" << p.second << "\ttext\n"; }
    }
    long marks = 0, came = 0;
    for (auto &f : funcs) { set<string> m; walk(f.body, [&](const Node &n) { if (n.k == '#') m.insert(n.t); }); marks += m.size(); for (auto &t : m) { bool y = arrived.count({&f, t}); came += y; if (!y) std::cout << "  not in the Blood code: one in " << symName.at(f.f.sym) << std::endl; } }
    if (marks) std::cout << marks << " assignments in the functions of all files, " << came << " in the Blood code" << std::endl;
    std::cout << funcs.size() << " functions, " << recs.size() << " classes, " << vars.size() << " variables, " << stubs.size() << " functions not ported, " << liveTables.size() << " tables, " << top << " bytes" << std::endl;
    return 0;
  }
};
} // namespace

int link(const std::vector<std::string> &args) { Linker l; return l.run(args); }
