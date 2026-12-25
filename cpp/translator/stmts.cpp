// Statements, variables, and whole functions.
#include "emit.h"
#include "uses.h"
#include "clang/AST/Attr.h"

using namespace clang;

// ---------------------------------------------------------------- variables

std::string Body::local(const std::string &name, const std::string &as) {
  std::string s = u.ident(name);
  const std::string &n = as.empty() ? name : as;
  auto generated = [](const std::string &x) { size_t i = 0; while (i < x.size() && isalpha((unsigned char)x[i])) i++; if (i == 0 || i > 2 || i == x.size()) return false; for (; i < x.size(); i++) if (!isdigit((unsigned char)x[i])) return false; return true; };
  if (generated(s) || u.outer.count(s) || s == "va" || s == "ret" || s.compare(0, 5, "bool_") == 0 || s.compare(0, 4, "f64_") == 0) s += "_";
  // Two names of C++ never get the same one here: `t1` and `t1_` would. One name can stand for several variables, as in C++.
  while (used.try_emplace(s, n).first->second != n) s += "_";
  return s;
}
std::string Body::nameless() { std::string n = std::to_string(++ids); return local("d" + n + "_", " " + n); }

void Body::declare(const VarDecl *V) {
  if (u.audit) u.declared.insert(V);
  if (V->hasExternalStorage() || V->isLocalExternDecl()) return;
  QualType T = V->getType();
  const Expr *I = V->getInit();
  if (V->isStaticLocal()) {
    int s = u.symVar(V);
    ir::Var probe;
    if (u.constInit(V, probe)) { if (I) u.see(I); }
    else {
      // Initialized when the program first comes here.
      std::string g = mark('G', std::to_string(u.guard(V)));
      reads();
      line("if " + memory("u8", {g}) + " == 0 {");
      ind++;
      Full x;
      begin(x);
      std::string a = mark('G', std::to_string(s));
      if (I) init(I, T, atom(a, "u64"));
      end(x);
      for (auto &p : x.top.pre) line(p);
      writes();
      line(memory("set_u8", {g, "1"}));
      if (u.destructible(T) && !T->isArrayType() && !T->isReferenceType()) line(mark('R', "rt.atexit", {mark('F', std::to_string(u.sym(GlobalDecl(T->getAsCXXRecordDecl()->getDestructor(), Dtor_Complete)))), a}));
      ind--;
      line("}");
    }
    return;
  }
  bool before = hoisted.count(V);
  std::string n = before ? locals[V].name : (V->getIdentifier() ? local(V->getNameAsString()) : nameless());
  Local &L = locals[V];
  L.name = n;
  auto let = [&](const std::string &t, const std::string &v) { line((before ? n : "let " + n + (t.empty() ? "" : ": " + t)) + " = " + v); };
  auto bindings = [&] {
    if (auto *D = dyn_cast<DecompositionDecl>(V)) for (auto *B : D->bindings()) if (auto *H = B->getHoldingVar()) declare(H);
  };
  auto finish = [&](Full &x) { for (auto &a : x.after) line(a); };
  if (T->isReferenceType()) {
    L.k = Local::Ref;
    Full x;
    begin(x);
    Val v = addr(I);
    end(x);
    if (x.scope) let("u64", block(x.top.pre, v.s)); else { for (auto &p : x.top.pre) line(p); let("u64", v.s); }
    finish(x);
    bindings();
    return;
  }
  if (!u.isMem(T) && !taken.count(V)) {
    L.k = Local::Reg;
    std::string t = u.bty(T);
    if (!I || (isa<CXXConstructExpr>(I->IgnoreImplicit()) && cast<CXXConstructExpr>(I->IgnoreImplicit())->getConstructor()->isTrivial() && cast<CXXConstructExpr>(I->IgnoreImplicit())->getNumArgs() == 0)) { if (I) u.see(I); let(t, u.zero(T)); return; }
    uint64_t m = cur;
    Full x;
    begin(x);
    Val v = I->isGLValue() ? load(lv(I), T) : rv(I);
    end(x);
    if (x.scope) let(t, block(x.top.pre, v.s)); else { for (auto &p : x.top.pre) line(p); let(t, v.s); }
    finish(x);
    if (x.after.empty()) cur = m;
    bindings();
    return;
  }
  L.k = Local::Addr;
  bool inRet = V->isNRVOVariable() && F && u.isMem(F->getReturnType()) && !F->getReturnType()->isReferenceType() && !before && C.hasSameUnqualifiedType(T, F->getReturnType());
  if (!before) line("let " + n + " = " + (inRet ? std::string("ret") : slot(u.size(T), std::max<uint64_t>(u.alignOf(T), C.getDeclAlign(V).getQuantity()))));
  if (inRet && u.destructible(T)) { nrvoFlags[V] = fresh("r"); line("let " + nrvoFlags[V] + " = false"); }
  if (I) {
    uint64_t m = cur;
    Full x;
    begin(x);
    if (u.isMem(T)) agg(I, n); else init(I, T, atom(n, "u64"));
    end(x);
    if (x.scope) { line("{"); ind++; }
    for (auto &p : x.top.pre) line(p);
    if (x.scope) { ind--; line("}"); }
    finish(x);
    if (x.after.empty()) cur = m;
  }
  if (u.destructible(T)) {
    std::string d = destroy(T, n);
    if (inRet) line("defer { if !" + nrvoFlags[V] + " { " + d + " } }"); else if (flagOf.count(V)) line(flagOf[V]); else line("defer " + d);
  }
  bindings();
}

// ---------------------------------------------------------------- what can reach the end

bool Body::isTrue(const Expr *E, ASTContext &C) {
  if (!E) return true;
  Expr::EvalResult R;
  return E->EvaluateAsRValue(R, C) && !R.HasSideEffects && R.Val.isInt() && R.Val.getInt().getBoolValue();
}

bool Body::jumpsTo(const Stmt *in, const Stmt *t, bool cont) {
  if (!in) return false;
  if (auto *B = dyn_cast<BreakStmt>(in)) { (void)B; return !cont && breakOf.lookup(in) == t; }
  if (isa<ContinueStmt>(in)) return cont && breakOf.lookup(in) == t;
  if (isa<LambdaExpr>(in)) return false;
  for (auto *K : in->children()) if (jumpsTo(K, t, cont)) return true;
  return false;
}

/// Finds the loop or switch that each `break` and `continue` leaves.
void Body::targets(const Stmt *S, const Stmt *brk, const Stmt *cont) {
  if (!S || isa<LambdaExpr>(S)) return;
  if (!isa<CompoundStmt>(S)) for (auto *K : S->children()) if (auto *L = dyn_cast_or_null<LabelStmt>(K)) if (isa<ReturnStmt>(L->getSubStmt())) lone.insert(L->getDecl());
  if (auto *K = dyn_cast<CompoundStmt>(S)) for (auto I = K->body_begin(); I != K->body_end(); ++I)
    if (auto *L = dyn_cast<LabelStmt>(*I)) {
      std::vector<const Stmt *> rest{L->getSubStmt()};
      for (auto J = I + 1; J != K->body_end(); ++J) rest.push_back(*J);
      auto *Last = rest.back();
      if (isa<ReturnStmt>(Last) || (isa<Expr>(Last) && isa<CXXThrowExpr>(cast<Expr>(Last)->IgnoreParenImpCasts())) || (isa<ExprWithCleanups>(Last) && isa<CXXThrowExpr>(cast<ExprWithCleanups>(Last)->getSubExpr()->IgnoreParenImpCasts()))) tailOf[L->getDecl()] = rest;
    }
  if (isa<BreakStmt>(S)) { breakOf[S] = brk; return; }
  if (isa<ContinueStmt>(S)) { breakOf[S] = cont; return; }
  if (isa<WhileStmt>(S) || isa<ForStmt>(S) || isa<DoStmt>(S) || isa<CXXForRangeStmt>(S)) { for (auto *K : S->children()) targets(K, S, S); return; }
  if (isa<SwitchStmt>(S)) { for (auto *K : S->children()) targets(K, S, cont); return; }
  for (auto *K : S->children()) targets(K, brk, cont);
}

static bool noReturnCall(const Stmt *S) {
  auto *E = dyn_cast<Expr>(S);
  if (!E) return false;
  E = E->IgnoreParenImpCasts();
  if (auto *W = dyn_cast<ExprWithCleanups>(E)) E = W->getSubExpr()->IgnoreParenImpCasts();
  if (isa<CXXThrowExpr>(E)) return true;
  return false;
}

bool Body::completes(const Stmt *S) {
  if (!S) return true;
  if (isa<ReturnStmt>(S) || isa<BreakStmt>(S) || isa<ContinueStmt>(S) || isa<GotoStmt>(S) || noReturnCall(S)) return false;
  if (auto *K = dyn_cast<CompoundStmt>(S)) { for (auto *X : K->body()) if (!completes(X)) { bool label = false; for (auto *Y : K->body()) label |= isa<LabelStmt>(Y); if (!label) return false; return completes(K->body_back()); } return true; }
  if (auto *I = dyn_cast<IfStmt>(S)) {
    if (I->isConstexpr()) { auto N = I->getNondiscardedCase(C); return !N || !*N || completes(*N); }
    return !I->getElse() || completes(I->getThen()) || completes(I->getElse());
  }
  if (auto *W = dyn_cast<WhileStmt>(S)) return W->getConditionVariable() || !isTrue(W->getCond(), C) || jumpsTo(W->getBody(), S, false);
  if (auto *W = dyn_cast<ForStmt>(S)) return !isTrue(W->getCond(), C) || jumpsTo(W->getBody(), S, false);
  if (auto *W = dyn_cast<DoStmt>(S)) return jumpsTo(W->getBody(), S, false) || (!isTrue(W->getCond(), C) && (completes(W->getBody()) || jumpsTo(W->getBody(), S, true)));
  if (auto *L = dyn_cast<LabelStmt>(S)) return completes(L->getSubStmt());
  if (auto *A = dyn_cast<AttributedStmt>(S)) return completes(A->getSubStmt());
  if (auto *A = dyn_cast<SwitchCase>(S)) return completes(A->getSubStmt());
  if (auto *T = dyn_cast<CXXTryStmt>(S)) { bool r = completes(T->getTryBlock()); for (unsigned i = 0; i < T->getNumHandlers(); i++) r |= completes(T->getHandler(i)->getHandlerBlock()); return r; }
  if (auto *W = dyn_cast<SwitchStmt>(S)) {
    bool dflt = false;
    for (auto *K = W->getSwitchCaseList(); K; K = K->getNextSwitchCase()) dflt |= isa<DefaultStmt>(K);
    if (!dflt || jumpsTo(W->getBody(), S, false)) return true;
    auto *B = dyn_cast<CompoundStmt>(W->getBody());
    return !B || B->body_empty() || completes(B->body_back());
  }
  return true;
}

/// Whether Blood sees too that nothing comes after this.
bool Body::ends(const Stmt *S) {
  if (!S) return false;
  if (isa<ReturnStmt>(S)) return true;
  if (auto *K = dyn_cast<CompoundStmt>(S)) return !K->body_empty() && ends(K->body_back());
  if (auto *I = dyn_cast<IfStmt>(S)) return !I->isConstexpr() && I->getElse() && ends(I->getThen()) && ends(I->getElse());
  return false;
}

// ---------------------------------------------------------------- statements

void Body::scoped(const Stmt *S) {
  uint64_t m = cur;
  ind++;
  if (auto *K = dyn_cast<CompoundStmt>(S)) compound(K); else stmt(S);
  ind--;
  cur = m;
}

/// The label that a statement carries, looking through several of them.
static const LabelStmt *label(const Stmt *S) { return dyn_cast<LabelStmt>(S); }
static bool mentions(const Stmt *S, const ValueDecl *V) {
  if (!S) return false;
  if (auto *R = dyn_cast<DeclRefExpr>(S)) {
    if (R->getDecl() == V) return true;
    if (auto *B = dyn_cast<BindingDecl>(R->getDecl())) if (B->getDecomposedDecl() == V) return true;
  }
  if (auto *L = dyn_cast<LambdaExpr>(S)) for (auto &K : L->captures()) {
    if (!K.capturesVariable()) continue;
    auto *B = dyn_cast<BindingDecl>(K.getCapturedVar());
    if (K.getCapturedVar() == V || (B && B->getDecomposedDecl() == V)) return true;
  }
  if (auto *D = dyn_cast<DeclStmt>(S)) for (auto *X : D->decls()) if (auto *W = dyn_cast<VarDecl>(X)) if (W->getInit() && mentions(W->getInit(), V)) return true;
  for (auto *K : S->children()) if (mentions(K, V)) return true;
  return false;
}

/// `const T &x = f();` keeps the result of `f` as long as `x`. When the block is cut into parts, that is longer than the part.
void Body::keep(const Stmt *S, const VarDecl *V, int part, std::vector<Flagged> &r) {
  if (!S || isa<LambdaExpr>(S)) return;
  for (auto *K : S->children()) keep(K, V, part, r);
  auto *M = dyn_cast<MaterializeTemporaryExpr>(S);
  if (!M || M->getExtendingDecl() != V || M->getStorageDuration() == SD_FullExpression) return;
  QualType T = M->getSubExpr()->getType();
  std::string a = slot(u.size(T), u.alignOf(T)), on;
  if (u.destructible(T)) {
    std::string d = destroy(T, a);
    on = fresh("on");
    line("let " + on + " = false");
    line("defer { if " + on + " { " + d + " } }");
    r.push_back({part, on, d});
  }
  kept[M] = {a, on};
}

std::vector<Body::Flagged> Body::share(const std::vector<std::vector<const Stmt *>> &parts) {
  std::vector<Flagged> r;
  // One scope in C++, several here: variables that more than one part uses stand before them, and those that are
  // destroyed at the end of the scope.
  for (size_t i = 0; i < parts.size(); i++) for (auto *S : parts[i]) {
    const Stmt *X = S;
    while (true) { if (auto *K = dyn_cast<SwitchCase>(X)) X = K->getSubStmt(); else if (auto *L = dyn_cast<LabelStmt>(X)) X = L->getSubStmt(); else break; }
    auto *D = dyn_cast<DeclStmt>(X);
    if (!D) continue;
    for (auto *K : D->decls()) {
      auto *V = dyn_cast<VarDecl>(K);
      if (!V || !V->hasLocalStorage()) continue;
      if (i + 1 < parts.size() && V->getInit()) keep(V->getInit(), V, int(i), r);
      // A variable in memory keeps its place to the end of the block: a pointer or a reference to it can be used in a later part.
      bool shared = i + 1 < parts.size() && !V->getType()->isReferenceType() && (u.destructible(V->getType()) || u.isMem(V->getType()) || taken.count(V));
      for (size_t j = 0; j < parts.size() && !shared; j++) if (j != i) for (auto *Y : parts[j]) if (mentions(Y, V)) { shared = true; break; }
      if (!shared) continue;
      QualType T = V->getType();
      std::string n = (V->getIdentifier() ? local(V->getNameAsString()) : nameless());
      if (auto *D = dyn_cast<DecompositionDecl>(V)) for (auto *B : D->bindings()) if (auto *H = B->getHoldingVar()) {
        if (!H->getType()->isReferenceType()) u.fail(H->getLocation(), "a part of a pair that is not a reference");
        Local &P = locals[H];
        P.k = Local::Ref;
        P.name = (H->getIdentifier() ? local(H->getNameAsString()) : nameless());
        line("let " + P.name + ": u64 = 0");
        hoisted.insert(H);
      }
      Local &L = locals[V];
      L.name = n;
      if (T->isReferenceType()) { L.k = Local::Ref; line("let " + n + ": u64 = 0"); }
      else if (u.isMem(T) || taken.count(V)) { L.k = Local::Addr; line("let " + n + " = " + slot(u.size(T), u.alignOf(T))); }
      else { L.k = Local::Reg; line("let " + n + ": " + u.bty(T) + " = " + u.zero(T)); }
      hoisted.insert(V);
      if (u.destructible(T) && !T->isReferenceType()) {
        // Destroyed only if the program came past its declaration.
        std::string on = fresh("on"), d = destroy(T, n);
        line("let " + on + " = false");
        line("defer { if " + on + " { " + d + " } }");
        flagOf[V] = on + " = true";
        r.push_back({int(i), on, d});
      }
    }
  }
  return r;
}

/// Each `defer` is one more level of nesting, and there may be about 100; and each way out of the block repeats all of them.
/// When a block has many variables with destructors, they share one `defer`: a function of its own destroys them,
/// and a number says how many are there.
void Body::group(const CompoundStmt *S) {
  std::vector<const VarDecl *> vs;
  for (auto *X : S->body()) if (auto *D = dyn_cast<DeclStmt>(X)) for (auto *K : D->decls()) {
    auto *V = dyn_cast<VarDecl>(K);
    if (!V || !V->hasLocalStorage() || V->getType()->isReferenceType() || !u.destructible(V->getType()) || hoisted.count(V)) continue;
    if (V->isNRVOVariable()) continue;
    vs.push_back(V);
  }
  if (vs.size() <= 8) return;
  std::string on = fresh("on"), body;
  int k = 0;
  for (auto *V : vs) {
    QualType T = V->getType();
    std::string n = local(V->getNameAsString()), a = slot(u.size(T), std::max<uint64_t>(u.alignOf(T), C.getDeclAlign(V).getQuantity()));
    locals[V].name = n;
    locals[V].k = Local::Addr;
    line("let " + n + " = " + a);
    hoisted.insert(V);
    k++;
    flagOf[V] = on + " = " + std::to_string(k);
    body = "    if on >= " + std::to_string(k) + " { " + destroy(T, a) + " }\n" + body;
  }
  ir::Sym s;
  int num = ++cleanups;
  s.key = u.U.syms[f.sym].key + "$cleanup" + std::to_string(num);
  s.name = u.U.syms[f.sym].name + ".cleanup" + std::to_string(num);
  s.suffix = u.U.syms[f.sym].suffix;
  s.func = true;
  s.file = f.file;
  s.internal = u.U.syms[f.sym].internal;
  int id = u.U.syms.size();
  u.U.syms.push_back(s);
  ir::Fn g;
  g.sym = id;
  g.file = f.file;
  g.offset = f.offset;
  g.order = 3;
  g.params = {{"fp", "u64"}, {"on", "i32"}};
  g.body = body;
  u.U.fns.push_back(std::move(g));
  line("let " + on + ": i32 = 0");
  line("defer { if " + on + " > 0 { " + mark('C', std::to_string(id), {"fp", on}) + " } }");
}

/// The labels in the body of an endless loop to which something in the block around it jumps from outside.
std::vector<const LabelDecl *> Body::doorsInto(const Stmt *S, const CompoundStmt *around) {
  std::vector<const LabelDecl *> r;
  auto *W = dyn_cast<WhileStmt>(S);
  auto *B = W && !W->getConditionVariable() && isTrue(W->getCond(), C) ? dyn_cast<CompoundStmt>(W->getBody()) : nullptr;
  if (!B) return r;
  std::set<const LabelDecl *> from;
  std::function<void(const Stmt *)> find = [&](const Stmt *X) {
    if (!X || X == S || isa<LambdaExpr>(X)) return;
    if (auto *G = dyn_cast<GotoStmt>(X)) from.insert(G->getLabel());
    for (auto *K : X->children()) find(K);
  };
  find(around);
  for (auto *X : B->body()) for (auto *L = label(X); L; L = label(L->getSubStmt())) if (from.count(L->getDecl())) r.push_back(L->getDecl());
  return r;
}

/// Labels count when something in this block jumps to them. For jumps from outside see `entry` and `tailOf`.
bool Body::looped(const CompoundStmt *S) {
  std::set<const LabelDecl *> to;
  std::function<void(const Stmt *)> find = [&](const Stmt *X) {
    if (!X || isa<LambdaExpr>(X)) return;
    if (auto *G = dyn_cast<GotoStmt>(X)) to.insert(G->getLabel());
    for (auto *K : X->children()) find(K);
  };
  find(S);
  bool labels = entry.count(S) != 0;
  for (auto *X : S->body()) {
    for (auto *L = label(X); L; L = label(L->getSubStmt())) labels |= to.count(L->getDecl()) != 0;
    labels |= !doorsInto(X, S).empty();
  }
  return labels;
}

void Body::compound(const CompoundStmt *S) {
  group(S);
  if (!looped(S)) {
    for (const Stmt *X : S->body()) {
      while (auto *L = label(X)) { comments(L->getBeginLoc()); X = L->getSubStmt(); }
      stmt(X);
    }
    comments(S->getRBracLoc());
    return;
  }
  // The parts between labels. `pc` says where to go on: a `goto` sets it and starts the loop again.
  std::vector<std::vector<const Stmt *>> parts(1);
  Level l;
  l.labels = S;
  l.pc = fresh("pc");
  for (auto *X : S->body()) {
    const Stmt *Y = X;
    bool first = true;
    while (auto *L = label(Y)) {
      if (first) parts.emplace_back();
      first = false;
      l.targets[L->getDecl()] = parts.size() - 1;
      Y = L->getSubStmt();
    }
    auto in = doorsInto(Y, S);
    if (!in.empty()) {
      if (first) parts.emplace_back();
      auto *B = cast<CompoundStmt>(cast<WhileStmt>(Y)->getBody());
      std::string v = entry[B] = fresh("enter");
      line("let " + v + ": i32 = 0");
      int part = 0;
      for (auto *K : B->body()) {
        if (label(K)) part++;
        for (auto *L = label(K); L; L = label(L->getSubStmt())) if (std::find(in.begin(), in.end(), L->getDecl()) != in.end()) { doors[L->getDecl()] = {v, part, S}; l.targets[L->getDecl()] = parts.size() - 1; }
      }
    }
    parts.back().push_back(Y);
  }
  // What stands before the first label runs once, unless it jumps itself.
  std::function<bool(const Stmt *)> jumps = [&](const Stmt *X) {
    if (!X || isa<LambdaExpr>(X)) return false;
    if (auto *G = dyn_cast<GotoStmt>(X)) return l.targets.count(G->getLabel()) != 0;
    for (auto *K : X->children()) if (jumps(K)) return true;
    return false;
  };
  bool early = !entry.count(S);
  for (auto *X : parts[0]) early &= !jumps(X);
  size_t from = 0;
  if (early) { for (auto *X : parts[0]) stmt(X); parts[0].clear(); from = 1; }
  l.flags = share(parts);
  line("let " + l.pc + ": i32 = " + (entry.count(S) ? entry[S] : "0"));
  if (entry.count(S)) line(entry[S] + " = 0");
  std::string pc = l.pc;
  once(l, [&] {
    bool open = true;
    for (size_t i = from; i < parts.size(); i++) {
      bool last = i + 1 == parts.size();
      if (!last) { line("if " + pc + " <= " + std::to_string(i) + " {"); ind++; }
      uint64_t m = cur;
      open = true;
      for (auto *X : parts[i]) { stmt(X); if (!completes(X)) open = false; }
      cur = m;
      if (!last) { ind--; line("}"); }
    }
    comments(S->getRBracLoc());
    return open;
  });
}

void Body::stmt(const Stmt *S) {
  if (u.lose(S, "statement")) return;
  if (u.audit) {
    // A condition whose value Clang knows does not come up in the text.
    const Expr *K = nullptr;
    if (auto *X = dyn_cast<IfStmt>(S)) K = X->getCond(); else if (auto *X = dyn_cast<WhileStmt>(S)) K = X->getCond(); else if (auto *X = dyn_cast<DoStmt>(S)) K = X->getCond(); else if (auto *X = dyn_cast<ForStmt>(S)) K = X->getCond();
    Expr::EvalResult R;
    if (K && K->EvaluateAsRValue(R, C) && !R.HasSideEffects) u.see(K);
  }
  Counted counted(*this, S);
  if (isa<NullStmt>(S)) { comments(S->getBeginLoc()); return; }
  comments(S->getBeginLoc());
  uint64_t m = cur;
  size_t before = lines.size();
  if (auto *E = dyn_cast<Expr>(S)) {
    Full x;
    begin(x);
    effect(E);
    end(x);
    if (x.scope) { line("{"); ind++; }
    for (auto &p : x.top.pre) line(p);
    if (x.scope) { ind--; line("}"); }
    cur = m;
  } else switch (S->getStmtClass()) {
    case Stmt::CompoundStmtClass:
      if (cast<CompoundStmt>(S)->body_empty()) { comments(cast<CompoundStmt>(S)->getRBracLoc()); return; }
      line("{"); scoped(S); line("}");
      break;
    case Stmt::DeclStmtClass:
      for (auto *D : cast<DeclStmt>(S)->decls()) if (auto *V = dyn_cast<VarDecl>(D)) declare(V);
      trailing(S->getEndLoc(), before);
      return;     // its memory stays taken
    case Stmt::IfStmtClass: ifStmt(cast<IfStmt>(S), ""); break;
    case Stmt::WhileStmtClass: whileStmt(cast<WhileStmt>(S)); break;
    case Stmt::DoStmtClass: doStmt(cast<DoStmt>(S)); break;
    case Stmt::ForStmtClass: forStmt(cast<ForStmt>(S)); break;
    case Stmt::CXXForRangeStmtClass: rangeFor(cast<CXXForRangeStmt>(S)); break;
    case Stmt::SwitchStmtClass: switchStmt(cast<SwitchStmt>(S)); break;
    case Stmt::ReturnStmtClass: returnStmt(cast<ReturnStmt>(S)); break;
    case Stmt::BreakStmtClass: if (!tails.count(S)) jump(breakOf.lookup(S), 0); break;
    case Stmt::ContinueStmtClass: jump(breakOf.lookup(S), 1); break;
    case Stmt::GotoStmtClass: {
      auto *L = cast<GotoStmt>(S)->getLabel();
      // To a statement that is not in a block and ends in a return: that statement, here.
      going = cast<GotoStmt>(S);
      if (lone.count(L)) { if (leavesObjects(S, L->getStmt())) u.fail(S->getBeginLoc(), "goto out of a block with objects that are destroyed"); stmt(L->getStmt()->getSubStmt()); } else jump(L, 2);
      break;
    }
    case Stmt::LabelStmtClass:
      if (!lone.count(cast<LabelStmt>(S)->getDecl())) u.fail(S->getBeginLoc(), "label in a place that is not a block");
      stmt(cast<LabelStmt>(S)->getSubStmt());
      break;
    case Stmt::AttributedStmtClass: stmt(cast<AttributedStmt>(S)->getSubStmt()); return;
    case Stmt::CXXTryStmtClass: tryStmt(cast<CXXTryStmt>(S)); break;
    case Stmt::GCCAsmStmtClass: {
      std::string t = cast<GCCAsmStmt>(S)->getAsmString();
      if (t.compare(0, 6, "fnstcw") != 0 && t.compare(0, 5, "fldcw") != 0) u.fail(S->getBeginLoc(), "inline assembly");
      line("// inline assembly left out: it sets the precision of the x87 unit, which is not used");
      break;
    }
    case Stmt::CaseStmtClass: case Stmt::DefaultStmtClass: u.fail(S->getBeginLoc(), "case label inside of another statement"); break;
    default: u.fail(S->getBeginLoc(), std::string("statement ") + S->getStmtClassName());
  }
  cur = m;
  trailing(S->getEndLoc(), before);
}

/// A comment on the line where a statement ends stays there.
void Body::trailing(SourceLocation L, size_t before) {
  if (!haveComments || L.isInvalid() || lines.size() == before) return;
  L = u.SM.getExpansionLoc(L);
  if (u.SM.getFileID(L) != commentFile) return;
  unsigned at = u.SM.getFileOffset(L);
  if (at < cpos) return;
  auto *M = C.Comments.getCommentsInFile(commentFile);
  if (!M) return;
  auto it = M->lower_bound(at);
  if (it == M->end() || M->lower_bound(cpos) != it) return;
  llvm::StringRef buf = u.SM.getBufferData(commentFile);
  llvm::StringRef gap = buf.slice(at, it->first);
  if (gap.contains('\n') || gap.contains('{') || gap.contains('}')) return;
  llvm::StringRef t = it->second->getRawText(u.SM);
  if (t.contains('\n')) return;
  std::vector<std::string> old;
  old.swap(lines);
  int i = ind;
  ind = 0;
  cpos = it->first;
  comments(SourceLocation::getFromRawEncoding(u.SM.getLocForStartOfFile(commentFile).getRawEncoding() + it->first + 1));
  ind = i;
  old.swap(lines);
  if (!old.empty() && !lines.empty() && lines.back().find("//") == std::string::npos && lines.back().find('\n') == std::string::npos) lines.back() += " " + old[0]; else for (auto &s : old) line(s);
}

std::string Body::cond(const Expr *E, bool loop, bool number) {
  uint64_t m = cur;
  Full x;
  begin(x);
  Val v = number ? rv(E) : truth(E);
  end(x);
  cur = m;
  auto paren = [](const Val &v) { return v.p == P_BLOCK || v.s.find('{') != std::string::npos ? "(" + v.s + ")" : v.s; };
  if (v.lit) v.s = typed(v);
  if (x.top.pre.empty()) return paren(v);
  if (loop) return "(" + block(x.top.pre, v.s) + ")";
  if (x.scope) { std::string c = fresh("c"); line("let " + c + ": " + v.ty + " = " + block(x.top.pre, v.s)); return c; }
  for (auto &p : x.top.pre) line(p);
  return paren(v);
}

void Body::ifStmt(const IfStmt *S, const std::string &prefix) {
  Counted counted(*this, S);
  if (S->isConstexpr()) {
    auto N = S->getNondiscardedCase(C);
    if (!prefix.empty()) line("} else {"), ind++;
    if (S->getInit()) stmt(S->getInit());
    if (N && *N) { if (isa<CompoundStmt>(*N)) { ind--; scoped(*N); ind++; } else stmt(*N); }
    if (!prefix.empty()) ind--, line("}");
    return;
  }
  bool scope = S->getInit() || S->getConditionVariable();
  std::string c;
  uint64_t m = cur;
  auto pre = capture([&] {
    if (S->getInit()) stmt(S->getInit());
    if (S->getConditionVariable()) declare(S->getConditionVariable());
    c = cond(S->getCond(), false);
  });
  bool nested = false;
  if (!pre.empty()) {
    if (!prefix.empty()) { line("} else {"); ind++; nested = true; for (auto &p : pre) lines.push_back("    " + p); }
    else if (scope) { line("{"); ind++; nested = true; for (auto &p : pre) lines.push_back("    " + p); }
    else for (auto &p : pre) lines.push_back(p);
  }
  line((pre.empty() ? prefix : "") + "if " + c + " {");
  scoped(S->getThen());
  const Stmt *E = S->getElse();
  if (auto *K = dyn_cast_or_null<CompoundStmt>(E)) if (K->size() == 1 && isa<IfStmt>(K->body_front()) && !cast<IfStmt>(K->body_front())->isConstexpr()) E = K->body_front();
  if (auto *I = dyn_cast_or_null<IfStmt>(E)) { if (!I->isConstexpr()) comments(I->getBeginLoc()); ifStmt(I, "} else "); }
  else {
    if (E && !isa<NullStmt>(E)) { line("} else {"); scoped(E); }
    line("}");
  }
  if (nested) { ind--; line("}"); }
  cur = m;
}

/// The start of an endless loop. Blood wants a `loop` to have an exit; one that only ends with a failure is a `while`.
std::string Body::head(const Stmt *S) {
  std::function<bool(const Stmt *, bool)> exits = [&](const Stmt *X, bool in) -> bool {
    if (!X || isa<LambdaExpr>(X)) return false;
    if (isa<ReturnStmt>(X) || isa<GotoStmt>(X)) return true;
    if (isa<BreakStmt>(X)) return breakOf.lookup(X) == S;
    if (isa<ContinueStmt>(X)) return false;
    for (auto *K : X->children()) if (exits(K, in)) return true;
    return false;
  };
  return exits(S, false) ? "loop {" : "while true {";
}

static bool hasDestructible(Unit &u, const Stmt *S) {
  if (!S || isa<LambdaExpr>(S)) return false;
  if (auto *D = dyn_cast<DeclStmt>(S)) for (auto *K : D->decls()) if (auto *V = dyn_cast<VarDecl>(K)) {
    QualType T = V->getType();
    if (T->isReferenceType()) { if (V->getInit() && isa<ExprWithCleanups>(V->getInit())) return true; continue; }
    if (u.destructible(T)) return true;
  }
  for (auto *K : S->children()) if (hasDestructible(u, K)) return true;
  return false;
}

/// The inside of a loop: the body, then what a `for` does after each round.
void Body::loopBody(const Stmt *S, const Stmt *body, const std::function<void()> &update) {
  Level l;
  l.brk = l.cont = S;
  l.update = update;
  levels.push_back(l);
  bool wrap = update && hasDestructible(u, body);
  if (wrap) { ind++; line("{"); }
  scoped(body);
  if (wrap) { line("}"); ind--; }
  l = levels.back();
  if (update && completes(body)) { ind++; levels.back().update = nullptr; update(); ind--; }
  pendingOf = levels.back().pending;
  levels.pop_back();
}

void Body::whileStmt(const WhileStmt *S) {
  uint64_t m = cur;
  if (S->getConditionVariable()) {
    line("loop {");
    ind++;
    declare(S->getConditionVariable());
    std::string c = cond(S->getCond(), false);
    line("if !(" + c + ") { break }");
    ind--;
    loopBody(S, S->getBody(), nullptr);
    line("}");
  } else {
    line(isTrue(S->getCond(), C) ? head(S) : "while " + cond(S->getCond(), true) + " {");
    loopBody(S, S->getBody(), nullptr);
    line("}");
  }
  after();
  cur = m;
}

void Body::doStmt(const DoStmt *S) {
  bool cont = jumpsTo(S->getBody(), S, true);
  if (cont || (hasDestructible(u, S->getBody()) && !isTrue(S->getCond(), C))) {
    // `continue` goes to the condition; the first round skips it.
    std::string go = fresh("go");
    line("let " + go + " = true");
    line("while " + go + " || " + cond(S->getCond(), true) + " {");
    ind++; line(go + " = false"); ind--;
    loopBody(S, S->getBody(), nullptr);
    line("}");
  } else {
    bool forever = isTrue(S->getCond(), C);
    line(forever ? head(S) : "loop {");
    loopBody(S, S->getBody(), nullptr);
    if (!forever && completes(S->getBody())) {
      ind++;
      std::string c = cond(S->getCond(), false);
      line("if !(" + c + ") { break }");
      ind--;
    } else if (!forever) { ind++; line("break"); ind--; }
    line("}");
  }
  after();
}

void Body::forStmt(const ForStmt *S) {
  uint64_t m = cur;
  bool scope = S->getInit() && isa<DeclStmt>(S->getInit());
  if (scope) { line("{"); ind++; }
  if (S->getInit()) stmt(S->getInit());
  std::function<void()> update;
  if (S->getInc()) update = [this, S] {
    uint64_t k = cur;
    Full x;
    begin(x);
    effect(S->getInc());
    end(x);
    if (x.scope) { line("{"); ind++; }
    for (auto &p : x.top.pre) line(p);
    if (x.scope) { ind--; line("}"); }
    cur = k;
  };
  bool cont = jumpsTo(S->getBody(), S, true);
  if (S->getConditionVariable()) u.fail(S->getBeginLoc(), "variable in the condition of a for");
  if (update && cont && hasDestructible(u, S->getBody())) {
    // Locals of the body die before the update: it stands at the start of all rounds but the first.
    std::string go = fresh("go");
    line("let " + go + " = true");
    int old = ind;
    ind = 0;
    auto up = capture(update);
    std::string c = isTrue(S->getCond(), C) ? "true" : "";
    if (c.empty()) c = cond(S->getCond(), true);
    ind = old;
    std::vector<std::string> pre = {nest("if " + go + " {", {go + " = false"}, "} else {") + nest("", up, "}")};
    line("while " + block(pre, c) + " {");
    loopBody(S, S->getBody(), nullptr);
    line("}");
  } else {
    line(isTrue(S->getCond(), C) ? head(S) : "while " + cond(S->getCond(), true) + " {");
    loopBody(S, S->getBody(), update);
    line("}");
  }
  after();
  if (scope) { ind--; line("}"); }
  cur = m;
}

void Body::rangeFor(const CXXForRangeStmt *S) {
  uint64_t m = cur;
  line("{");
  ind++;
  if (S->getInit()) stmt(S->getInit());
  stmt(S->getRangeStmt());
  stmt(S->getBeginStmt());
  stmt(S->getEndStmt());
  auto update = [this, S] {
    uint64_t k = cur;
    Full x;
    begin(x);
    effect(S->getInc());
    end(x);
    if (x.scope) { line("{"); ind++; }
    for (auto &p : x.top.pre) line(p);
    if (x.scope) { ind--; line("}"); }
    cur = k;
  };
  bool cont = jumpsTo(S->getBody(), S, true), dies = hasDestructible(u, S->getBody()) || hasDestructible(u, S->getLoopVarStmt());
  auto rounds = [&](const std::function<void()> &up) {
    Level l;
    l.brk = l.cont = S;
    l.update = up;
    levels.push_back(l);
    ind++;
    uint64_t k = cur;
    bool wrap = up && dies;
    if (wrap) { line("{"); ind++; }
    stmt(S->getLoopVarStmt());
    ind--;
    scoped(S->getBody());
    ind++;
    if (wrap) { ind--; line("}"); }
    cur = k;
    if (up && completes(S->getBody())) { levels.back().update = nullptr; up(); }
    ind--;
    pendingOf = levels.back().pending;
    levels.pop_back();
  };
  if (cont && dies) {
    std::string go = fresh("go");
    line("let " + go + " = true");
    int old = ind;
    ind = 0;
    auto up = capture(update);
    std::string c = cond(S->getCond(), true);
    ind = old;
    std::vector<std::string> pre = {nest("if " + go + " {", {go + " = false"}, "} else {") + nest("", up, "}")};
    line("while " + block(pre, c) + " {");
    rounds(nullptr);
    line("}");
  } else {
    line("while " + cond(S->getCond(), true) + " {");
    rounds(update);
    line("}");
  }
  after();
  ind--;
  line("}");
  cur = m;
}

// ---------------------------------------------------------------- jumps

/// A loop that runs once, so that `break` can leave the code in it.
void Body::once(Level l, const std::function<bool()> &code) {
  line("loop {");
  levels.push_back(l);
  uint64_t m = cur;
  ind++;
  if (code()) line("break");
  ind--;
  cur = m;
  pendingOf = levels.back().pending;
  levels.pop_back();
  line("}");
  after();
}

/// Whether a jump leaves a block in which there are objects that it has to destroy, on its way out of the blocks that are
/// not around its target. Code that is repeated instead of jumped to would run before they are destroyed.
bool Body::leavesObjects(const Stmt *from, const Stmt *to) {
  auto path = [&](const Stmt *X) {
    std::vector<const Stmt *> r;
    std::function<bool(const Stmt *)> go = [&](const Stmt *S) {
      if (!S) return false;
      r.push_back(S);
      if (S == X) return true;
      for (auto *K : S->children()) if (go(K)) return true;
      r.pop_back();
      return false;
    };
    go(F->getBody());
    return r;
  };
  auto a = path(from), b = path(to);
  size_t i = 0;
  while (i < a.size() && i < b.size() && a[i] == b[i]) i++;
  for (; i + 1 < a.size(); i++) {
    if (isa<CXXCatchStmt>(a[i])) return true;
    std::vector<const VarDecl *> vs;
    if (auto *K = dyn_cast<CompoundStmt>(a[i])) { for (auto *X : K->body()) { if (X == a[i + 1]) break; if (auto *D = dyn_cast<DeclStmt>(X)) for (auto *V : D->decls()) if (auto *W = dyn_cast<VarDecl>(V)) vs.push_back(W); } }
    else for (auto *X : a[i]->children()) if (X && X != a[i + 1]) if (auto *D = dyn_cast<DeclStmt>(X)) for (auto *V : D->decls()) if (auto *W = dyn_cast<VarDecl>(V)) vs.push_back(W);
    for (auto *V : vs) if (V->hasLocalStorage() && !V->getType()->isReferenceType() && u.destructible(V->getType())) return true;
  }
  return false;
}

void Body::jump(const void *target, int kind) {
  std::vector<size_t> crossed;
  for (size_t i = levels.size(); i-- > 0;) {
    Level &l = levels[i];
    bool hit = kind == 0 ? l.brk == target : kind == 1 ? l.cont == target : l.targets.count(static_cast<const LabelDecl *>(target)) != 0;
    if (!hit) { crossed.push_back(i); continue; }
    if (kind == 2) {
      auto *L = static_cast<const LabelDecl *>(target);
      int to = l.targets[L];
      auto d = doors.find(L);
      if (d != doors.end() && d->second.around == l.labels) line(d->second.var + " = " + std::to_string(d->second.part));
      for (size_t k = l.flags.size(); k-- > 0;) if (l.flags[k].part >= to) line("if " + l.flags[k].on + " { " + l.flags[k].on + " = false; " + l.flags[k].destroy + " }");
      line(l.pc + " = " + std::to_string(to));
    }
    if (crossed.empty()) { leave(i, kind); return; }
    int code = 0;
    for (auto &j : jumps) if (j.target == (kind == 2 ? l.labels : target) && j.kind == kind) code = j.code;
    if (!code) { code = jumps.size() + 1; jumps.push_back({kind == 2 ? l.labels : target, kind, code}); }
    for (size_t k : crossed) levels[k].pending.insert(code);
    usesJump = true;
    line("jmp = " + std::to_string(code));
    line("break");
    return;
  }
  // Into another branch: when that ends in a `return` or `throw`, the same statements stand here once more.
  if (kind == 2) {
    auto t = tailOf.find(static_cast<const LabelDecl *>(target));
    if (t != tailOf.end()) {
      if (leavesObjects(going, static_cast<const LabelDecl *>(target)->getStmt())) u.fail(going->getBeginLoc(), "goto out of a block with objects that are destroyed");
      line("{");
      ind++;
      for (auto *X : t->second) stmt(X);
      ind--;
      line("}");
      return;
    }
  }
  u.fail(SourceLocation(), "jump out of nowhere, kind " + std::to_string(kind));
}

void Body::leave(size_t i, int kind) {
  if (kind == 1 && levels[i].update) {
    // As if it stood at the end of the loop's body.
    std::vector<Level> rest(levels.begin() + i, levels.end());
    auto up = levels[i].update;
    levels.resize(i);
    up();
    levels.insert(levels.end(), rest.begin(), rest.end());
  }
  line(kind == 0 ? "break" : "continue");
}

/// After a loop: goes on with the jumps that only passed through it.
void Body::after() {
  std::set<int> p;
  p.swap(pendingOf);
  for (int code : p) {
    const Jump j = jumps[code - 1];
    if (levels.empty()) u.fail(SourceLocation(), "jump lost");
    Level &o = levels.back();
    line("if jmp == " + std::to_string(code) + " {");
    ind++;
    bool hit = j.kind == 0 ? o.brk == j.target : j.kind == 1 ? o.cont == j.target : o.labels == j.target;
    if (hit) { line("jmp = 0"); leave(levels.size() - 1, j.kind); } else line("break");
    ind--;
    line("}");
  }
}

// ---------------------------------------------------------------- switch

void Body::tailBreaks(const Stmt *S, const Stmt *T, llvm::DenseSet<const Stmt *> &r) {
  if (!S) return;
  if (isa<BreakStmt>(S)) { if (breakOf.lookup(S) == T) r.insert(S); }
  else if (auto *K = dyn_cast<CompoundStmt>(S)) { if (!K->body_empty() && !looped(K)) tailBreaks(K->body_back(), T, r); }      // out of the loop of a block with labels it is a real `break`
  else if (auto *I = dyn_cast<IfStmt>(S)) { if (I->isConstexpr()) return; tailBreaks(I->getThen(), T, r); tailBreaks(I->getElse(), T, r); }
}
int Body::breaksTo(const Stmt *in, const Stmt *t) {
  if (!in || isa<LambdaExpr>(in)) return 0;
  if (isa<BreakStmt>(in)) return breakOf.lookup(in) == t;
  int n = 0;
  for (auto *K : in->children()) n += breaksTo(K, t);
  return n;
}

void Body::switchStmt(const SwitchStmt *S) {
  uint64_t m = cur;
  bool scope = S->getInit() || S->getConditionVariable();
  if (scope) { line("{"); ind++; }
  if (S->getInit()) stmt(S->getInit());
  if (S->getConditionVariable()) declare(S->getConditionVariable());
  std::string sel = cond(S->getCond(), false, true), st = u.bty(S->getCond()->getType());
  struct Group { std::vector<const Expr *> labels; bool dflt = false; std::vector<const Stmt *> body; };
  std::vector<Group> gs;
  std::vector<const Stmt *> top;
  // `case 1: { a(); case 2: b(); }` is `case 1: a(); case 2: b();`, when nothing is destroyed at the end of the block.
  llvm::DenseSet<const Stmt *> opened;
  std::function<void(const Stmt *)> flat = [&](const Stmt *X) {
    top.push_back(X);
    const Stmt *Y = X;
    while (auto *K = dyn_cast<SwitchCase>(Y)) Y = K->getSubStmt();
    auto *K = dyn_cast<CompoundStmt>(Y);
    if (!K || std::none_of(K->body_begin(), K->body_end(), [](const Stmt *Z) { return isa<SwitchCase>(Z); })) return;
    for (auto *Z : K->body()) if (auto *D = dyn_cast<DeclStmt>(Z)) for (auto *W : D->decls()) if (auto *V = dyn_cast<VarDecl>(W)) if (V->getType()->isReferenceType() || u.destructible(V->getType())) return;
    opened.insert(Y);
    for (auto *Z : K->body()) flat(Z);
  };
  if (auto *K = dyn_cast<CompoundStmt>(S->getBody())) for (auto *X : K->body()) flat(X); else flat(S->getBody());
  for (auto *X : top) {
    const Stmt *Y = X;
    bool fresh = false;
    while (auto *K = dyn_cast<SwitchCase>(Y)) {
      if (!fresh && (gs.empty() || !gs.back().body.empty())) gs.emplace_back();
      fresh = true;
      if (auto *CS = dyn_cast<CaseStmt>(K)) { if (CS->getRHS()) u.fail(CS->getBeginLoc(), "range of cases"); gs.back().labels.push_back(CS->getLHS()); } else gs.back().dflt = true;
      Y = K->getSubStmt();
    }
    if (gs.empty()) { if (isa<DeclStmt>(Y)) u.fail(Y->getBeginLoc(), "declaration before the first case"); continue; }
    if (!opened.count(Y)) gs.back().body.push_back(Y);
  }
  // Statements with labels to which something among them jumps are a block of their own.
  for (auto &g : gs) if (std::any_of(g.body.begin(), g.body.end(), [](const Stmt *X) { return isa<LabelStmt>(X); })) {
    llvm::SmallVector<Stmt *, 8> all;
    for (auto *X : g.body) all.push_back(const_cast<Stmt *>(X));
    auto *B = CompoundStmt::Create(C, all, FPOptionsOverride(), all.front()->getBeginLoc(), all.back()->getEndLoc());
    if (looped(B)) g.body = {B};
  }
  auto pattern = [&](const Group &g) {
    std::string p;
    for (auto *E : g.labels) {
      Val v;
      const Expr *X = E->IgnoreParenImpCasts();
      if (auto *K = dyn_cast<ConstantExpr>(X)) X = K->getSubExpr()->IgnoreParenImpCasts();
      auto *R = dyn_cast<DeclRefExpr>(X);
      if (R && isa<EnumConstantDecl>(R->getDecl()) && u.bty(X->getType()) == st) v = rv(X);
      else v = number(E->EvaluateKnownConstInt(C), S->getCond()->getType());
      // A name without a dot and in lower case would be a new variable here. The linker takes care of that.
      if (v.s.size() > 2 && v.s[0] == ir::OPEN && v.s[1] == 'N') v.s[1] = 'A';
      p += (p.empty() ? "" : " | ") + v.s;
    }
    return p;
  };
  auto done = [&](const Group &g) { for (auto *X : g.body) if (!completes(X)) return true; return false; };
  bool through = false, inside = false;
  for (size_t i = 0; i < gs.size(); i++) {
    if (i + 1 < gs.size() && !done(gs[i])) through = true;
    llvm::DenseSet<const Stmt *> t;
    if (!gs[i].body.empty()) tailBreaks(gs[i].body.back(), S, t);
    int all = 0;
    for (auto *X : gs[i].body) all += breaksTo(X, S);
    if (all == int(t.size())) tails.insert(t.begin(), t.end()); else inside = true;
  }
  std::vector<std::vector<const Stmt *>> parts;
  for (auto &g : gs) parts.push_back(g.body);
  share(parts);
  Level l;
  l.brk = S;
  if (gs.empty()) { if (sel.find('(') != std::string::npos) line("let _ = " + sel); }
  else if (through) {
    // A case that runs into the next one: every case from the entry on runs until a break.
    std::function<void(const Stmt *)> undo = [&](const Stmt *X) { if (!X) return; if (isa<BreakStmt>(X)) tails.erase(X); for (auto *K : X->children()) undo(K); };
    for (auto &g : gs) for (auto *X : g.body) undo(X);
    std::string at = fresh("go"), b = "let " + at + ": i32 = match " + sel + " { ";
    int dflt = gs.size();
    for (size_t i = 0; i < gs.size(); i++) {
      if (gs[i].dflt) dflt = i;
      if (!gs[i].labels.empty()) b += pattern(gs[i]) + " => " + std::to_string(i) + ", ";
    }
    line(b + "_ => " + std::to_string(dflt) + " }");
    once(l, [&] {
      bool over = false;
      for (size_t i = 0; i < gs.size(); i++) {
        uint64_t k = cur;
        line("if " + at + (over ? " == " : " <= ") + std::to_string(i) + " {");
        ind++;
        for (auto *X : gs[i].body) stmt(X);
        ind--;
        line("}");
        cur = k;
        over = done(gs[i]);
      }
      return true;
    });
  } else {
    auto match = [&] {
      line("match " + sel + " {");
      ind++;
      bool dflt = false;
      auto arm = [&](const std::string &p, const Group &g) {
        uint64_t k = cur;
        line(p + " => {");
        ind++;
        for (auto *X : g.body) stmt(X);
        ind--;
        line("}");
        cur = k;
      };
      for (auto &g : gs) if (!g.dflt) arm(pattern(g), g);
      for (auto &g : gs) if (g.dflt) { dflt = true; arm("_", g); }
      if (!dflt) line("_ => {}");
      ind--;
      line("}");
    };
    if (inside) once(l, [&] { match(); return true; }); else match();
  }
  if (auto *K = dyn_cast<CompoundStmt>(S->getBody())) comments(K->getRBracLoc());
  if (scope) { ind--; line("}"); }
  cur = m;
}

// ---------------------------------------------------------------- return, try

void Body::returnStmt(const ReturnStmt *S) {
  const Expr *E = S->getRetValue();
  if (!E || pure.self) {
    if (E) u.see(E);
    line(value && ctor ? "return this" : "return");
    return;
  }
  uint64_t m = cur;
  Full x;
  begin(x);
  QualType T = F->getReturnType();
  std::string r = "return";
  if (T->isVoidType()) effect(E);
  else if (T->isReferenceType()) r += " " + addr(E).s;
  else if (u.isMem(T)) {
    const VarDecl *V = S->getNRVOCandidate();
    if (V && V->isNRVOVariable() && locals.count(V) && locals[V].k == Local::Addr && C.hasSameUnqualifiedType(V->getType(), T) && !hoisted.count(V)) { u.see(E); auto it = nrvoFlags.find(V); if (it != nrvoFlags.end()) hoist(it->second + " = true", Fx()); }
    else agg(E, "ret");
  } else { Val v = E->isGLValue() ? load(lv(E), T) : rv(E); r += " " + v.s; }
  end(x);
  for (auto &p : x.top.pre) line(p);
  for (auto &a : x.after) line(a);
  line(r);
  cur = m;
}

void Body::tryStmt(const CXXTryStmt *S) {
  std::string e = fresh("e");
  auto join = [](const std::vector<std::string> &v) { std::string s; for (auto &l : v) s += l + "\n"; return s; };
  auto around = seen;
  seen.clear();
  for (auto &l : locals) if (l.second.k == Local::Reg) seen.push_back(l.first);
  auto body = capture([&] { scoped(S->getTryBlock()); });
  seen = around;
  auto handler = capture([&] {
    ind++;
    bool all = false, first = true;
    reads();
    writes();
    for (unsigned i = 0; i < S->getNumHandlers() && !all; i++) {
      auto *H = S->getHandler(i);
      if (u.lose(H, "handler")) continue;
      Counted counted(*this, H);
      uint64_t m = cur;
      auto *V = H->getExceptionDecl();
      std::string o;
      if (V) {
        QualType T = V->getType().getNonReferenceType().getUnqualifiedType();
        o = "rt.catch_as(" + e + ", " + mark('I', std::to_string(u.typeId(T))) + ", mem)";
        line(std::string(first ? "" : "} else ") + "if " + o + " != 0 {");
      } else { all = true; line(first ? "{" : "} else {"); }
      first = false;
      ind++;
      line("rt.begin_catch(" + e + ", mut mem)");
      line("defer " + mark('R', "rt.end_catch", {e}));
      if (V && V->getIdentifier()) {
        std::string n = local(V->getNameAsString());
        Local &L = locals[V];
        L.name = n;
        QualType T = V->getType();
        if (T->isReferenceType()) { L.k = Local::Ref; line("let " + n + ": u64 = " + o); }
        else if (u.isMem(T)) {
          L.k = Local::Addr;
          line("let " + n + " = " + slot(u.size(T), u.alignOf(T)));
          Full x;
          begin(x);
          const CXXConstructorDecl *K = nullptr;
          if (auto *I = V->getInit()) if (auto *CE = dyn_cast<CXXConstructExpr>(I->IgnoreImplicit())) K = CE->getConstructor();
          if (K && !K->isTrivial()) hoist(mark('C', std::to_string(u.sym(GlobalDecl(K, Ctor_Complete))), {n, o}), Fx()); else copy(n, atom(o, "u64"), T);
          end(x);
          for (auto &p : x.top.pre) line(p);
          if (u.destructible(T)) line("defer " + destroy(T, n));
        } else if (taken.count(V)) {
          L.k = Local::Addr;
          line("let " + n + " = " + slot(u.size(T), u.alignOf(T)));
          line(memory("set_" + u.bty(T), {n, memory(u.bty(T), {o})}));
        } else { L.k = Local::Reg; line("let " + n + ": " + u.bty(T) + " = " + loadAt(atom(o, "u64"), T).s); }
      }
      if (isa<CompoundStmt>(H->getHandlerBlock())) compound(cast<CompoundStmt>(H->getHandlerBlock())); else stmt(H->getHandlerBlock());
      ind--;
      cur = m;
    }
    if (!all) { line("} else {"); ind++; line(mark('J', "", {"fail Ex { v: " + e + " }"})); ind--; }
    line("}");
    ind--;
  });
  lines.push_back(mark('Y', std::string(4 * ind, ' ') + ";" + e, {join(body), join(handler)}));
}
