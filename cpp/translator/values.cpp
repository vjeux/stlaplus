// Numbers, conversions, places, loads and stores.
#include "emit.h"
#include "clang/Basic/Builtins.h"
#include "llvm/ADT/APFloat.h"
#include <cmath>
#include <cstdio>

using namespace clang;

static int bits(const std::string &t) { return t == "bool" ? 1 : atoi(t.c_str() + 1); }
static bool isSigned(const std::string &t) { return t[0] == 'i'; }
static bool isInt(const std::string &t) { return t.size() >= 2 && (t[0] == 'i' || t[0] == 'u') && isdigit((unsigned char)t[1]); }

/// Cuts a number to a type and extends it to 64 bits again.
static uint64_t wrap(uint64_t n, const std::string &t) {
  int b = bits(t);
  if (b >= 64) return n;
  n &= (uint64_t(1) << b) - 1;
  if (isSigned(t) && (n >> (b - 1) & 1)) n |= ~uint64_t(0) << b;
  return n;
}

static Val lit(uint64_t n, const std::string &t) {
  Val v;
  v.ty = t;
  v.lit = true;
  v.n = n = wrap(n, t);
  if (isSigned(t) && int64_t(n) < 0) {
    if (n == uint64_t(INT64_MIN)) { v.s = "I64_MIN"; v.lit = false; return v; }
    if (t == "i32" && int64_t(n) == INT32_MIN) { v.s = "I32_MIN"; v.lit = false; return v; }
    v.s = std::to_string(int64_t(n));
    v.p = P_UNARY;
  } else v.s = std::to_string(n);
  return v;
}

/// The text of a value where nothing else says which type a number has.
std::string Body::typed(const Val &v) {
  if (!v.lit && !v.raw) return v.s;
  std::string s = v.s[0] == '\'' ? std::to_string(v.n) : v.s;
  return v.p < P_ATOM ? "(" + s + v.ty + ")" : s + v.ty;
}

Val Body::number(const llvm::APSInt &x, QualType T) {
  std::string t = u.bty(T);
  uint64_t n = x.extOrTrunc(64).getZExtValue();
  if (t == "bool") return atom(n ? "true" : "false", "bool");
  if (t[0] == 'f') { Val v = atom(std::to_string(int64_t(n)) + ".0", t); return v; }
  return lit(n, t);
}

static std::string floating(double d, bool single) {
  if (std::isnan(d)) return single ? "std.f32.NAN" : "std.f64.NAN";
  if (std::isinf(d)) return std::string(d < 0 ? "(-" : "") + (single ? "std.f32.INFINITY" : "std.f64.INFINITY") + (d < 0 ? ")" : "");
  char b[64];
  for (int k = 1; k <= 17; k++) { snprintf(b, sizeof b, "%.*e", k - 1, d); if (single ? strtof(b, nullptr) == float(d) : strtod(b, nullptr) == d) break; }
  std::string s = b;
  size_t e = s.find('e');
  std::string m = s.substr(0, e);
  int x = atoi(s.c_str() + e + 1);
  if (x >= -5 && x < 16) {
    snprintf(b, sizeof b, "%.*f", std::max(1, int(m.size()) - (m[0] == '-' ? 3 : 2) - x), d);
    double back = strtod(b, nullptr);
    if (back == d) return b;
  }
  if (m.find('.') == std::string::npos) m += ".0";
  return m + "e" + std::to_string(x);
}

/// A number changes its type: `to` and `from` are names of Blood's types.
Val Body::conv(Val v, const std::string &to, const std::string &from) {
  if (to == from || to.empty()) return v;
  if (v.lit && isInt(to)) return lit(v.n, to);
  if (v.lit && to == "bool") return atom(v.n ? "true" : "false", "bool");
  if (v.lit && to[0] == 'f') { Val r = atom(floating(isSigned(from) ? double(int64_t(v.n)) : double(v.n), to == "f32"), to); r.raw = true; if (r.s[0] == '-') r.p = P_UNARY; return r; }
  Val r;
  r.ty = to;
  r.fx = v.fx;
  if (from == "bool") {
    if (v.s == "true" || v.s == "false") { if (isInt(to)) return lit(v.s == "true", to); Val z = atom(v.s == "true" ? "1.0" : "0.0", to); z.raw = true; return z; }
    r.s = "bool_" + to + "(" + v.s + ")";
    return r;
  }
  if (v.raw) { v.s = typed(v); v.p = P_ATOM; v.raw = false; }
  if (to == "bool") { r.s = v.at(P_EQ + 1) + (from[0] == 'f' ? " != 0.0" : " != 0"); r.p = P_EQ; return r; }
  if (from[0] == 'f' && isInt(to)) { r.s = from + "_" + to + "(" + v.s + ")"; return r; }
  r.s = v.at(P_ATOM) + ".to_" + to + "()";
  return r;
}

Val Body::bin(const char *op, int prec, Val a, Val b, const std::string &ty) {
  Val r;
  r.ty = ty;
  r.p = prec;
  bool both = (a.lit && b.lit) || (a.raw && b.raw);
  r.s = (both ? typed(a) : a.at(prec)) + " " + op + " " + b.at(prec + 1);
  r.fx = a.fx;
  r.fx |= b.fx;
  return r;
}

Val Body::add(Val a, Val b) {
  if (b.lit && b.n == 0) return a;
  if (a.lit && b.lit) return lit(a.n + b.n, "u64");
  return bin("+", P_ADD, std::move(a), std::move(b), "u64");
}

Val Body::sizeOf(QualType T) {
  if (T->isReferenceType()) T = T.getNonReferenceType();
  if (auto *R = T->getAsRecordDecl()) return atom(mark('Z', std::to_string(u.rec(R))), "u64");
  return number(u.size(T));
}

Val Body::fieldOffset(const FieldDecl *FD) {
  return atom(mark('O', std::to_string(u.rec(FD->getParent())) + ";" + std::to_string(FD->getFieldIndex())), "u64");
}

// ---------------------------------------------------------------- loads and stores

Val Body::loadAt(Val a, QualType T) {
  reads();
  Val r;
  r.ty = u.bty(T);
  r.fx = a.fx;
  r.fx.rd = true;
  auto *R = T.getCanonicalType()->getAsRecordDecl();
  if (R && u.repr(R).kind == 2) { r.s = mark('L', std::to_string(u.rec(R)), {a.s}); return r; }
  r.s = memory(r.ty, {a.s});
  return r;
}

static std::string unitType(ASTContext &C, const FieldDecl *F) { return "u" + std::to_string(C.getTypeSize(F->getType())); }

Val Body::load(const LV &l, QualType T) {
  if (l.k == LV::Reg) return l.a;
  if (l.k == LV::Mem) return loadAt(l.a, T);
  reads();
  std::string un = unitType(C, l.bit), t = u.bty(l.bit->getType());
  uint64_t w = C.getTypeSize(l.bit->getType()), off = C.getFieldOffset(l.bit) % w, n = l.bit->getBitWidthValue();
  Val r;
  r.ty = un;
  r.fx = l.a.fx;
  r.fx.rd = true;
  r.s = memory("bits_" + un, {l.a.s, std::to_string(off), std::to_string(n)});
  if (isSigned(t)) {
    std::string sh = std::to_string(w - n);
    r.s = "(" + r.s + " << " + sh + ").to_" + t + "() >> " + sh;
    r.p = P_SHIFT;
    r.ty = t;
    return r;
  }
  return conv(r, t, un);
}

void Body::store(const LV &l, Val v, QualType T, bool fresh) {
  Fx fx = v.fx;
  if (l.k == LV::Reg) {
    fx.w.push_back(l.var);
    hoist(l.a.s + " = " + v.s + tag(), fx);
    return;
  }
  writes();
  fx |= l.a.fx;
  if (!fresh) fx.write();
  if (l.k == LV::Bits) {
    std::string un = unitType(C, l.bit), t = u.bty(l.bit->getType());
    uint64_t w = C.getTypeSize(l.bit->getType()), off = C.getFieldOffset(l.bit) % w, n = l.bit->getBitWidthValue();
    Val x = conv(v, un, t);
    hoist(memory("set_bits_" + un, {l.a.s, std::to_string(off), std::to_string(n), x.s}) + tag(), fx);
    return;
  }
  auto *R = T.getCanonicalType()->getAsRecordDecl();
  if (R && u.repr(R).kind == 2) { hoist(mark('W', std::to_string(u.rec(R)), {l.a.s, v.s}) + tag(), fx); return; }
  hoist(memory("set_" + u.bty(T), {l.a.s, v.s}) + tag(), fx);
}

void Body::copy(const std::string &dest, Val src, QualType T, bool fresh) {
  auto *R = T->getAsCXXRecordDecl();
  if (R && R->isEmpty()) { if (src.fx.wr) spill(src); if (u.audit && now) u.tally["assignments of objects without content, which do nothing"]++, u.written[now] = 1; return; }
  writes();
  Fx fx = src.fx;
  fx.rd = true;
  if (!fresh) fx.write();
  hoist(memory("copy_object", {dest, src.s, sizeOf(T).s}) + tag(), fx);
}

void Body::zeroAt(const std::string &dest, QualType T) {
  writes();
  Fx fx;
  fx.write();
  if (!u.isMem(T)) { LV l; l.a = atom(dest, "u64"); store(l, atom(u.zero(T), u.bty(T)), T); return; }
  hoist(memory("zero", {dest, sizeOf(T).s}), fx);
}

std::string Body::destroy(QualType T, const std::string &addr) {
  T = T.getCanonicalType();
  if (auto *A = C.getAsConstantArrayType(T)) {
    std::string i = fresh("i"), n = std::to_string(A->getSize().getZExtValue());
    QualType E = A->getElementType();
    writes();
    return "{ let " + i + ": u64 = " + n + "; while " + i + " > 0 { " + i + " -= 1; " + destroy(E, addr + " + " + i + " * " + sizeOf(E).s) + " } }";
  }
  auto *D = T->getAsCXXRecordDecl()->getDestructor();
  if (!D) u.fail(SourceLocation(), "no destructor for " + T.getAsString());
  return mark('C', std::to_string(u.sym(GlobalDecl(D, Dtor_Complete))), {addr});
}

/// Calls a function that is written in Blood.
Val Body::runtime(const std::string &name, std::vector<Val> args, const std::string &ty, bool rd, bool wr) {
  Val r;
  std::vector<std::string> a;
  for (auto &x : args) { a.push_back(x.s); r.fx |= x.fx; }
  r.fx.rd |= rd;
  r.fx.wr |= wr;
  if (wr) writes(); else if (rd) reads();
  r.s = mark('R', name, a);
  r.ty = ty;
  return r;
}

// ---------------------------------------------------------------- places

/// The variable that an expression names, if it is a constant whose value is known.
const VarDecl *Body::constVar(const Expr *E, APValue &v) {
  E = E->IgnoreParens();
  const ValueDecl *D = nullptr;
  if (auto *R = dyn_cast<DeclRefExpr>(E)) D = R->getDecl();
  else if (auto *M = dyn_cast<MemberExpr>(E)) D = M->getMemberDecl();
  auto *V = dyn_cast_or_null<VarDecl>(D);
  if (!V || isa<ParmVarDecl>(V)) return nullptr;
  QualType T = V->getType();
  if (!T.isConstQualified() || T.isVolatileQualified() || !(T->isIntegralOrEnumerationType() || T->isFloatingType())) return nullptr;
  const VarDecl *Def = nullptr;
  const Expr *I = V->getAnyInitializer(Def);
  if (!I || I->isValueDependent() || !Def) return nullptr;
  if (!Def->isUsableInConstantExpressions(C) && !Def->hasConstantInitialization()) {
    if (!I->isCXX11ConstantExpr(C)) return nullptr;
  }
  const APValue *A = Def->evaluateValue();
  if (!A || !(A->isInt() || A->isFloat())) return nullptr;
  v = *A;
  return V;
}

LV Body::lv(const Expr *E) {
  LV l;
  if (u.lose(E, "place")) { l.a = number(0); return l; }
  u.see(E);
  switch (E->getStmtClass()) {
    case Stmt::ParenExprClass: return lv(cast<ParenExpr>(E)->getSubExpr());
    case Stmt::ConstantExprClass: return lv(cast<ConstantExpr>(E)->getSubExpr());
    case Stmt::ExprWithCleanupsClass: return lv(cast<ExprWithCleanups>(E)->getSubExpr());
    case Stmt::SubstNonTypeTemplateParmExprClass: return lv(cast<SubstNonTypeTemplateParmExpr>(E)->getReplacement());
    case Stmt::CXXDefaultArgExprClass: return lv(cast<CXXDefaultArgExpr>(E)->getExpr());
    case Stmt::CXXDefaultInitExprClass: return lv(cast<CXXDefaultInitExpr>(E)->getExpr());
    case Stmt::DeclRefExprClass: {
      auto *R = cast<DeclRefExpr>(E);
      auto *D = R->getDecl();
      if (auto *B = dyn_cast<BindingDecl>(D)) {
        auto it = captures.find(B);
        if (it == captures.end()) return lv(B->getBinding());
      }
      auto it = locals.find(D);
      if (it == locals.end()) it = locals.find(cast<ValueDecl>(D->getCanonicalDecl()));
      if (it != locals.end()) {
        const Local &x = it->second;
        l.var = D;
        if (x.k == Local::Reg) { l.k = LV::Reg; l.a = atom(x.name, u.bty(D->getType().getNonReferenceType())); l.a.fx.r.push_back(D); return l; }
        l.a = atom(x.name, "u64");
        if (assigned.count(D) && x.k == Local::Ref) l.a.fx.r.push_back(D);
        return l;
      }
      auto c = captures.find(D);
      if (c != captures.end()) {
        FieldDecl *F = c->second;
        l.a = add(atom("this", "u64"), fieldOffset(F));
        if (F->getType()->isReferenceType()) l.a = loadAt(l.a, F->getType());
        return l;
      }
      if (auto *V = dyn_cast<VarDecl>(D)) {
        l.a = atom(mark('G', std::to_string(u.symVar(V))), "u64");
        if (V->getType()->isReferenceType()) l.a = loadAt(l.a, V->getType());
        return l;
      }
      if (auto *F = dyn_cast<FunctionDecl>(D)) { l.a = atom(mark('F', std::to_string(u.sym(F))), "u64"); return l; }
      if (auto *T = dyn_cast<TemplateParamObjectDecl>(D)) { (void)T; }
      u.fail(E->getExprLoc(), "reference to " + D->getNameAsString());
    }
    case Stmt::MemberExprClass: {
      auto *M = cast<MemberExpr>(E);
      auto *F = dyn_cast<FieldDecl>(M->getMemberDecl());
      if (!F) {
        if (auto *V = dyn_cast<VarDecl>(M->getMemberDecl())) {
          if (M->getBase()->HasSideEffects(C)) effect(M->getBase());
          l.a = atom(mark('G', std::to_string(u.symVar(V))), "u64");
          if (V->getType()->isReferenceType()) l.a = loadAt(l.a, V->getType());
          return l;
        }
        if (auto *D = dyn_cast<CXXMethodDecl>(M->getMemberDecl())) { l.a = atom(mark('F', std::to_string(u.sym(D))), "u64"); return l; }
        u.fail(E->getExprLoc(), "member");
      }
      ClassRepr r = u.repr(F->getParent());
      if (r.kind) {
        // A part of an object that is not in memory.
        const Expr *B = M->getBase();
        LV b;
        if (M->isArrow()) {
          if (value && isa<CXXThisExpr>(B->IgnoreParenImpCasts())) { b.k = LV::Reg; b.a = atom("this", ""); b.var = this; b.a.fx.r.push_back(this); }
        } else if (B->isGLValue()) b = lv(B);
        else { b.k = LV::Reg; b.a = rv(B); }
        if (b.k == LV::Reg) {
          l.k = LV::Reg;
          l.var = b.var;
          l.a = b.a;
          l.a.ty = u.bty(F->getType().getNonReferenceType());
          if (r.kind == 2) { l.a.s = b.a.at(P_ATOM) + "." + u.ident(F->getNameAsString()); l.a.p = P_ATOM; }
          if (F->getType()->isReferenceType()) { l.k = LV::Mem; l.a.ty = "u64"; }
          return l;
        }
        if (!M->isArrow()) { l.a = add(b.a, fieldOffset(F)); if (F->getType()->isReferenceType()) l.a = loadAt(l.a, F->getType()); return l; }
      }
      Val b;
      if (M->isArrow()) b = rv(M->getBase());
      else if (M->getBase()->isGLValue()) b = lv(M->getBase()).a;
      else b = atom(tmp(M->getBase()), "u64");
      l.a = add(b, fieldOffset(F));
      if (F->isBitField()) { l.k = LV::Bits; l.bit = F; return l; }
      if (F->getType()->isReferenceType()) l.a = loadAt(l.a, F->getType());
      return l;
    }
    case Stmt::ArraySubscriptExprClass: {
      auto *A = cast<ArraySubscriptExpr>(E);
      bool swap = !A->getLHS()->getType()->isPointerType();
      Val a = rv(A->getLHS());
      Pend pa(*this, a);
      Val b = rv(A->getRHS());
      Pend pb(*this, b);
      if (clashReg(a.fx, b.fx)) spill(a);
      Val &p = swap ? b : a, &i = swap ? a : b;
      QualType IT = (swap ? A->getLHS() : A->getRHS())->getType();
      Val k = conv(i, "u64", u.bty(IT));
      Val sz = sizeOf(E->getType());
      l.a = add(p, k.lit && sz.lit ? lit(k.n * sz.n, "u64") : sz.lit && sz.n == 1 ? k : bin("*", P_MUL, k, sz, "u64"));
      return l;
    }
    case Stmt::UnaryOperatorClass: {
      auto *U = cast<UnaryOperator>(E);
      if (U->getOpcode() == UO_Deref) {
        const Expr *S = U->getSubExpr();
        if (value && isa<CXXThisExpr>(S->IgnoreParenImpCasts())) { l.k = LV::Reg; l.a = atom("this", u.bty(E->getType())); l.var = this; l.a.fx.r.push_back(this); return l; }
        l.a = rv(S);
        return l;
      }
      if (U->isIncrementDecrementOp()) return incdec(U);
      if (U->getOpcode() == UO_Extension) return lv(U->getSubExpr());
      break;
    }
    case Stmt::BinaryOperatorClass: {
      auto *B = cast<BinaryOperator>(E);
      if (B->getOpcode() == BO_Comma) { effect(B->getLHS()); return lv(B->getRHS()); }
      if (B->getOpcode() == BO_Assign) return assign(B, true);
      if (B->getOpcode() == BO_PtrMemD || B->getOpcode() == BO_PtrMemI) {
        Val a = B->getOpcode() == BO_PtrMemD ? lv(B->getLHS()).a : rv(B->getLHS());
        Pend pa(*this, a);
        Val b = rv(B->getRHS());
        l.a = add(a, conv(b, "u64", "i64"));
        return l;
      }
      break;
    }
    case Stmt::CompoundAssignOperatorClass: return compound(cast<CompoundAssignOperator>(E));
    case Stmt::ConditionalOperatorClass: {
      auto *K = cast<ConditionalOperator>(E);
      if (auto *X = throwSide(K)) return lv(X);
      Val c = truth(K->getCond());
      Pend pc(*this, c);
      auto place = [&](const Expr *X) { return inner([&] { return addr(X); }); };
      Val a = place(K->getTrueExpr());
      Pend pa(*this, a);
      Val b = place(K->getFalseExpr());
      l.a = atom("if " + c.s + " { " + typed(a) + " } else { " + typed(b) + " }", "u64");
      l.a.p = P_BLOCK;
      l.a.fx = c.fx;
      l.a.fx |= a.fx;
      l.a.fx |= b.fx;
      return l;
    }
    case Stmt::CallExprClass: case Stmt::CXXMemberCallExprClass: case Stmt::CXXOperatorCallExprClass: case Stmt::UserDefinedLiteralClass: {
      auto *K = cast<CallExpr>(E);
      auto *D = K->getDirectCallee();
      unsigned id = D ? D->getBuiltinID() : 0;
      if (id == Builtin::BImove || id == Builtin::BIforward || id == Builtin::BIas_const || id == Builtin::BImove_if_noexcept) return lv(K->getArg(0));
      auto *M = dyn_cast_or_null<CXXMethodDecl>(D);
      // A method that returns its own object, and trivial assignments of objects that are not in memory.
      const Expr *O = nullptr;
      bool arrow = false;
      if (auto *X = dyn_cast<CXXMemberCallExpr>(K)) { if (auto *ME = dyn_cast<MemberExpr>(X->getCallee()->IgnoreParens())) { O = ME->getBase(); arrow = ME->isArrow(); } }
      else if (isa<CXXOperatorCallExpr>(K) && M && !M->isStatic()) O = K->getArg(0);
      if (M && O && u.plainAssign(M) && isa<CXXOperatorCallExpr>(K)) {
        QualType T = O->getType();
        // The right side is a reference: its place comes first, but it is read last. `*p = f()` reads `p` before `f` is called, but not
        // when the class has an assignment of its own, as `std::pair` has: then the left side is an argument like any other.
        // A list also comes after the place. When others may use the last bytes of an object, GCC makes a temporary object first.
        const Expr *R = K->getArg(1), *V = valueOf(R, false);
        LV from, p;
        bool placed = false;
        if (V) valueOf(R, true);
        const bool direct = M->isTrivial() && !padded(T) && !isChoice(O);
        auto *L = V && direct ? dyn_cast<InitListExpr>(V->IgnoreImpCasts()) : nullptr;
        if (auto *F = V && direct && !L ? dyn_cast<CXXFunctionalCastExpr>(V) : nullptr) L = dyn_cast<InitListExpr>(F->getSubExpr()->IgnoreImpCasts());
        if (L && !(L->isSemanticForm() ? L : L->getSemanticForm())->isTransparent()) {
          p = lv(O);
          placed = true;
          this->placed(p, O);
          lateList = true;
        } else if (direct && callOf(V ? V : R) && !hasEffects(O)) between = [&] { p = lv(O); placed = true; this->placed(p, O); };
        if (V) { from.k = u.isMem(T) ? LV::Mem : LV::Reg; from.a = u.isMem(T) ? atom(tmp(V), "u64") : rv(V); }
        else if (u.isMem(T) || R->isGLValue()) from = lv(R); else { from.k = LV::Reg; from.a = rv(R); }
        between = nullptr;
        lateList = false;
        Val none = atom("", "");
        Val &v = !V && from.k == LV::Reg && R->isGLValue() ? none : from.a;
        std::optional<Pend> pv(std::in_place, *this, v);
        if (!placed) p = lv(O);
        if (p.k == LV::Mem) {
          Pend pl(*this, p.a);
          if (!placed && clash(p.a.fx, v.fx)) spill(v);
          settle(p.a);
        }
        pv.reset();
        Now n(*this, E);
        if (u.isMem(T)) copy(p.a.s, from.a, T); else store(p, load(from, T), T);
        return p;
      }
      if (M && O && u.pure(M).pure && u.pure(M).self) {
        unsigned first = isa<CXXOperatorCallExpr>(K) ? 1 : 0;
        Val r = valueCall(M, O, arrow, llvm::ArrayRef<const Expr *>(K->getArgs() + first, K->getNumArgs() - first), orderOf(K), &l);
        if (r.fx.acts()) hoist(r.s, r.fx);
        return l;
      }
      l.a = call(K, "");
      return l;
    }
    case Stmt::ImplicitCastExprClass: case Stmt::CStyleCastExprClass: case Stmt::CXXStaticCastExprClass: case Stmt::CXXFunctionalCastExprClass: case Stmt::CXXReinterpretCastExprClass: case Stmt::CXXConstCastExprClass: case Stmt::CXXDynamicCastExprClass:
      return lvCast(cast<CastExpr>(E));
    case Stmt::MaterializeTemporaryExprClass: {
      auto *M = cast<MaterializeTemporaryExpr>(E);
      const Expr *S = M->getSubExpr();
      bool extended = M->getStorageDuration() != SD_FullExpression;
      if (M->getStorageDuration() == SD_Static) u.fail(E->getExprLoc(), "temporary object of a static variable");
      if (u.isMem(S->getType())) { l.a = atom(tmp(S, extended, M), "u64"); return l; }
      if (value) { l.k = LV::Reg; l.a = rv(S); return l; }
      Val v = rv(S);
      LV p;
      auto k = kept.find(M);
      p.a = atom(k != kept.end() ? k->second.first : slot(u.size(S->getType()), u.alignOf(S->getType())), "u64");
      store(p, v, S->getType(), k == kept.end());
      return p;
    }
    case Stmt::CXXTypeidExprClass: {
      // The number of a type stands for the address of its `type_info`.
      auto *I = cast<CXXTypeidExpr>(E);
      if (I->isTypeOperand()) { l.a = atom(mark('I', std::to_string(u.typeId(I->getTypeOperand(C)))), "u64"); return l; }
      QualType T = I->getExprOperand()->getType();
      if (!I->isPotentiallyEvaluated()) { l.a = atom(mark('I', std::to_string(u.typeId(T))), "u64"); return l; }
      l.a = loadAt(bin("-", P_ADD, loadAt(lv(I->getExprOperand()).a, C.VoidPtrTy), number(8), "u64"), C.VoidPtrTy);
      return l;
    }
    case Stmt::StringLiteralClass: {
      auto *S = cast<StringLiteral>(E);
      if (S->getCharByteWidth() != 1) u.fail(E->getExprLoc(), "wide string");
      l.a = atom(mark('S', std::to_string(u.str(S->getBytes().str() + std::string(1, '\0')))), "u64");
      return l;
    }
    case Stmt::PredefinedExprClass: {
      auto *P = cast<PredefinedExpr>(E);
      // In C, `__PRETTY_FUNCTION__` is the name alone for GCC, and the declaration for Clang. `assert` prints it.
      if (P->getIdentKind() != PredefinedIdentKind::PrettyFunction || C.getLangOpts().CPlusPlus) return lv(P->getFunctionName());
      u.see(P->getFunctionName());
      l.a = atom(mark('S', std::to_string(u.str(F->getNameAsString() + std::string(1, '\0')))), "u64");
      return l;
    }
    case Stmt::OpaqueValueExprClass: {
      auto *O = cast<OpaqueValueExpr>(E);
      auto it = opaque.find(O);
      if (it != opaque.end()) return it->second;
      return lv(O->getSourceExpr());
    }
    case Stmt::CompoundLiteralExprClass: {
      auto *K = cast<CompoundLiteralExpr>(E);
      l.a = atom(tmp(K->getInitializer(), true), "u64");
      return l;
    }
    case Stmt::CXXRewrittenBinaryOperatorClass: return lv(cast<CXXRewrittenBinaryOperator>(E)->getSemanticForm());
    default: break;
  }
  if (!E->isGLValue()) {
    if (u.isMem(E->getType())) { l.a = atom(tmp(E), "u64"); return l; }
    l.k = LV::Reg;
    l.a = rv(E);
    return l;
  }
  u.fail(E->getExprLoc(), std::string("place ") + E->getStmtClassName());
}

/// The address of a place. One that is not in memory gets a copy there: only for functions that cannot tell.
Val Body::addr(const LV &l, QualType T) {
  if (l.k == LV::Mem) return l.a;
  if (l.k == LV::Bits) u.fail(SourceLocation(), "address of bits");
  LV p;
  p.a = atom(slot(u.size(T), u.alignOf(T)), "u64");
  store(p, l.a, T, true);
  return p.a;
}

Val Body::baseCast(Val p, const CastExpr *E, bool ptr, bool down) {
  // The path goes from the derived class to the base.
  const CXXRecordDecl *D;
  QualType T = down ? E->getType() : E->getSubExpr()->getType();
  if (ptr) T = T->getPointeeType();
  D = T->getAsCXXRecordDecl()->getDefinition();
  Val r = p;
  std::vector<Val> offs;
  uint64_t total = 0;
  const CXXRecordDecl *K = D;
  for (auto *B : E->path()) {
    auto *BD = B->getType()->getAsCXXRecordDecl()->getDefinition();
    uint64_t o = C.getASTRecordLayout(K).getBaseClassOffset(BD).getQuantity();
    if (o) {
      unsigned i = 0;
      for (auto &X : K->bases()) { if (X.getType()->getAsCXXRecordDecl()->getDefinition() == BD) break; i++; }
      offs.push_back(atom(mark('O', std::to_string(u.rec(K)) + ";b" + std::to_string(i)), "u64"));
    }
    total += o;
    K = BD;
  }
  if (!total) return r;
  bool check = ptr && E->getCastKind() != CK_UncheckedDerivedToBase && !isa<CXXThisExpr>(E->getSubExpr()->IgnoreParenImpCasts());
  if (check) { Pend pr(*this, r); settle(r); }
  Val s = r;
  for (auto &o : offs) s = bin(down ? "-" : "+", P_ADD, s, o, "u64");
  if (check) {
    Val c = atom("if " + r.at(P_EQ + 1) + " == 0 { 0u64 } else { " + s.s + " }", "u64");
    c.p = P_BLOCK;
    c.fx = s.fx;
    return c;
  }
  return s;
}

LV Body::lvCast(const CastExpr *E) {
  const Expr *S = E->getSubExpr();
  LV l;
  switch (E->getCastKind()) {
    case CK_NoOp: case CK_ConstructorConversion: case CK_UserDefinedConversion: case CK_FunctionToPointerDecay: return lv(S);
    case CK_LValueBitCast: l = lv(S); if (l.k != LV::Mem) l.a = addr(S), l.k = LV::Mem; return l;
    case CK_DerivedToBase: case CK_UncheckedDerivedToBase: l = lv(S); if (l.k == LV::Mem) l.a = baseCast(l.a, E, false, false); return l;
    case CK_BaseToDerived: l = lv(S); l.a = baseCast(l.a, E, false, true); return l;
    case CK_LValueToRValue: {
      // C only: a struct as a value.
      return lv(S);
    }
    case CK_Dynamic: {
      Val p = lv(S).a;
      l.a = dynamicCast(cast<CXXDynamicCastExpr>(E), p);
      return l;
    }
    default: break;
  }
  if (!E->isGLValue()) {
    if (u.isMem(E->getType())) { l.a = atom(tmp(E), "u64"); return l; }
    l.k = LV::Reg;
    l.a = rv(E);
    return l;
  }
  u.fail(E->getExprLoc(), std::string("cast of a place: ") + E->getCastKindName());
}

Val Body::dynamicCast(const CXXDynamicCastExpr *E, Val p) {
  bool ref = E->isGLValue();
  QualType T = ref ? E->getType() : E->getType()->getPointeeType();
  if (T->isVoidType()) return runtime("rt.dyn_top", {p}, "u64", true, false);
  int id = u.typeId(T);
  return runtime(ref ? "rt.dyn_ref" : "rt.dyn_cast", {p, atom(mark('I', std::to_string(id)), "u64")}, "u64", true, ref);
}
