// Calls, and objects that come into being in memory.
#include "emit.h"
#include "clang/Basic/Builtins.h"

using namespace clang;

static llvm::ArrayRef<const Expr *> list(const CallExpr *E, unsigned from) { return llvm::ArrayRef<const Expr *>(E->getArgs() + from, E->getNumArgs() - from); }

/// Calls a function that touches no memory: objects go in and out as values.
Val Body::valueCall(const FunctionDecl *D, const Expr *self, bool arrow, llvm::ArrayRef<const Expr *> args, const LV *object) {
  const Pure &p = u.pure(D);
  auto *M = dyn_cast<CXXMethodDecl>(D);
  bool method = M && !M->isStatic() && u.repr(M->getParent()).kind != 0;
  std::deque<Val> vs;
  size_t base = pend.size();
  LV place;
  // What goes in for a reference has to be read when the function runs, after the other arguments. Until then `vs` has the address.
  struct Late { size_t i; LV l; QualType T; };
  std::vector<Late> late;
  auto later = [&](const LV &l, QualType T) {
    late.push_back({vs.size(), l, T});
    vs.push_back(l.k == LV::Reg ? atom("", "") : l.a);
    pend.push_back(&vs.back());
  };
  if (method && !isa<CXXConstructorDecl>(M)) {
    QualType T = C.getCanonicalTagType(M->getParent());
    if (object) place = *object;
    else if (arrow) {
      if (value && isa<CXXThisExpr>(self->IgnoreParenImpCasts())) { place.k = LV::Reg; place.a = atom("this", u.bty(T)); place.var = this; place.a.fx.r.push_back(this); }
      else place.a = rv(self);
    } else if (self->isGLValue()) place = lv(self);
    else { place.k = LV::Reg; place.a = rv(self); }
    if (p.mutThis && place.k == LV::Reg && !place.var) { spill(place.a); place.var = self; }
    if (p.mutThis && place.k == LV::Mem) {
      vs.push_back(place.a);
      pend.push_back(&vs.back());
      settle(vs.back());
      place.a = vs.back();
    } else if (arrow || self->isGLValue()) later(place, T);
    else vs.push_back(place.a);
    if (pend.size() == base) pend.push_back(&vs.back());
  } else if (self && self->HasSideEffects(C)) effect(self);     // the method does not look at its object
  else if (self) u.drop(self);
  size_t first = vs.size();
  for (unsigned i = 0; i < args.size(); i++) {
    const Expr *A = args[i];
    QualType T = i < D->getNumParams() ? D->getParamDecl(i)->getType().getNonReferenceType() : A->getType();
    if (A->isGLValue()) later(lv(A), T);
    else { vs.push_back(rv(A)); pend.push_back(&vs.back()); }
    for (size_t k = 0; k + 1 < vs.size(); k++) if (clashReg(vs[k].fx, vs.back().fx)) spill(vs[k]);
  }
  for (auto &x : late) {
    Fx f = x.l.a.fx;
    if (x.l.k == LV::Reg) f.r.push_back(x.l.var);
    for (size_t j = x.i + 1; j < vs.size(); j++) if ((x.l.k != LV::Reg && vs[j].fx.wr && !vs[j].fx.quiet) || clashReg(f, vs[j].fx)) spill(vs[j]);
  }
  for (auto &x : late) {
    if (x.l.k != LV::Reg) x.l.a = vs[x.i];
    vs[x.i] = load(x.l, x.T);
  }
  // A method that changes its object works on a copy: what the arguments do comes before the copy is made.
  if (p.mutThis && place.k == LV::Mem) for (size_t j = 1; j < vs.size(); j++) if (vs[j].fx.wr && !vs[j].fx.quiet) spill(vs[j]);
  Val r;
  r.ty = p.self ? "" : u.bty(D->getReturnType());
  if (isa<CXXConstructorDecl>(D)) r.ty = u.bty(C.getCanonicalTagType(M->getParent()));
  std::vector<std::string> a;
  for (auto &v : vs) { a.push_back(v.s); r.fx |= v.fx; }
  int s = u.sym(isa<CXXConstructorDecl>(D) ? GlobalDecl(cast<CXXConstructorDecl>(D), Ctor_Complete) : GlobalDecl(D));
  pend.resize(base);
  if (!p.mutThis) {
    r.s = mark('C', std::to_string(s), a);
    return r;
  }
  (void)first;
  // The method changes its object.
  QualType T = C.getCanonicalTagType(M->getParent());
  std::string obj;
  if (place.k == LV::Reg) {
    obj = place.a.s;
    // An argument that reads the object, too, does that before.
    for (size_t j = 1; j < vs.size(); j++) if (std::find(vs[j].fx.r.begin(), vs[j].fx.r.end(), place.var) != vs[j].fx.r.end()) { spill(vs[j]); a[j] = vs[j].s; }
    r.fx.w.push_back(place.var);
  }
  else {
    Val v = loadAt(place.a, T);
    obj = fresh("t");
    hoist("let " + obj + ": " + v.ty + " = " + v.s, v.fx);
    a[0] = obj;
  }
  a[0] = "mut " + a[0];
  std::string text = mark('C', std::to_string(s), a);
  Val res = atom("()", "");
  if (r.ty.empty()) hoist(text, r.fx);
  else { std::string t = fresh("t"); hoist("let " + t + ": " + r.ty + " = " + text, r.fx); res = atom(t, r.ty); }
  if (place.k == LV::Mem) { Pend pr(*this, res); store(place, atom(obj, u.bty(T)), T); }
  return res;
}

Val Body::invoke(GlobalDecl GD, Val *self, std::vector<std::pair<const Expr *, QualType>> args, const std::string &dest, QualType ret, bool virt, bool variadic, SourceLocation L, unsigned fixed) {
  std::deque<Val> vs;
  size_t base = pend.size();
  auto push = [&](Val v) {
    vs.push_back(std::move(v));
    pend.push_back(&vs.back());
    for (size_t k = 0; k + 1 < vs.size(); k++) if (clashReg(vs[k].fx, vs.back().fx)) spill(vs[k]);
  };
  if (self) push(*self);
  std::vector<std::pair<const Expr *, QualType>> extra;
  for (unsigned i = 0; i < args.size(); i++) {
    const Expr *A = args[i].first;
    QualType T = args[i].second;
    if (variadic && i >= fixed) { extra.push_back(args[i]); continue; }
    if (T->isReferenceType()) push(addr(A));
    else if (u.isMem(T)) push(A->isGLValue() ? lv(A).a : atom(tmp(A), "u64"));
    else push(rv(A));
  }
  std::string tail;
  if (variadic) {
    // The other arguments lie in memory, 8 bytes each.
    tail = "0";
    if (!extra.empty()) {
      tail = slot(8 * extra.size(), 8);
      unsigned i = 0;
      for (auto &x : extra) {
        LV p;
        p.a = atom("(" + tail + ") + " + std::to_string(8 * i++), "u64");
        if (tail.find('+') == std::string::npos) p.a.s = tail + " + " + std::to_string(8 * (i - 1));
        else { uint64_t o = std::stoull(tail.substr(tail.rfind(' ') + 1)); p.a.s = plus("fp", o + 8 * (i - 1)); }
        QualType T = x.first->getType();
        if (u.isMem(T)) { Val v = lv(x.first).a; store(p, v, C.VoidPtrTy); continue; }
        Val v = rv(x.first);
        std::string t = v.ty;
        if (t == "f64") store(p, v, C.DoubleTy);
        else store(p, conv(v, "u64", t), C.UnsignedLongTy);
      }
    }
  }
  Val r;
  std::vector<std::string> a;
  if (!dest.empty()) a.push_back(dest);
  for (auto &v : vs) { a.push_back(v.s); r.fx |= v.fx; }
  if (variadic) a.push_back(tail);
  pend.resize(base);
  bool quiet = !virt && dest.empty() && (!r.fx.wr || r.fx.quiet) && u.quiet(cast<FunctionDecl>(GD.getDecl()));
  r.fx.touch();
  r.fx.quiet = quiet;
  r.ty = ret->isReferenceType() ? "u64" : u.isMem(ret) ? "" : u.bty(ret);
  r.s = mark(virt ? 'V' : 'C', std::to_string(u.sym(GD)), a);
  return r;
}

Val Body::call(const CallExpr *E, const std::string &dest) {
  if (auto *P = dyn_cast<CXXPseudoDestructorExpr>(E->getCallee()->IgnoreParens())) { effect(P); return atom("()", ""); }
  auto *D = E->getDirectCallee();
  QualType RT = E->getCallReturnType(C);
  // A static method called through an object, which counts for nothing but is evaluated.
  if (D && !isa<CXXMemberCallExpr>(E)) if (auto *ME = dyn_cast<MemberExpr>(E->getCallee()->IgnoreParenImpCasts())) effect(ME->getBase());
  if (D) {
    if (unsigned id = D->getBuiltinID()) {
      Val v = builtin(E, id);
      if (v.ty != "?") return v;
    }
    if (u.pure(D).pure) {
      auto *M = dyn_cast<CXXMethodDecl>(D);
      bool op = isa<CXXOperatorCallExpr>(E) && M && !M->isStatic();
      const Expr *self = nullptr;
      bool arrow = false;
      if (auto *X = dyn_cast<CXXMemberCallExpr>(E)) { auto *ME = cast<MemberExpr>(X->getCallee()->IgnoreParens()); self = ME->getBase(); arrow = ME->isArrow(); }
      else if (op) self = E->getArg(0);
      bool selfRet = u.pure(D).self;
      if (selfRet) { LV l = lv(E); return load(l, E->getType()); }
      return valueCall(D, self, arrow, list(E, op ? 1 : 0));
    }
  }
  std::string out = dest;
  if (u.isMem(RT) && !RT->isReferenceType() && out.empty()) out = slot(u.size(RT), u.alignOf(RT));
  auto *P = D ? D->getType()->getAs<FunctionProtoType>() : nullptr;
  std::vector<std::pair<const Expr *, QualType>> args;
  auto collect = [&](llvm::ArrayRef<const Expr *> A, const FunctionProtoType *P) {
    for (unsigned i = 0; i < A.size(); i++) args.push_back({A[i], P && i < P->getNumParams() ? P->getParamType(i) : A[i]->getType()});
  };
  if (auto *X = dyn_cast<CXXMemberCallExpr>(E)) {
    auto *ME = dyn_cast<MemberExpr>(X->getCallee()->IgnoreParens());
    if (!ME) {
      // Through a pointer to a member.
      auto *B = cast<BinaryOperator>(X->getCallee()->IgnoreParens());
      Val o = B->getOpcode() == BO_PtrMemD ? lv(B->getLHS()).a : rv(B->getLHS());
      Pend po(*this, o);
      Val f = rv(B->getRHS());
      Pend pf(*this, f);
      auto *FP = B->getRHS()->getType()->castAs<MemberPointerType>()->getPointeeType()->castAs<FunctionProtoType>();
      std::deque<Val> vs;
      size_t base = pend.size();
      for (unsigned i = 0; i < E->getNumArgs(); i++) { vs.push_back(FP->getParamType(i)->isReferenceType() ? addr(E->getArg(i)) : u.isMem(FP->getParamType(i)) ? atom(tmp(E->getArg(i)), "u64") : rv(E->getArg(i))); pend.push_back(&vs.back()); }
      std::vector<std::string> a = {f.s};
      if (!out.empty()) a.push_back(out);
      a.push_back(o.s);
      for (auto &v : vs) a.push_back(v.s);
      pend.resize(base);
      Val r;
      r.fx.touch();
      r.ty = RT->isReferenceType() ? "u64" : u.isMem(RT) ? "" : u.bty(RT);
      r.s = mark('P', std::to_string(u.ftype(QualType(FP, 0), true)), a);
      return r;
    }
    auto *M = X->getMethodDecl();
    if (isa<CXXDestructorDecl>(M)) {
      Val o = ME->isArrow() ? rv(ME->getBase()) : lv(ME->getBase()).a;
      auto *DD = cast<CXXDestructorDecl>(M);
      if (DD->isTrivial()) { if (o.fx.wr) return o; return atom("()", ""); }
      return invoke(GlobalDecl(DD, Dtor_Complete), &o, {}, "", C.VoidTy, M->isVirtual() && !ME->hasQualifier(), false, E->getExprLoc(), 0);
    }
    if (M->isStatic()) { effect(ME->getBase()); collect(list(E, 0), P); return invoke(M, nullptr, args, out, RT, false, M->isVariadic(), E->getExprLoc(), M->getNumParams()); }
    Val o = ME->isArrow() ? rv(ME->getBase()) : ME->getBase()->isGLValue() ? addr(ME->getBase()) : u.isMem(ME->getBase()->getType()) ? atom(tmp(ME->getBase()), "u64") : addr(ME->getBase());
    if (!ME->isArrow() && !ME->getBase()->isGLValue() && !u.isMem(ME->getBase()->getType())) { /* addr made a copy */ }
    if ((M->isCopyAssignmentOperator() || M->isMoveAssignmentOperator()) && M->isTrivial()) {
      { Pend po(*this, o); settle(o); }
      Val v = lv(E->getArg(0)).a;
      { Now n(*this, E); copy(o.s, v, C.getCanonicalTagType(M->getParent())); }
      return o;
    }
    collect(list(E, 0), P);
    bool virt = M->isVirtual() && !ME->hasQualifier() && !M->hasAttr<FinalAttr>() && !M->getParent()->isEffectivelyFinal();
    return invoke(M, &o, args, out, RT, virt, M->isVariadic(), E->getExprLoc(), M->getNumParams());
  }
  if (auto *O = dyn_cast<CXXOperatorCallExpr>(E)) {
    auto *M = dyn_cast_or_null<CXXMethodDecl>(D);
    if (M && !M->isStatic()) {
      const Expr *S = E->getArg(0);
      if ((M->isCopyAssignmentOperator() || M->isMoveAssignmentOperator()) && M->isTrivial()) return lv(E).a;
      if (O->isAssignmentOp() && E->getNumArgs() == 2) {
        // The right side first.
        QualType PT = P->getParamType(0);
        const Expr *A = E->getArg(1);
        Val a = PT->isReferenceType() ? addr(A) : u.isMem(PT) ? (A->isGLValue() ? lv(A).a : atom(tmp(A), "u64")) : rv(A);
        Pend pa(*this, a);
        Val o = S->isGLValue() ? addr(S) : atom(tmp(S), "u64");
        Pend po(*this, o);
        if (clash(a.fx, o.fx)) spill(a);
        Val r;
        r.fx = a.fx; r.fx |= o.fx;
        r.fx.touch();
        r.ty = RT->isReferenceType() ? "u64" : u.isMem(RT) ? "" : u.bty(RT);
        std::vector<std::string> v;
        if (!out.empty()) v.push_back(out);
        v.push_back(o.s);
        v.push_back(a.s);
        bool virt = M->isVirtual();
        r.s = mark(virt ? 'V' : 'C', std::to_string(u.sym(M)), v);
        return r;
      }
      Val o = S->isGLValue() ? addr(S) : u.isMem(S->getType()) ? atom(tmp(S), "u64") : addr(S);
      collect(list(E, 1), P);
      return invoke(M, &o, args, out, RT, M->isVirtual() && !M->getParent()->isEffectivelyFinal(), M->isVariadic(), E->getExprLoc(), M->getNumParams());
    }
    if (!D) u.fail(E->getExprLoc(), "operator without a function");
    if (O->isAssignmentOp() && E->getNumArgs() == 2) {
      const Expr *A = E->getArg(1);
      QualType PT = P->getParamType(1);
      Val a = PT->isReferenceType() ? addr(A) : u.isMem(PT) ? (A->isGLValue() ? lv(A).a : atom(tmp(A), "u64")) : rv(A);
      Pend pa(*this, a);
      Val o = P->getParamType(0)->isReferenceType() ? addr(E->getArg(0)) : rv(E->getArg(0));
      Pend po(*this, o);
      if (clash(a.fx, o.fx)) spill(a);
      Val r;
      r.fx.touch();
      r.ty = RT->isReferenceType() ? "u64" : u.isMem(RT) ? "" : u.bty(RT);
      std::vector<std::string> v;
      if (!out.empty()) v.push_back(out);
      v.push_back(o.s);
      v.push_back(a.s);
      r.s = mark('C', std::to_string(u.sym(D)), v);
      return r;
    }
    collect(list(E, 0), P);
    return invoke(D, nullptr, args, out, RT, false, D->isVariadic(), E->getExprLoc(), D->getNumParams());
  }
  if (D) {
    if (D->isReplaceableGlobalAllocationFunction() && D->getOverloadedOperator() == OO_Delete) { Val v = rv(E->getArg(0)); return runtime("c.free", {v}, "", true, true); }
    if (D->isReplaceableGlobalAllocationFunction() && D->getOverloadedOperator() == OO_New) { Val v = rv(E->getArg(0)); return runtime("c.malloc", {v}, "u64", true, true); }
    collect(list(E, 0), P);
    return invoke(D, nullptr, args, out, RT, false, D->isVariadic(), E->getExprLoc(), D->getNumParams());
  }
  // Through a pointer to a function.
  Val f = rv(E->getCallee());
  Pend pf(*this, f);
  QualType FT = E->getCallee()->getType()->getPointeeType();
  auto *FP = FT->getAs<FunctionProtoType>();
  std::deque<Val> vs;
  size_t base = pend.size();
  for (unsigned i = 0; i < E->getNumArgs(); i++) {
    QualType T = FP && i < FP->getNumParams() ? FP->getParamType(i) : E->getArg(i)->getType();
    vs.push_back(T->isReferenceType() ? addr(E->getArg(i)) : u.isMem(T) ? (E->getArg(i)->isGLValue() ? lv(E->getArg(i)).a : atom(tmp(E->getArg(i)), "u64")) : rv(E->getArg(i)));
    pend.push_back(&vs.back());
  }
  std::vector<std::string> a = {f.s};
  if (!out.empty()) a.push_back(out);
  for (auto &v : vs) a.push_back(v.s);
  pend.resize(base);
  Val r;
  r.fx.touch();
  r.ty = RT->isReferenceType() ? "u64" : u.isMem(RT) ? "" : u.bty(RT);
  r.s = mark('P', std::to_string(u.ftype(FT)), a);
  return r;
}

Val Body::builtin(const CallExpr *E, unsigned id) {
  Val no;
  no.ty = "?";
  auto args = [&](unsigned n) {
    std::vector<Val> r;
    std::deque<Val> vs;
    size_t base = pend.size();
    for (unsigned i = 0; i < n; i++) { vs.push_back(rv(E->getArg(i))); pend.push_back(&vs.back()); }
    pend.resize(base);
    for (auto &v : vs) r.push_back(v);
    return r;
  };
  std::string t = E->getType()->isVoidType() ? "" : u.isMem(E->getType().getNonReferenceType()) ? "u64" : u.bty(E->getType().getNonReferenceType());
  auto fn = [&](const char *name, unsigned n, bool rd, bool wr) { return runtime(name, args(n), t, rd, wr); };
  switch (id) {
    case Builtin::BImove: case Builtin::BIforward: case Builtin::BIas_const: case Builtin::BImove_if_noexcept: return lv(E->getArg(0)).a;
    case Builtin::BIaddressof: case Builtin::BI__addressof: case Builtin::BI__builtin_addressof: return lv(E->getArg(0)).a;
    case Builtin::BI__builtin_expect: return rv(E->getArg(0));
    case Builtin::BI__builtin_constant_p: return number(0).lit ? conv(number(0), t, "u64") : no;
    case Builtin::BI__builtin_unreachable: return fn("rt.unreachable", 0, false, true);
    case Builtin::BI__builtin_trap: case Builtin::BI__builtin_debugtrap: return fn("rt.trap", 0, false, true);
    case Builtin::BI__builtin_assume: return atom("()", "");
    case Builtin::BI__builtin_prefetch: effect(E->getArg(0)); return atom("()", "");
    case Builtin::BI__builtin_launder: return rv(E->getArg(0));
    case Builtin::BI__builtin_clz: return fn("rt.clz32", 1, false, false);
    case Builtin::BI__builtin_clzl: case Builtin::BI__builtin_clzll: return fn("rt.clz64", 1, false, false);
    case Builtin::BI__builtin_ctz: return fn("rt.ctz32", 1, false, false);
    case Builtin::BI__builtin_ctzl: case Builtin::BI__builtin_ctzll: return fn("rt.ctz64", 1, false, false);
    case Builtin::BI__builtin_popcount: return fn("rt.popcount32", 1, false, false);
    case Builtin::BI__builtin_popcountl: case Builtin::BI__builtin_popcountll: return fn("rt.popcount64", 1, false, false);
    case Builtin::BI__builtin_bswap32: return fn("rt.bswap32", 1, false, false);
    case Builtin::BI__builtin_bswap64: return fn("rt.bswap64", 1, false, false);
    case Builtin::BI__builtin_fabs: case Builtin::BIfabs: return fn("c.fabs", 1, false, false);
    case Builtin::BI__builtin_huge_val: case Builtin::BI__builtin_inf: return atom("std.f64.INFINITY", t);
    case Builtin::BI__builtin_nan: u.drop(E->getArg(0)); return atom("std.f64.NAN", t);
    case Builtin::BI__builtin_huge_valf: case Builtin::BI__builtin_inff: return atom("std.f32.INFINITY", t);
    case Builtin::BI__builtin_nanf: u.drop(E->getArg(0)); return atom("std.f32.NAN", t);
    case Builtin::BI__builtin_isnan: case Builtin::BI__builtin_isinf: case Builtin::BI__builtin_isfinite: case Builtin::BI__builtin_signbit: {
      auto a = args(1);
      a[0] = conv(a[0], "f64", a[0].ty);
      return runtime(id == Builtin::BI__builtin_isnan ? "rt.isnan" : id == Builtin::BI__builtin_isinf ? "rt.isinf" : id == Builtin::BI__builtin_isfinite ? "rt.isfinite" : "rt.signbit", a, t, false, false);
    }
    case Builtin::BI__builtin_memcpy: case Builtin::BI__builtin_memmove: return fn("c.memmove", 3, true, true);
    case Builtin::BI__builtin_memset: return fn("c.memset", 3, true, true);
    case Builtin::BI__builtin_memcmp: return fn("c.memcmp", 3, true, false);
    case Builtin::BI__builtin_strlen: return fn("c.strlen", 1, true, false);
    case Builtin::BI__builtin_va_start: case Builtin::BI__va_start: {
      LV l = lv(E->getArg(0)->IgnoreParenImpCasts());
      store(l, atom("va", "u64"), C.VoidPtrTy);
      return atom("()", "");
    }
    case Builtin::BI__builtin_va_end: return atom("()", "");
    case Builtin::BI__builtin_va_copy: {
      LV l = lv(E->getArg(0)->IgnoreParenImpCasts());
      u.see(E->getArg(1));
      Val v = loadAt(lv(E->getArg(1)->IgnoreParenImpCasts()).a, C.VoidPtrTy);
      store(l, v, C.VoidPtrTy);
      return atom("()", "");
    }
    case Builtin::BI__builtin_add_overflow: case Builtin::BI__builtin_sub_overflow: case Builtin::BI__builtin_mul_overflow: {
      std::string w = u.bty(E->getArg(2)->getType()->getPointeeType());
      auto a = args(3);
      if (a[0].ty != w || a[1].ty != w) u.fail(E->getExprLoc(), "overflow check with mixed types");
      return runtime(std::string("rt.") + (id == Builtin::BI__builtin_add_overflow ? "add" : id == Builtin::BI__builtin_sub_overflow ? "sub" : "mul") + "_overflow_" + w, a, t, true, true);
    }
    case Builtin::BI__builtin_is_constant_evaluated: return atom("false", "bool");
    case Builtin::BI__builtin_operator_new: return fn("c.malloc", 1, true, true);
    case Builtin::BI__builtin_operator_delete: return fn("c.free", 1, true, true);
    default: break;
  }
  return no;
}

// ---------------------------------------------------------------- construction

Val Body::construct(const CXXConstructExpr *E) {
  auto *D = E->getConstructor();
  QualType T = E->getType();
  if (D->isTrivial() || E->isElidable()) {
    if (E->getNumArgs() == 0) return atom(u.zero(T), u.bty(T));
    const Expr *A = E->getArg(0);
    return A->isGLValue() ? load(lv(A), T) : rv(A);
  }
  if (u.pure(D).pure) return valueCall(D, nullptr, false, llvm::ArrayRef<const Expr *>(E->getArgs(), E->getNumArgs()));
  std::string a = slot(u.size(T), u.alignOf(T));
  constructAt(E, a);
  return loadAt(atom(a, "u64"), T);
}

void Body::constructAt(const CXXConstructExpr *E, const std::string &dest) {
  u.see(E);
  QualType T = E->getType();
  auto *D = E->getConstructor();
  if (auto *A = C.getAsConstantArrayType(T)) {
    // Every element with the same constructor.
    if (D->isTrivial()) { if (E->requiresZeroInitialization()) zeroAt(dest, T); return; }
    uint64_t n = 1;
    QualType ET = T;
    while (auto *X = C.getAsConstantArrayType(ET)) { n *= X->getSize().getZExtValue(); ET = X->getElementType(); }
    (void)A;
    std::string i = fresh("i");
    Fx fx;
    fx.touch();
    writes();
    auto body = innerStmts([&] {
      std::string p = fresh("p");
      region->pre.push_back("let " + p + " = " + dest + " + " + i + " * " + sizeOf(ET).s);
      std::vector<std::pair<const Expr *, QualType>> args;
      auto *P = D->getType()->castAs<FunctionProtoType>();
      for (unsigned k = 0; k < E->getNumArgs(); k++) args.push_back({E->getArg(k), P->getParamType(k)});
      if (!u.isMem(ET) && u.pure(D).pure) {
        LV l;
        l.a = atom(p, "u64");
        store(l, valueCall(D, nullptr, false, llvm::ArrayRef<const Expr *>(E->getArgs(), E->getNumArgs())), ET);
        region->pre.push_back(i + " += 1");
        return;
      }
      Val self = atom(p, "u64");
      Val v = invoke(GlobalDecl(D, Ctor_Complete), &self, args, "", C.VoidTy, false, false, E->getExprLoc(), 0);
      region->pre.push_back(v.s);
      region->pre.push_back(i + " += 1");
    }, fx);
    hoist("let " + i + ": u64 = 0", Fx());
    std::string loop = nest("while " + i + " < " + std::to_string(n) + " {", body, "}"), undo = undoLoop(i, std::to_string(n), dest, ET);
    hoist(undo.empty() ? loop : mark('X', "", {undo, loop, ""}), fx);
    return;
  }
  if (E->isElidable() && E->getNumArgs() && !E->getArg(0)->isGLValue()) { agg(E->getArg(0), dest); return; }
  if (E->requiresZeroInitialization()) zeroAt(dest, T);
  if (D->isTrivial()) {
    if (E->getNumArgs() == 0) return;
    const Expr *A = E->getArg(0);
    if (!u.isMem(T)) { LV l; l.a = atom(dest, "u64"); store(l, A->isGLValue() ? load(lv(A), T) : rv(A), T); return; }
    if (!A->isGLValue()) { agg(A, dest); return; }
    copy(dest, lv(A).a, T);
    return;
  }
  if (!u.isMem(T) && u.pure(D).pure) { LV l; l.a = atom(dest, "u64"); store(l, valueCall(D, nullptr, false, llvm::ArrayRef<const Expr *>(E->getArgs(), E->getNumArgs())), T); return; }
  std::vector<std::pair<const Expr *, QualType>> args;
  auto *P = D->getType()->castAs<FunctionProtoType>();
  for (unsigned k = 0; k < E->getNumArgs(); k++) args.push_back({E->getArg(k), k < P->getNumParams() ? P->getParamType(k) : E->getArg(k)->getType()});
  Val self = atom(dest, "u64");
  Val v = invoke(GlobalDecl(D, Ctor_Complete), &self, args, "", C.VoidTy, false, D->isVariadic(), E->getExprLoc(), D->getNumParams());
  hoist(v.s, v.fx);
}

/// A temporary object. It dies with the full expression, unless something keeps it.
std::string Body::tmp(const Expr *E, bool extended, const MaterializeTemporaryExpr *M) {
  QualType T = E->getType();
  auto k = kept.find(M);
  std::string a = k != kept.end() ? k->second.first : slot(u.size(T), u.alignOf(T));
  if (T->isArrayType() || E->getType()->isRecordType()) agg(E, a); else init(E, T, atom(a, "u64"));
  if (u.destructible(T)) {
    std::string d = destroy(T, a);
    if (k != kept.end()) full->after.push_back(k->second.second + " = true"); else if (extended) full->after.push_back("defer " + d); else cleanup(d);
  }
  return a;
}

/// Initializes memory with an expression.
void Body::init(const Expr *E, QualType T, Val dest) {
  if (T->isReferenceType()) {
    Pend pd(*this, dest);
    settle(dest);
    Val v = addr(E);
    LV l;
    l.a = dest;
    store(l, v, C.VoidPtrTy);
    return;
  }
  if (u.isMem(T)) { Pend pd(*this, dest); settle(dest); agg(E, dest.s); return; }
  Pend pd(*this, dest);
  if (auto *K = dyn_cast<CXXConstructExpr>(E->IgnoreImplicit())) if (!K->getConstructor()->isTrivial() && !u.pure(K->getConstructor()).pure) { u.see(E); settle(dest); constructAt(K, dest.s); return; }
  Val v = E->isGLValue() ? load(lv(E), T) : rv(E);
  if (clash(dest.fx, v.fx)) { Pend pv(*this, v); settle(dest); }
  pend.pop_back();
  struct Again { Body &b; Val &d; ~Again() { b.pend.push_back(&d); } } again{*this, dest};
  LV l;
  l.a = dest;
  store(l, v, T);
}

/// Builds an object that lives in memory only. `dest` can be used any number of times.
void Body::agg(const Expr *E, const std::string &dest) {
  if (u.lose(E, "object")) return;
  u.see(E);
  QualType T = E->getType();
  switch (E->getStmtClass()) {
    case Stmt::ParenExprClass: agg(cast<ParenExpr>(E)->getSubExpr(), dest); return;
    case Stmt::ConstantExprClass: agg(cast<ConstantExpr>(E)->getSubExpr(), dest); return;
    case Stmt::ExprWithCleanupsClass: agg(cast<ExprWithCleanups>(E)->getSubExpr(), dest); return;
    case Stmt::SubstNonTypeTemplateParmExprClass: agg(cast<SubstNonTypeTemplateParmExpr>(E)->getReplacement(), dest); return;
    case Stmt::CXXDefaultArgExprClass: agg(cast<CXXDefaultArgExpr>(E)->getExpr(), dest); return;
    case Stmt::CXXDefaultInitExprClass: agg(cast<CXXDefaultInitExpr>(E)->getExpr(), dest); return;
    case Stmt::CXXBindTemporaryExprClass: agg(cast<CXXBindTemporaryExpr>(E)->getSubExpr(), dest); return;
    case Stmt::MaterializeTemporaryExprClass: agg(cast<MaterializeTemporaryExpr>(E)->getSubExpr(), dest); return;
    case Stmt::CXXConstructExprClass: case Stmt::CXXTemporaryObjectExprClass: constructAt(cast<CXXConstructExpr>(E), dest); return;
    case Stmt::ImplicitValueInitExprClass: case Stmt::CXXScalarValueInitExprClass: zeroAt(dest, T); return;
    case Stmt::NoInitExprClass: return;
    case Stmt::InitListExprClass: initList(cast<InitListExpr>(E), dest); return;
    case Stmt::LambdaExprClass: lambda(cast<LambdaExpr>(E), dest); return;
    case Stmt::ImplicitCastExprClass: case Stmt::CStyleCastExprClass: case Stmt::CXXStaticCastExprClass: case Stmt::CXXFunctionalCastExprClass: case Stmt::CXXConstCastExprClass: {
      auto *K = cast<CastExpr>(E);
      if (K->getCastKind() == CK_LValueToRValue || K->getSubExpr()->isGLValue()) { copy(dest, lv(K->getSubExpr()).a, T); return; }
      agg(K->getSubExpr(), dest);
      return;
    }
    case Stmt::CallExprClass: case Stmt::CXXMemberCallExprClass: case Stmt::CXXOperatorCallExprClass: case Stmt::UserDefinedLiteralClass: {
      if (E->isGLValue()) { copy(dest, lv(E).a, T); return; }
      Val v = call(cast<CallExpr>(E), dest);
      hoist(v.s, v.fx);
      return;
    }
    case Stmt::ConditionalOperatorClass: {
      auto *K = cast<ConditionalOperator>(E);
      Expr::EvalResult R;
      if (K->getCond()->EvaluateAsRValue(R, C) && R.Val.isInt() && !R.HasSideEffects) { agg(R.Val.getInt().getBoolValue() ? K->getTrueExpr() : K->getFalseExpr(), dest); return; }
      Val c = truth(K->getCond());
      std::optional<Pend> pc(std::in_place, *this, c);
      Fx fx = c.fx;
      fx.write();
      auto a = innerStmts([&] { agg(K->getTrueExpr(), dest); }, fx), b = innerStmts([&] { agg(K->getFalseExpr(), dest); }, fx);
      pc.reset();
      hoist(nest("if " + c.s + " {", a, "}") + nest(" else {", b, "}"), fx);
      return;
    }
    case Stmt::BinaryOperatorClass: {
      auto *B = cast<BinaryOperator>(E);
      if (B->getOpcode() == BO_Comma) { effect(B->getLHS()); agg(B->getRHS(), dest); return; }
      LV l = assign(B, true);
      copy(dest, l.a, T);
      return;
    }
    case Stmt::CXXStdInitializerListExprClass: {
      // An array, its address and its length.
      auto *S = cast<CXXStdInitializerListExpr>(E)->getSubExpr();
      LV a = lv(S);
      auto *AT = C.getAsConstantArrayType(S->getType());
      auto *R = T->getAsCXXRecordDecl()->getDefinition();
      unsigned i = 0;
      for (auto *F : R->fields()) {
        LV l;
        l.a = add(atom(dest, "u64"), fieldOffset(F));
        if (i++ == 0) store(l, a.a, C.VoidPtrTy); else store(l, number(AT->getSize().getZExtValue()), C.UnsignedLongTy);
      }
      return;
    }
    case Stmt::StringLiteralClass: {
      auto *S = cast<StringLiteral>(E);
      uint64_t n = u.size(T);
      std::string b = S->getBytes().str();
      b.resize(n, '\0');
      copy(dest, atom(mark('S', std::to_string(u.str(b))), "u64"), T);
      return;
    }
    case Stmt::ArrayInitLoopExprClass: {
      auto *A = cast<ArrayInitLoopExpr>(E);
      uint64_t n = A->getArraySize().getZExtValue();
      LV src = lv(A->getCommonExpr()->getSourceExpr());
      Pend ps(*this, src.a);
      settle(src.a);
      opaque[A->getCommonExpr()] = src;
      QualType ET = C.getAsConstantArrayType(T)->getElementType();
      std::string i = fresh("i");
      Fx fx;
      fx.touch();
      hoist("let " + i + ": u64 = 0", Fx());
      loopIndex.push_back(i);
      auto body = innerStmts([&] { std::string p = fresh("p"); region->pre.push_back("let " + p + " = " + dest + " + " + i + " * " + sizeOf(ET).s); init(A->getSubExpr(), ET, atom(p, "u64")); region->pre.push_back(i + " += 1"); }, fx);
      loopIndex.pop_back();
      std::string loop = nest("while " + i + " < " + std::to_string(n) + " {", body, "}"), undo = undoLoop(i, std::to_string(n), dest, ET);
      hoist(undo.empty() ? loop : mark('X', "", {undo, loop, ""}), fx);
      return;
    }
    case Stmt::CXXParenListInitExprClass: {
      auto *P = cast<CXXParenListInitExpr>(E);
      auto *R = T->getAsCXXRecordDecl();
      if (!R) break;
      unsigned i = 0;
      auto I = P->getInitExprs();
      auto &L = C.getASTRecordLayout(R);
      Parts parts(*this);
      for (auto &B : R->bases()) { std::string at = plus(dest, L.getBaseClassOffset(B.getType()->getAsCXXRecordDecl()).getQuantity()); init(I[i++], B.getType(), atom(at, "u64")); parts.add(B.getType(), at); }
      for (auto *F : R->fields()) if (i < I.size()) { Val at = add(atom(dest, "u64"), fieldOffset(F)); init(I[i++], F->getType(), at); parts.add(F->getType(), at.s); }
      return;
    }
    case Stmt::CXXInheritedCtorInitExprClass: {
      // `using Base::Base;`: the constructor passes on what it got.
      auto *D = cast<CXXInheritedCtorInitExpr>(E)->getConstructor();
      if (!u.isMem(T) && u.pure(D).pure) break;
      std::vector<std::string> a = {dest};
      for (size_t i = 1; i < f.params.size(); i++) a.push_back(f.params[i].name);
      Fx fx;
      fx.touch();
      writes();
      hoist(mark('C', std::to_string(u.sym(GlobalDecl(D, Ctor_Complete))), a), fx);
      return;
    }
    case Stmt::CompoundLiteralExprClass: agg(cast<CompoundLiteralExpr>(E)->getInitializer(), dest); return;
    case Stmt::CXXThrowExprClass: throwExpr(cast<CXXThrowExpr>(E)); return;
    case Stmt::OpaqueValueExprClass: agg(cast<OpaqueValueExpr>(E)->getSourceExpr(), dest); return;
    case Stmt::VAArgExprClass: { Val v = rv(E); copy(dest, v, T); return; }
    default: break;
  }
  if (E->isGLValue()) { copy(dest, lv(E).a, T); return; }
  u.fail(E->getExprLoc(), std::string("object ") + E->getStmtClassName());
}

void Body::initList(const InitListExpr *E, const std::string &dest) {
  if (auto *S = E->getSemanticForm()) E = S;
  QualType T = E->getType();
  if (E->isTransparent()) { agg(E->getInit(0), dest); return; }
  if (auto *A = C.getAsConstantArrayType(T)) {
    QualType ET = A->getElementType();
    uint64_t n = A->getSize().getZExtValue(), sz = u.size(ET);
    const Expr *F = E->getArrayFiller();
    if (E->isStringLiteralInit()) { agg(E->getInit(0)->IgnoreParens(), dest); return; }
    bool zero = F && isa<ImplicitValueInitExpr>(F) && !u.destructible(ET);
    if (zero && E->getNumInits() < n) zeroAt(dest, T);
    auto at = [&](uint64_t i) { size_t p = dest.rfind(" + "); if (dest.compare(0, 2, "fp") == 0 && p != std::string::npos) return plus("fp", std::stoull(dest.substr(p + 3)) + i * sz); return plus(dest, i * sz); };
    Elements parts(*this, ET, dest, n);
    for (unsigned i = 0; i < E->getNumInits(); i++) { init(E->getInit(i), ET, atom(at(i), "u64")); parts.add(i); }
    if (!zero && F) for (uint64_t i = E->getNumInits(); i < n; i++) { init(F, ET, atom(at(i), "u64")); parts.add(i); }
    return;
  }
  auto *R = T->getAsRecordDecl()->getDefinition();
  if (R->isUnion()) {
    auto *F = E->getInitializedFieldInUnion();
    if (F && E->getNumInits()) init(E->getInit(0), F->getType(), atom(dest, "u64"));
    return;
  }
  unsigned i = 0;
  Parts parts(*this);
  if (auto *D = dyn_cast<CXXRecordDecl>(R)) {
    auto &L = C.getASTRecordLayout(R);
    for (auto &B : D->bases()) {
      if (i >= E->getNumInits()) break;
      auto *BD = B.getType()->getAsCXXRecordDecl();
      const Expr *I = E->getInit(i++);
      if (BD->isEmpty()) { effect(I); continue; }
      init(I, B.getType(), atom(plus(dest, L.getBaseClassOffset(BD).getQuantity()), "u64"));
      parts.add(B.getType(), plus(dest, L.getBaseClassOffset(BD).getQuantity()));
    }
  }
  for (auto *F : R->fields()) {
    if (F->isUnnamedBitField()) continue;
    if (i >= E->getNumInits()) break;
    const Expr *I = E->getInit(i++);
    if (F->isBitField()) { LV l; l.k = LV::Bits; l.bit = F; l.a = add(atom(dest, "u64"), fieldOffset(F)); Val v = rv(I); store(l, v, F->getType()); continue; }
    Val at = add(atom(dest, "u64"), fieldOffset(F));
    init(I, F->getType(), at);
    parts.add(F->getType(), at.s);
  }
}

void Body::lambda(const LambdaExpr *E, const std::string &dest) {
  auto *R = E->getLambdaClass();
  u.lambdas[E->getCallOperator()] = E;
  auto I = E->capture_init_begin();
  Parts parts(*this);
  for (auto *F : R->fields()) {
    const Expr *X = *I++;
    Val d = add(atom(dest, "u64"), fieldOffset(F));
    init(X, F->getType(), d);
    parts.add(F->getType(), d.s);
  }
}

// ---------------------------------------------------------------- new, delete, throw

Val Body::newExpr(const CXXNewExpr *E) {
  QualType T = E->getAllocatedType();
  auto *N = E->getOperatorNew();
  bool array = E->isArray();
  Val count = number(1);
  Val size = sizeOf(T);
  uint64_t cookie = 0;
  std::optional<Pend> pc;
  if (array) {
    count = rv(*E->getArraySize());
    count = conv(count, "u64", count.ty);
    pc.emplace(*this, count);
    settle(count);
    if (u.destructible(T) || E->doesUsualArrayDeleteWantSize()) cookie = std::max<uint64_t>(8, u.alignOf(T));
    size = count.lit && size.lit ? number(count.n * size.n) : bin("*", P_MUL, count, size, "u64");
    if (cookie) size = add(size, cookie);
  }
  Val p;
  bool placement = false;
  if (N->isReservedGlobalPlacementOperator()) { p = rv(E->getPlacementArg(0)); placement = true; }
  else if (N->isReplaceableGlobalAllocationFunction() || N->getBuiltinID()) p = runtime("c.malloc", {size}, "u64", true, true);
  else {
    std::vector<std::pair<const Expr *, QualType>> args;
    auto *P = N->getType()->castAs<FunctionProtoType>();
    for (unsigned i = 0; i < E->getNumPlacementArgs(); i++) args.push_back({E->getPlacementArg(i), P->getParamType(i + 1)});
    p = invoke(N, &size, args, "", N->getReturnType(), false, false, E->getExprLoc(), 0);
    placement = E->getNumPlacementArgs() != 0;
  }
  Pend pp(*this, p);
  if (p.fx.wr || p.fx.rd || p.s.size() > 40 || !p.fx.none()) spill(p);
  if (cookie) {
    LV l;
    l.a = atom(plus(p.s, cookie - 8), "u64");
    store(l, count, C.UnsignedLongTy);
    std::string t = fresh("t");
    hoist("let " + t + " = " + plus(p.s, cookie), Fx());
    p = atom(t, "u64");
  }
  const Expr *I = E->getInitializer();
  if (!array) {
    if (I) {
      size_t before = region->pre.size();
      init(I, T, p);
      // If the constructor fails, the memory goes back.
      if (!placement && region->pre.size() > before) {
        std::string l = region->pre.back(), undo = mark('R', "c.free", {p.s});
        if (l.size() > 2 && l[0] == ir::OPEN && l[1] == 'C') {
          region->pre.pop_back();
          guard(before, undo);
          region->pre.push_back(mark('Q', "", {undo, l}));
        } else guard(before, undo);
      }
    }
    return p;
  }
  if (!I) return p;
  if (auto *K = dyn_cast<CXXConstructExpr>(I->IgnoreImplicit())) {
    auto *D = K->getConstructor();
    u.see(K);
    if (D->isTrivial()) {
      if (K->requiresZeroInitialization()) { Fx fx; fx.write(); writes(); hoist(memory("zero", {p.s, bin("*", P_MUL, count, sizeOf(T), "u64").s}), fx); }
      return p;
    }
    std::string i = fresh("i");
    Fx fx;
    fx.touch();
    writes();
    QualType ET = C.getBaseElementType(T);
    auto body = innerStmts([&] {
      std::string q = fresh("p");
      region->pre.push_back("let " + q + " = " + p.s + " + " + i + " * " + sizeOf(ET).s);
      std::vector<std::pair<const Expr *, QualType>> args;
      auto *P = D->getType()->castAs<FunctionProtoType>();
      for (unsigned k = 0; k < K->getNumArgs(); k++) args.push_back({K->getArg(k), P->getParamType(k)});
      Val self = atom(q, "u64");
      if (!u.isMem(ET) && u.pure(D).pure) { LV l; l.a = self; store(l, valueCall(D, nullptr, false, llvm::ArrayRef<const Expr *>(K->getArgs(), K->getNumArgs())), ET); }
      else { Val v = invoke(GlobalDecl(D, Ctor_Complete), &self, args, "", C.VoidTy, false, false, E->getExprLoc(), 0); region->pre.push_back(v.s); }
      region->pre.push_back(i + " += 1");
    }, fx);
    hoist("let " + i + ": u64 = 0", Fx());
    std::string n = count.lit ? count.s : count.at(P_REL + 1), loop = nest("while " + i + " < " + n + " {", body, "}");
    std::string undo = undoLoop(i, n, p.s, ET, placement ? "" : mark('R', "c.free", {p.s + (cookie ? " - " + std::to_string(cookie) : "")}));
    hoist(undo.empty() ? loop : mark('X', "", {undo, loop, ""}), fx);
    return p;
  }
  if (isa<ImplicitValueInitExpr>(I->IgnoreImplicit())) { Fx fx; fx.write(); writes(); hoist(memory("zero", {p.s, bin("*", P_MUL, count, sizeOf(T), "u64").s}), fx); return p; }
  if (auto *L = dyn_cast<InitListExpr>(I->IgnoreImplicit())) {
    if (auto *S = L->getSemanticForm()) L = S;
    if (L->hasArrayFiller() && isa<ImplicitValueInitExpr>(L->getArrayFiller()) && !u.destructible(T)) { Fx fx; fx.write(); writes(); hoist(memory("zero", {p.s, bin("*", P_MUL, count, sizeOf(T), "u64").s}), fx); }
    size_t before = region->pre.size();
    {
      Elements parts(*this, T, p.s, L->getNumInits());
      for (unsigned i = 0; i < L->getNumInits(); i++) { init(L->getInit(i), T, atom(plus(p.s, i * u.size(T)), "u64")); parts.add(i); }
    }
    if (!placement) guard(before, mark('R', "c.free", {p.s + (cookie ? " - " + std::to_string(cookie) : "")}));
    return p;
  }
  u.fail(E->getExprLoc(), "new array with this initializer");
}

void Body::deleteExpr(const CXXDeleteExpr *E) {
  QualType T = E->getDestroyedType();
  Val p = rv(E->getArgument());
  Pend pp(*this, p);
  if (!p.fx.none() || p.s.size() > 40) spill(p);
  auto *R = T->getAsCXXRecordDecl();
  Fx fx;
  fx.touch();
  writes();
  std::vector<std::string> b;
  auto free = [&](const std::string &a) {
    auto *D = E->getOperatorDelete();
    if (D && !D->isReplaceableGlobalAllocationFunction() && !D->getBuiltinID()) {
      std::vector<std::string> v = {a};
      if (D->getNumParams() > 1) v.push_back(sizeOf(T).s);
      return mark('C', std::to_string(u.sym(D)), v);
    }
    return mark('R', "c.free", {a});
  };
  if (E->isArrayForm()) {
    if (u.destructible(T)) {
      uint64_t cookie = std::max<uint64_t>(8, u.alignOf(T));
      std::string i = fresh("i");
      b.push_back("let " + i + ": u64 = " + memory("u64", {p.s + " - 8"}));
      b.push_back("while " + i + " > 0 { " + i + " -= 1; " + destroy(T, p.s + " + " + i + " * " + sizeOf(T).s) + " }");
      b.push_back(free(p.s + " - " + std::to_string(cookie)));
    } else b.push_back(free(p.s));
  } else if (R && R->hasDefinition() && R->getDestructor() && R->getDestructor()->isVirtual()) {
    b.push_back(mark(R->isEffectivelyFinal() ? 'C' : 'V', std::to_string(u.sym(GlobalDecl(R->getDestructor(), Dtor_Deleting))), {p.s}));
  } else {
    if (u.destructible(T)) b.push_back(destroy(T, p.s));
    b.push_back(free(p.s));
  }
  hoist(nest("if " + p.s + " != 0 {", b, "}"), fx);
}

void Body::throwExpr(const CXXThrowExpr *E) {
  Fx fx;
  fx.touch();
  const Expr *S = E->getSubExpr();
  if (!S) { hoist(mark('J', "", {"fail rt.rethrow(mut mem)"}), fx); writes(); return; }
  QualType T = S->getType().getUnqualifiedType();
  std::string d = "0";
  if (u.destructible(T)) {
    auto *D = T->getAsCXXRecordDecl()->getDestructor();
    d = mark('F', std::to_string(u.sym(GlobalDecl(D, Dtor_Complete))));
  }
  std::string e = fresh("e");
  writes();
  hoist("let " + e + " = " + mark('R', "rt.exception", {sizeOf(T).s, mark('I', std::to_string(u.typeId(T))), d}), fx);
  init(S, T, atom(e, "u64"));
  hoist(mark('J', "", {"fail Ex { v: " + e + " }"}), fx);
}
