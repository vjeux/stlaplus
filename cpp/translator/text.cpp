// Text, memory for locals, and the order of evaluation.
#include "emit.h"
#include "clang/AST/Attr.h"

using namespace clang;

void Body::line(const std::string &s) {
  std::string pad(4 * ind, ' ');
  size_t i = 0;
  while (i <= s.size()) {
    size_t j = s.find('\n', i);
    if (j == std::string::npos) j = s.size();
    lines.push_back(pad + s.substr(i, j - i));
    i = j + 1;
  }
}

std::vector<std::string> Body::capture(const std::function<void()> &g) {
  std::vector<std::string> old;
  old.swap(lines);
  g();
  old.swap(lines);
  return old;
}

std::string Body::slot(uint64_t size, uint64_t align) {
  if (align < 1) align = 1;
  cur = (cur + align - 1) / align * align;
  uint64_t at = cur;
  cur += size ? size : 1;
  if (cur > top) top = cur;
  return plus("fp", at);
}

// ---------------------------------------------------------------- order of evaluation

bool Body::clashReg(const Fx &a, const Fx &b) {
  auto hit = [](auto &x, auto &y) { for (auto *p : x) for (auto *q : y) if (p == q) return true; return false; };
  return hit(a.w, b.r) || hit(a.w, b.w) || hit(a.r, b.w);
}
bool Body::clash(const Fx &a, const Fx &b) {
  if (a.changes() && (b.rd || b.wr)) return true;
  if (b.changes() && (a.rd || a.wr)) return true;
  return clashReg(a, b);
}

/// Puts a statement before the expression that is being written. What was evaluated before it and minds goes first.
void Body::hoist(const std::string &s, const Fx &fx) {
  for (size_t i = region->base; i < pend.size(); i++) if (!pend[i]->late && clash(pend[i]->fx, fx)) spill(i);
  region->pre.push_back(s);
  region->fx |= fx;
}

void Body::spill(size_t i) {
  Val &v = *pend[i];
  if (v.fx.none()) return;
  for (size_t j = region->base; j < i; j++) if (!pend[j]->late && clash(pend[j]->fx, v.fx)) spill(j);
  std::string t = fresh("t");
  region->pre.push_back("let " + t + ": " + v.ty + " = " + v.s);
  region->fx |= v.fx;
  v = atom(t, v.ty);
}
void Body::spill(Val &v) {
  for (size_t i = region->base; i < pend.size(); i++) if (pend[i] == &v) { spill(i); return; }
  std::string t = fresh("t");
  hoist("let " + t + ": " + v.ty + " = " + v.s, v.fx);
  v = atom(t, v.ty);
}

void Body::settle(Val &v) {
  if (v.lit) return;
  bool simple = !v.fx.rd && !v.fx.wr && v.fx.w.empty() && v.s.size() < 60 && v.s.find('{') == std::string::npos && v.s.find(ir::OPEN + std::string("C")) == std::string::npos;
  if (!simple) spill(v);
}

void Body::apart(Val &a, Val &b) { if (clashReg(a.fx, b.fx)) spill(a.late ? b : a); }

void Body::Operands::put(size_t i, Val x) {
  v[i] = std::move(x);
  b.pend.push_back(&v[i]);
  for (size_t k : turn) b.apart(v[k], v[i]);
  turn.push_back(i);
}

/// Blood evaluates a line from left to right. What has to come before something on its left gets a line of its own.
void Body::Operands::done() {
  for (size_t a = 0; a < turn.size(); a++)
    for (size_t c = a + 1; c < turn.size(); c++)
      if (turn[c] < turn[a] && clash(v[turn[a]].fx, v[turn[c]].fx)) { b.spill(v[turn[a]]); break; }
}

void Body::Operands::write(size_t but) { for (size_t i : turn) if (i != but && v[i].fx.changes()) b.spill(v[i]); }

void Body::inOrder(Order o, int n, const std::function<void(int)> &f) {
  bool last = o == Order::Right || o == Order::Assign;
  if (!last) f(-1);
  if (o == Order::Left) for (int i = 0; i < n; i++) f(i); else for (int i = n; i-- > 0;) f(i);
  if (last) f(-1);
}

std::string Body::block(const std::vector<std::string> &pre, const std::string &v) {
  size_t n = v.size();
  bool multi = v.find('\n') != std::string::npos;
  for (auto &p : pre) { n += p.size() + 2; if (p.find('\n') != std::string::npos) multi = true; }
  if (!multi && n < 160) {
    std::string s = "{ ";
    for (auto &p : pre) s += p + "; ";
    return s + v + (v.empty() ? "" : " ") + "}";
  }
  std::vector<std::string> b = pre;
  if (!v.empty()) b.push_back(v);
  return nest("{", b, "}");
}

std::string Body::nest(const std::string &head, const std::vector<std::string> &body, const std::string &tail) {
  std::string s = head;
  for (auto &b : body) {
    size_t i = 0;
    while (i <= b.size()) {
      size_t j = b.find('\n', i);
      if (j == std::string::npos) j = b.size();
      s += "\n    " + b.substr(i, j - i);
      i = j + 1;
    }
  }
  return s + "\n" + tail;
}

/// A value that is only evaluated under a condition. What stands before it becomes part of it.
Val Body::inner(const std::function<Val()> &g) {
  Region r;
  r.base = pend.size();
  r.outer = region;
  region = &r;
  Val v = g();
  region = r.outer;
  if (r.pre.empty()) return v;
  Val b;
  b.ty = v.ty;
  b.s = block(r.pre, v.ty.empty() ? (v.s == "()" ? "" : v.s) : typed(v));
  b.p = P_BLOCK;
  b.fx = v.fx;
  b.fx |= r.fx;
  return b;
}

std::vector<std::string> Body::innerStmts(const std::function<void()> &g, Fx &fx) {
  Region r;
  r.base = pend.size();
  r.outer = region;
  region = &r;
  g();
  region = r.outer;
  fx |= r.fx;
  return r.pre;
}

void Body::begin(Full &x) {
  x.outer = full;
  x.save = region;
  x.pendSave.swap(pend);
  x.mark = cur;
  full = &x;
  region = &x.top;
}

/// Prints what stands before the value. If temporaries must die now, the caller prints the value inside of the braces.
void Body::end(Full &x) {
  pend.swap(x.pendSave);
  region = x.save;
  full = x.outer;
}

/// What was hoisted from a place on can fail; then this is to be undone. The linker leaves it out when nothing there can fail.
void Body::guard(size_t from, const std::string &undo) {
  auto &pre = region->pre;
  if (pre.size() <= from) return;
  std::string group;
  for (size_t i = from; i < pre.size(); i++) group += (i > from ? "\n" : "") + pre[i];
  pre.resize(from);
  std::string on = fresh("on");
  pre.push_back(mark('X', "", {"let " + on + " = true\nerrdefer { if " + on + " { " + undo + " } }\n", group, "\n" + on + " = false"}));
}

/// Destroys the elements of an array that are there when building one of them fails.
std::string Body::undoLoop(const std::string &i, const std::string &n, const std::string &dest, QualType ET, const std::string &then) {
  std::string s;
  if (u.destructible(ET)) s = "while " + i + " > 0 { " + i + " -= 1; " + destroy(ET, dest + " + " + i + " * " + sizeOf(ET).s) + " }";
  if (!then.empty()) s += (s.empty() ? "" : "; ") + then;
  return s.empty() ? s : "errdefer { if " + i + " < " + n + " { " + s + " } }\n";
}

/// Runs a destructor at the end of the full expression.
void Body::cleanup(const std::string &call) {
  full->scope = true;
  if (region == &full->top) { region->pre.push_back("defer " + call); return; }
  std::string c = fresh("c");
  full->top.pre.push_back("let " + c + " = false");
  full->top.pre.push_back("defer { if " + c + " { " + call + " } }");
  region->pre.push_back(c + " = true");
}

std::string Body::mark(char k, const std::string &payload, const std::vector<std::string> &args) {
  std::string s;
  s += ir::OPEN;
  s += k;
  s += payload;
  for (auto &a : args) { s += ir::SEP; s += a; }
  s += ir::CLOSE;
  return s;
}

// ---------------------------------------------------------------- comments

static std::vector<std::string> commentLines(llvm::StringRef t) {
  std::vector<std::string> r;
  auto push = [&](llvm::StringRef l) {
    l = l.rtrim();
    std::string s;
    for (char ch : l) s += (unsigned char)ch >= 128 ? '?' : ch == '\t' ? ' ' : ch < ' ' ? ' ' : ch;
    r.push_back(s);
  };
  if (t.starts_with("//")) {
    // Several lines in a row come as one comment.
    llvm::SmallVector<llvm::StringRef, 16> ls;
    t.split(ls, '\n');
    for (auto l : ls) {
      l = l.ltrim();
      while (l.starts_with("/") || l.starts_with("!")) l = l.drop_front();
      push(l.starts_with(" ") ? l.drop_front() : l);
    }
    return r;
  }
  if (t.starts_with("/*")) t = t.drop_front(2);
  if (t.ends_with("*/")) t = t.drop_back(2);
  while (t.starts_with("*") || t.starts_with("!")) t = t.drop_front();
  llvm::SmallVector<llvm::StringRef, 16> ls;
  t.split(ls, '\n');
  size_t cut = 99;
  for (size_t i = 1; i < ls.size(); i++) { size_t k = ls[i].find_first_not_of(" \t"); if (k != llvm::StringRef::npos && ls[i][k] != '*') cut = std::min(cut, k); }
  for (size_t i = 0; i < ls.size(); i++) {
    llvm::StringRef l = ls[i].rtrim();
    if (i) { llvm::StringRef x = l.ltrim(); if (x.starts_with("*")) { l = x.drop_front(); if (l.starts_with(" ")) l = l.drop_front(); } else l = l.drop_front(std::min(l.size(), cut == 99 ? 0 : cut)); }
    else l = l.ltrim();
    push(l);
  }
  while (!r.empty() && r.back().empty()) r.pop_back();
  while (!r.empty() && r.front().empty()) r.erase(r.begin());
  return r;
}

void Body::comments(SourceLocation L) {
  if (!haveComments || L.isInvalid()) return;
  L = u.SM.getExpansionLoc(L);
  if (u.SM.getFileID(L) != commentFile) return;
  unsigned to = u.SM.getFileOffset(L);
  if (to <= cpos) return;
  if (auto *M = C.Comments.getCommentsInFile(commentFile)) {
    for (auto it = M->lower_bound(cpos); it != M->end() && it->first < to; ++it)
      for (auto &l : commentLines(it->second->getRawText(u.SM))) line(l.empty() ? "//" : "// " + l);
  }
  cpos = to;
}
