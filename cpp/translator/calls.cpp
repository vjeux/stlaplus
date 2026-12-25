// Calls, and objects that come into being in memory.
#include "emit.h"
#include "clang/Basic/Builtins.h"

using namespace clang;

static llvm::ArrayRef<const Expr *> list(const CallExpr *E, unsigned from) { return llvm::ArrayRef<const Expr *>(E->getArgs() + from, E->getNumArgs() - from); }

/// Which operand of a call comes first.
Order orderOf(const CallExpr *E) {
  auto *O = dyn_cast<CXXOperatorCallExpr>(E);
  if (!O) return Order::Method;
  if (O->isAssignmentOp()) return Order::Assign;
  switch (O->getOperator()) {
    case OO_Call: return Order::Method;
    case OO_Subscript: case OO_LessLess: case OO_GreaterGreater: case OO_ArrowStar: case OO_AmpAmp: case OO_PipePipe: case OO_Comma: return Order::Left;
    default: return Order::Right;
  }
}
static Order orderOf(const CXXConstructExpr *E) { return E->isListInitialization() ? Order::Left : Order::Method; }

/// The object whose bytes an argument is, when it is handed over by value and copying it is nothing but copying the bytes.
const Expr *Body::copied(const Expr *E) {
  llvm::SmallVector<const Expr *, 4> way;
  while (!E->isGLValue()) {
    way.push_back(E = E->IgnoreParens());
    if (auto *K = dyn_cast<CXXConstructExpr>(E)) {
      auto *D = K->getConstructor();
      if (K->getNumArgs() != 1 || !D->isCopyOrMoveConstructor() || !D->isTrivial() || !D->getParent()->canPassInRegisters()) return nullptr;
      E = K->getArg(0);
    } else {
      auto *X = dyn_cast<CastExpr>(E);
      if (!X || !E->getType()->isRecordType() || (X->getCastKind() != CK_NoOp && X->getCastKind() != CK_ConstructorConversion && X->getCastKind() != CK_LValueToRValue)) return nullptr;
      E = X->getSubExpr();
    }
  }
  for (auto *X : way) u.see(X);
  return E;
}

const Expr *Body::folded(const Expr *E) {
  auto *K = dyn_cast<CallExpr>(E);
  if (!K) return nullptr;
  switch (K->getBuiltinCallee()) { case Builtin::BImove: case Builtin::BIforward: case Builtin::BIas_const: case Builtin::BIaddressof: case Builtin::BI__addressof: return K->getArg(0); default: return nullptr; }
}

bool Body::padded(QualType T) {
  auto *R = T->getAsCXXRecordDecl();
  if (!R || !R->hasDefinition()) return false;
  auto &L = C.getASTRecordLayout(R->getDefinition());
  return L.getDataSize() != L.getSize();
}

const Expr *Body::valueOf(const Expr *E, bool act) {
  const QualType T = E->getType();
  bool comma = false;
  while (true) {
    const Expr *X = E->IgnoreParens();
    if (act) u.see(E), u.see(X);
    if (auto *M = dyn_cast<MaterializeTemporaryExpr>(X)) E = M->getSubExpr();
    else if (auto *K = dyn_cast<CastExpr>(X); K && (K->getCastKind() == CK_NoOp || (K->getCastKind() == CK_LValueToRValue && !T->isRecordType())) && C.hasSameUnqualifiedType(K->getType(), T) && C.hasSameUnqualifiedType(K->getSubExpr()->getType(), T)) E = K->getSubExpr();
    else if (auto *A = folded(X); A && !(comma && T->isRecordType()) && C.hasSameUnqualifiedType(A->getType(), T)) E = A;
    else if (auto *B = dyn_cast<BinaryOperator>(X); B && B->getOpcode() == BO_Comma) { comma = true; if (act) effect(B->getLHS()); E = B->getRHS(); }
    else if (auto *S = T->isRecordType() || X->isGLValue() ? nullptr : chosen(X); S && !S->isGLValue()) E = S;
    else return X->isGLValue() ? nullptr : X;
  }
}

const Expr *Body::chosen(const Expr *E) {
  auto *K = dyn_cast<ConditionalOperator>(E);
  Expr::EvalResult R;
  if (!K || !K->getCond()->EvaluateAsRValue(R, C) || !R.Val.isInt() || R.HasSideEffects) return nullptr;
  return R.Val.getInt().getBoolValue() ? K->getTrueExpr() : K->getFalseExpr();
}

bool Body::isChoice(const Expr *E) {
  E = E->IgnoreParens();
  while (auto *B = dyn_cast<BinaryOperator>(E)) { if (B->getOpcode() != BO_Comma) break; E = B->getRHS()->IgnoreParens(); }
  return isa<ConditionalOperator>(E);
}

/// A variable in it is read later, after the right side, but what is computed or read from memory comes before that.
void Body::placed(LV &l, const Expr *E) {
  if (l.k == LV::Reg) return;
  bool late = false;
  for (const Expr *X = E; ;) {
    X = X->IgnoreParenNoopCasts(C);
    if (auto *A = folded(X)) { X = A; continue; }
    if (auto *M = dyn_cast<MemberExpr>(X)) { if (!M->isArrow()) { X = M->getBase(); continue; } late = isVariable(M->getBase()); break; }
    if (auto *D = dyn_cast<UnaryOperator>(X); D && D->getOpcode() == UO_Deref) { late = isVariable(D->getSubExpr()); break; }
    if (auto *A = dyn_cast<ArraySubscriptExpr>(X)) {
      auto *P = dyn_cast<ImplicitCastExpr>(A->getBase());
      if (P && P->getCastKind() == CK_ArrayToPointerDecay && (isVariable(A->getIdx()) || A->getIdx()->isEvaluatable(C))) { X = P->getSubExpr(); continue; }
      break;
    }
    late = isa<DeclRefExpr>(X) || isa<CXXThisExpr>(X);
    break;
  }
  if (l.a.fx.rd || l.a.fx.wr || !l.a.fx.w.empty() || (!late && !l.a.fx.r.empty())) spill(l.a);
}

/// The call whose result an expression is, unless a conversion changes it.
const CallExpr *Body::callOf(const Expr *E) {
  QualType T = E->getType();
  auto same = [&](QualType X) { return u.isMem(X) ? C.hasSameUnqualifiedType(X, T) : !u.isMem(T) && u.bty(X) == u.bty(T); };
  while (true) {
    E = E->IgnoreParens();
    if (auto *M = dyn_cast<MaterializeTemporaryExpr>(E)) { E = M->getSubExpr(); continue; }
    if (auto *A = folded(E)) { E = A; continue; }
    if (auto *X = E->isGLValue() || E->getType()->isRecordType() ? nullptr : chosen(E); X && !X->isGLValue()) { E = X; continue; }
    auto *K = dyn_cast<CastExpr>(E);
    if (!K) break;
    auto k = K->getCastKind();
    if (k == CK_LValueToRValue && folded(K->getSubExpr()->IgnoreParens())) { E = K->getSubExpr(); continue; }
    if (k != CK_NoOp && k != CK_IntegralCast && k != CK_BitCast && k != CK_UserDefinedConversion && k != CK_DerivedToBase && k != CK_UncheckedDerivedToBase) return nullptr;
    if (k == CK_IntegralCast && u.size(K->getType()) < u.size(T)) return nullptr;
    E = K->getSubExpr();
  }
  auto *K = dyn_cast<CallExpr>(E);
  return K && !K->isGLValue() && same(K->getType()) ? K : nullptr;
}

/// Calls a function that touches no memory: objects go in and out as values.
Val Body::valueCall(const FunctionDecl *D, const Expr *self, bool arrow, llvm::ArrayRef<const Expr *> args, Order order, LV *object) {
  Pure p = u.pure(D);
  auto *M = dyn_cast<CXXMethodDecl>(D);
  bool method = M && !M->isStatic() && !isa<CXXConstructorDecl>(M) && u.repr(M->getParent()).kind != 0;
  bool early = order == Order::Left || order == Order::Assign;
  size_t at = method;
  Operands o(*this, at + args.size());
  auto &vs = o.v;
  QualType OT;
  if (method) OT = C.getCanonicalTagType(M->getParent());
  LV place;
  // What goes in for a reference has to be read when the function runs, after everything was evaluated. Until then `vs` has
  // the address. An object that goes in by value is read then, too.
  struct Late { size_t i; LV l; QualType T; };
  std::vector<Late> late;
  auto later = [&](size_t i, const LV &l, QualType T) { late.push_back({i, l, T}); o.put(i, l.k == LV::Reg ? atom("", "") : l.a); };
  inOrder(order, args.size(), [&](int i) {
    if (i >= 0) {
      const Expr *A = args[i];
      QualType T = i < int(D->getNumParams()) ? D->getParamDecl(i)->getType().getNonReferenceType() : A->getType();
      if (A->isGLValue()) later(at + i, lv(A), T);
      else if (const Expr *S = early ? nullptr : copied(A)) later(at + i, lv(S), T);
      else o.put(at + i, early ? rv(A) : operand(A));
      return;
    }
    if (!method) { if (self && self->HasSideEffects(C)) effect(self); else if (self) u.drop(self); return; }      // it does not look at its object
    if (arrow && value && isa<CXXThisExpr>(self->IgnoreParenImpCasts())) { place.k = LV::Reg; place.a = atom("this", u.bty(OT)); place.var = this; place.a.fx.r.push_back(this); }
    else if (arrow) place.a = rv(self);
    else if (self->isGLValue()) place = lv(self);
    else { place.k = LV::Reg; place.a = rv(self); }
    if (p.mutThis || object) {
      if (place.k == LV::Mem) settle(place.a);
      else if (!place.var) { spill(place.a); place.a = atom(place.a.s, place.a.ty); place.var = self; }
    }
    if (place.k == LV::Mem && p.mutThis) o.put(0, place.a);
    else if (place.k == LV::Mem || place.var) later(0, place, OT);
    else o.put(0, place.a);
  });
  o.done();
  for (auto &x : late) {
    if (x.l.k != LV::Reg) o.write(x.i);
    Fx f = x.l.a.fx;
    if (x.l.k == LV::Reg && x.l.var) f.r.push_back(x.l.var);
    for (size_t j : o.turn) if (j != x.i && clashReg(f, vs[j].fx)) spill(vs[j]);
  }
  for (auto &x : late) {
    if (x.l.k != LV::Reg) x.l.a = vs[x.i];
    if (method && x.i == 0) place = x.l;
    vs[x.i] = load(x.l, x.T);
  }
  if (p.mutThis) {
    // The method changes its object. An argument that reads the object, too, does that before. When the object is in memory,
    // the method works on a copy, and what the arguments do comes before the copy is made.
    if (place.k == LV::Mem) { o.write(0); place.a = vs[0]; }
    else for (size_t j = 1; j < vs.size(); j++) if (std::find(vs[j].fx.r.begin(), vs[j].fx.r.end(), place.var) != vs[j].fx.r.end()) spill(vs[j]);
  }
  if (object) *object = place;
  Val r;
  r.ty = p.self ? "" : u.bty(D->getReturnType());
  if (isa<CXXConstructorDecl>(D)) r.ty = u.bty(C.getCanonicalTagType(M->getParent()));
  std::vector<std::string> a;
  for (auto &v : vs) { a.push_back(v.s); r.fx |= v.fx; }
  int s = u.sym(isa<CXXConstructorDecl>(D) ? GlobalDecl(cast<CXXConstructorDecl>(D), Ctor_Complete) : GlobalDecl(D));
  o.close();
  if (!p.mutThis) {
    r.s = mark('C', std::to_string(s), a);
    return r;
  }
  std::string obj;
  if (place.k == LV::Reg) {
    obj = place.a.s;
    r.fx.w.push_back(place.var);
  } else {
    Val v = loadAt(place.a, OT);
    obj = fresh("t");
    hoist("let " + obj + ": " + v.ty + " = " + v.s, v.fx);
    a[0] = obj;
  }
  a[0] = "mut " + a[0];
  std::string text = mark('C', std::to_string(s), a);
  Val res = atom("()", "");
  if (r.ty.empty()) hoist(text, r.fx);
  else { std::string t = fresh("t"); hoist("let " + t + ": " + r.ty + " = " + text, r.fx); res = atom(t, r.ty); }
  if (place.k == LV::Mem) { Pend pr(*this, res); store(place, atom(obj, u.bty(OT)), OT); }
  return res;
}

std::vector<std::string> Body::arguments(const Object &self, const Args &args, Order order, Fx &fx, unsigned fixed, const std::function<void()> &last) {
  size_t at = self.value ? 1 : 0, n = args.size();
  bool early = order == Order::Left || order == Order::Assign;
  Operands o(*this, at + n);
  // Whether something that is evaluated after an operand can change what it reads.
  std::vector<bool> changes(n);
  std::vector<int> turns;
  inOrder(order, n, [&](int i) { turns.push_back(i); });
  for (bool any = false; !turns.empty(); turns.pop_back()) {
    int i = turns.back();
    if (i >= 0) changes[i] = any;
    any |= i >= 0 ? args[i].first->HasSideEffects(C) : self.E && self.E->HasSideEffects(C);
  }
  // What is read when the function is called: objects that are nothing but bytes, and variables behind a reference that are
  // not in memory. Until then only their places are known.
  struct Late { size_t i; LV l; QualType T; bool ref; };
  std::vector<Late> late;
  inOrder(order, n, [&](int i) {
    if (i < 0) { if (self.value) o.put(0, self.value()); return; }
    const Expr *A = args[i].first;
    QualType T = args[i].second;
    size_t k = at + i;
    if (T->isReferenceType()) {
      LV l = lv(A);
      if (l.k == LV::Reg && l.var && changes[i]) { late.push_back({k, l, A->getType(), true}); o.put(k, atom("", "")); }
      else o.put(k, addr(l, A->getType()));
    } else if (const Expr *S = changes[i] && !early ? copied(A) : nullptr) {
      LV l = lv(S);
      late.push_back({k, l, T, false});
      o.put(k, l.k == LV::Reg ? atom("", "") : l.a);
    } else if (u.isMem(T)) o.put(k, A->isGLValue() ? lv(A).a : atom(tmp(A), "u64"));
    else o.put(k, early ? rv(A) : operand(A));
  });
  o.done();
  for (auto &x : late) {
    if (x.l.k != LV::Reg) o.write(x.i);
    Fx f = x.l.a.fx;
    if (x.l.k == LV::Reg && x.l.var) f.r.push_back(x.l.var);
    for (size_t j : o.turn) if (j != x.i && clashReg(f, o.v[j].fx)) spill(o.v[j]);
  }
  for (auto &x : late) {
    Val none = atom("", "");
    if (x.l.k != LV::Reg) { x.l.a = o.v[x.i]; o.v[x.i] = none; }
    if (x.ref) o.v[x.i] = addr(x.l, x.T);
    else if (u.isMem(x.T)) { std::string s = slot(u.size(x.T), u.alignOf(x.T)); copy(s, x.l.a, x.T, true); o.v[x.i] = atom(s, "u64"); }
    else o.v[x.i] = load(x.l, x.T);
  }
  std::string tail = "0";
  if (fixed < n) {
    // The other arguments lie in memory, 8 bytes each.
    tail = slot(8 * (n - fixed), 8);
    for (size_t i = fixed; i < n; i++) {
      LV p;
      p.a = atom(tail, "u64");
      if (i > fixed) p.a.s = tail.find('+') == std::string::npos ? tail + " + " + std::to_string(8 * (i - fixed)) : plus("fp", std::stoull(tail.substr(tail.rfind(' ') + 1)) + 8 * (i - fixed));
      Val v = o.v[at + i];
      o.v[at + i] = atom("", "");
      if (v.ty == "f64") store(p, v, C.DoubleTy, true);
      else store(p, u.isMem(args[i].second) ? v : conv(v, "u64", v.ty), C.UnsignedLongTy, true);
    }
  }
  if (last) { o.write(~size_t(0)); last(); }
  std::vector<std::string> a;
  for (size_t i = 0; i < at + std::min<size_t>(n, fixed); i++) { a.push_back(o.v[i].s); fx |= o.v[i].fx; }
  if (fixed != ~0u) a.push_back(tail);
  return a;
}

Val Body::invoke(GlobalDecl GD, const Object &self, const Args &args, const std::string &dest, QualType ret, bool virt, Order order, const std::function<void()> &last) {
  auto *D = cast<FunctionDecl>(GD.getDecl());
  Val r;
  std::vector<std::string> a = arguments(self, args, order, r.fx, D->isVariadic() ? D->getNumParams() : ~0u, last);
  if (!dest.empty()) a.insert(a.begin(), dest);
  bool quiet = !virt && dest.empty() && (!r.fx.wr || r.fx.quiet) && u.quiet(D);
  if (quiet) r.fx.touch(); else calls(r.fx);
  r.fx.quiet = quiet;
  r.ty = ret->isReferenceType() ? "u64" : u.isMem(ret) ? "" : u.bty(ret);
  r.s = mark(virt ? 'V' : 'C', std::to_string(u.sym(GD)), a);
  return r;
}

Val Body::call(const CallExpr *E, const std::string &dest) {
  auto last = std::exchange(between, nullptr);
  if (auto *P = dyn_cast<CXXPseudoDestructorExpr>(E->getCallee()->IgnoreParens())) { effect(P); return atom("()", ""); }
  auto *D = E->getDirectCallee();
  QualType RT = E->getCallReturnType(C);
  Order order = orderOf(E);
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
      return valueCall(D, self, arrow, list(E, op ? 1 : 0), order);
    }
  }
  std::string out = dest;
  if (u.isMem(RT) && !RT->isReferenceType() && out.empty()) out = slot(u.size(RT), u.alignOf(RT));
  auto *P = D ? D->getType()->getAs<FunctionProtoType>() : nullptr;
  Args args;
  auto collect = [&](llvm::ArrayRef<const Expr *> A, const FunctionProtoType *P) {
    for (unsigned i = 0; i < A.size(); i++) args.push_back({A[i], P && i < P->getNumParams() ? P->getParamType(i) : A[i]->getType()});
  };
  auto objectAt = [&](const Expr *O) { return !O->isGLValue() && u.isMem(O->getType()) ? atom(tmp(O), "u64") : addr(O); };
  // Through a pointer to a function.
  auto pointer = [&](QualType F, bool method, const std::vector<std::string> &a, Fx fx) {
    Val r;
    r.fx = fx;
    calls(r.fx);
    r.ty = RT->isReferenceType() ? "u64" : u.isMem(RT) ? "" : u.bty(RT);
    r.s = mark('P', std::to_string(u.ftype(F, method)), a);
    return r;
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
      collect(list(E, 0), FP);
      Fx fx;
      std::vector<std::string> a = arguments({}, args, order, fx, ~0u, last);
      a.insert(a.begin(), o.s);
      if (!out.empty()) a.insert(a.begin(), out);
      a.insert(a.begin(), f.s);
      fx |= o.fx;
      fx |= f.fx;
      return pointer(QualType(FP, 0), true, a, fx);
    }
    auto *M = X->getMethodDecl();
    const Expr *O = ME->getBase();
    if (auto *DD = dyn_cast<CXXDestructorDecl>(M)) {
      Val o = ME->isArrow() ? rv(O) : lv(O).a;
      if (DD->isTrivial()) { if (o.fx.wr) return o; return atom("()", ""); }
      return invoke(GlobalDecl(DD, Dtor_Complete), {O, [&] { return o; }}, {}, "", C.VoidTy, M->isVirtual() && !ME->hasQualifier(), order);
    }
    if (M->isStatic()) { effect(O); collect(list(E, 0), P); return invoke(M, {}, args, out, RT, false, order, last); }
    auto object = [&] { return ME->isArrow() ? rv(O) : objectAt(O); };
    if (u.plainAssign(M)) {
      Val o = object();
      { Pend po(*this, o); settle(o); }
      Val v = lv(E->getArg(0)).a;
      { Now n(*this, E); copy(o.s, v, C.getCanonicalTagType(M->getParent())); }
      return o;
    }
    collect(list(E, 0), P);
    bool virt = M->isVirtual() && !ME->hasQualifier() && !M->hasAttr<FinalAttr>() && !M->getParent()->isEffectivelyFinal();
    return invoke(M, {O, object}, args, out, RT, virt, order, last);
  }
  if (isa<CXXOperatorCallExpr>(E)) {
    auto *M = dyn_cast_or_null<CXXMethodDecl>(D);
    if (M && !M->isStatic()) {
      const Expr *S = E->getArg(0);
      if (u.plainAssign(M)) return lv(E).a;
      collect(list(E, 1), P);
      return invoke(M, {S, [&] { return objectAt(S); }}, args, out, RT, M->isVirtual() && !M->getParent()->isEffectivelyFinal(), order, last);
    }
    if (!D) u.fail(E->getExprLoc(), "operator without a function");
    collect(list(E, 0), P);
    return invoke(D, {}, args, out, RT, false, order, last);
  }
  if (D) {
    if (D->isReplaceableGlobalAllocationFunction() && D->getOverloadedOperator() == OO_Delete) { Val v = rv(E->getArg(0)); return runtime("c.free", {v}, "", true, true); }
    if (D->isReplaceableGlobalAllocationFunction() && D->getOverloadedOperator() == OO_New) { Val v = rv(E->getArg(0)); return runtime("c.malloc", {v}, "u64", true, true); }
    collect(list(E, 0), P);
    return invoke(D, {}, args, out, RT, false, order, last);
  }
  const Expr *Callee = E->getCallee();
  QualType FT = Callee->getType()->getPointeeType();
  collect(list(E, 0), FT->getAs<FunctionProtoType>());
  Fx fx;
  std::vector<std::string> a = arguments({Callee, [&] { return rv(Callee); }}, args, order, fx, ~0u, last);
  if (!out.empty()) a.insert(a.begin() + 1, out);
  return pointer(FT, false, a, fx);
}

Val Body::builtin(const CallExpr *E, unsigned id) {
  Val no;
  no.ty = "?";
  auto args = [&](int n) {
    Operands o(*this, n);
    inOrder(Order::Right, n, [&](int i) { if (i >= 0) o.put(i, operand(E->getArg(i))); });
    o.done();
    return std::vector<Val>(o.v);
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
  if (u.pure(D).pure) return valueCall(D, nullptr, false, llvm::ArrayRef<const Expr *>(E->getArgs(), E->getNumArgs()), orderOf(E));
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
    calls(fx);
    writes();
    auto body = innerStmts([&] {
      std::string p = fresh("p");
      region->pre.push_back("let " + p + " = " + dest + " + " + i + " * " + sizeOf(ET).s);
      Args args;
      auto *P = D->getType()->castAs<FunctionProtoType>();
      for (unsigned k = 0; k < E->getNumArgs(); k++) args.push_back({E->getArg(k), P->getParamType(k)});
      if (!u.isMem(ET) && u.pure(D).pure) {
        LV l;
        l.a = atom(p, "u64");
        store(l, valueCall(D, nullptr, false, llvm::ArrayRef<const Expr *>(E->getArgs(), E->getNumArgs()), orderOf(E)), ET);
        region->pre.push_back(i + " += 1");
        return;
      }
      Val v = invoke(GlobalDecl(D, Ctor_Complete), {nullptr, [&] { return atom(p, "u64"); }}, args, "", C.VoidTy, false, orderOf(E));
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
  if (!u.isMem(T) && u.pure(D).pure) { LV l; l.a = atom(dest, "u64"); store(l, valueCall(D, nullptr, false, llvm::ArrayRef<const Expr *>(E->getArgs(), E->getNumArgs()), orderOf(E)), T); return; }
  Args args;
  auto *P = D->getType()->castAs<FunctionProtoType>();
  for (unsigned k = 0; k < E->getNumArgs(); k++) args.push_back({E->getArg(k), k < P->getNumParams() ? P->getParamType(k) : E->getArg(k)->getType()});
  Val v = invoke(GlobalDecl(D, Ctor_Complete), {nullptr, [&] { return atom(dest, "u64"); }}, args, "", C.VoidTy, false, orderOf(E));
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
      calls(fx);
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
      calls(fx);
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
  const bool late = std::exchange(lateList, false);
  if (E->isTransparent()) { agg(E->getInit(0), dest); return; }
  if (late) {
    // In an assignment all elements are evaluated first, and then they are stored.
    std::deque<Val> vs, ps;
    std::vector<QualType> ts;
    const size_t base = pend.size();
    zeroAt(dest, T);
    std::function<void(const InitListExpr *, const Val &)> walk = [&](const InitListExpr *L, const Val &to) {
      if (auto *S = L->getSemanticForm()) L = S;
      u.see(L);
      auto one = [&](const Expr *I, QualType FT, const Val &at) {
        if (isa<ImplicitValueInitExpr>(I->IgnoreParens())) { u.see(I); return; }
        if (auto *N = dyn_cast<InitListExpr>(I->IgnoreParens()); N && u.isMem(FT) && !N->isTransparent() && !N->isStringLiteralInit()) { walk(N, at); return; }
        if (FT->isReferenceType() || u.isMem(FT)) { init(I, FT, at); return; }
        lateList = isa<InitListExpr>(I->IgnoreParens());
        vs.push_back(I->isGLValue() ? load(lv(I), FT) : operand(I));
        lateList = false;
        pend.push_back(&vs.back());
        ps.push_back(at);
        ts.push_back(FT);
      };
      QualType LT = L->getType();
      if (auto *A = C.getAsConstantArrayType(LT)) {
        for (unsigned i = 0; i < L->getNumInits(); i++) one(L->getInit(i), A->getElementType(), add(to, number(i * u.size(A->getElementType()))));
        return;
      }
      auto *R = LT->getAsRecordDecl()->getDefinition();
      if (R->isUnion()) { if (auto *F = L->getInitializedFieldInUnion(); F && L->getNumInits()) one(L->getInit(0), F->getType(), to); return; }
      unsigned i = 0;
      if (auto *D = dyn_cast<CXXRecordDecl>(R)) for (auto &B : D->bases()) {
        if (i >= L->getNumInits()) break;
        auto *BD = B.getType()->getAsCXXRecordDecl();
        const Expr *I = L->getInit(i++);
        if (BD->isEmpty()) effect(I); else one(I, B.getType(), add(to, number(C.getASTRecordLayout(R).getBaseClassOffset(BD).getQuantity())));
      }
      for (auto *F : R->fields()) {
        if (F->isUnnamedBitField()) continue;
        if (i >= L->getNumInits()) break;
        const Expr *I = L->getInit(i++);
        if (F->isBitField()) { LV l; l.k = LV::Bits; l.bit = F; l.a = add(to, fieldOffset(F)); Val v = rv(I); store(l, v, F->getType()); continue; }
        one(I, F->getType(), add(to, fieldOffset(F)));
      }
    };
    walk(E, atom(dest, "u64"));
    pend.resize(base);
    for (size_t i = 0; i < vs.size(); i++) { LV l; l.a = ps[i]; store(l, vs[i], ts[i], true); }
    return;
  }
  if (auto *A = C.getAsConstantArrayType(T)) {
    QualType ET = A->getElementType();
    uint64_t n = A->getSize().getZExtValue(), sz = u.size(ET);
    const Expr *F = E->getArrayFiller();
    if (E->isStringLiteralInit()) { agg(E->getInit(0)->IgnoreParens(), dest); return; }
    bool zero = F && isa<ImplicitValueInitExpr>(F) && !u.destructible(ET);
    if (zero && E->getNumInits() < n) zeroAt(dest, T);
    // `fp + 16` and 8 more is `fp + 24`. A place of a field, whose number only the linker knows, stays as it is.
    const std::string more = dest.compare(0, 5, "fp + ") == 0 ? dest.substr(5) : "";
    const bool number = !more.empty() && more.find_first_not_of("0123456789") == std::string::npos;
    auto at = [&](uint64_t i) { return number ? plus("fp", std::stoull(more) + i * sz) : plus(dest, i * sz); };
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
    Args args;
    auto *P = N->getType()->castAs<FunctionProtoType>();
    for (unsigned i = 0; i < E->getNumPlacementArgs(); i++) args.push_back({E->getPlacementArg(i), P->getParamType(i + 1)});
    p = invoke(N, {nullptr, [&] { return size; }}, args, "", N->getReturnType(), false, Order::Method);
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
    calls(fx);
    writes();
    QualType ET = C.getBaseElementType(T);
    auto body = innerStmts([&] {
      std::string q = fresh("p");
      region->pre.push_back("let " + q + " = " + p.s + " + " + i + " * " + sizeOf(ET).s);
      Args args;
      auto *P = D->getType()->castAs<FunctionProtoType>();
      for (unsigned k = 0; k < K->getNumArgs(); k++) args.push_back({K->getArg(k), P->getParamType(k)});
      Val self = atom(q, "u64");
      if (!u.isMem(ET) && u.pure(D).pure) { LV l; l.a = self; store(l, valueCall(D, nullptr, false, llvm::ArrayRef<const Expr *>(K->getArgs(), K->getNumArgs()), orderOf(K)), ET); }
      else { Val v = invoke(GlobalDecl(D, Ctor_Complete), {nullptr, [&] { return self; }}, args, "", C.VoidTy, false, orderOf(K)); region->pre.push_back(v.s); }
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
  calls(fx);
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
  calls(fx);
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
  hoist(mark('J', "", {"fail rt.throw(" + e + ", mut mem)"}), fx);
}
