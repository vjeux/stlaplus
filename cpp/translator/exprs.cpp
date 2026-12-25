// Expressions that are values, and expressions that are only evaluated for what they do.
#include "emit.h"
#include "clang/AST/StmtVisitor.h"
#include "clang/Basic/Builtins.h"

using namespace clang;

namespace {
bool names(const Stmt *S) {      // whether the source names something here, which is worth keeping
  if (isa<DeclRefExpr>(S) || isa<MemberExpr>(S)) return true;
  if (isa<UnaryExprOrTypeTraitExpr>(S)) return false;
  for (auto *K : S->children()) if (K && names(K)) return true;
  return false;
}
}

/// The value of an expression.
Val Body::rv(const Expr *E) {
  Val v = plainValue(E);
  // In C, comparisons and the like have the type `int`.
  return v.ty == "bool" && !C.getLangOpts().CPlusPlus && !E->getType()->isBooleanType() ? conv(v, "i32", "bool") : v;
}

/// A condition. In C that can be any number or pointer.
Val Body::truth(const Expr *E) {
  Val v = plainValue(E);
  return v.ty == "bool" || C.getLangOpts().CPlusPlus ? v : conv(v, "bool", v.ty);
}

Val Body::plainValue(const Expr *E) {
  if (u.lose(E, "value")) return !E->getType()->isVoidType() && !u.isMem(E->getType()) ? atom(u.zero(E->getType()), u.bty(E->getType())) : atom("()", "");
  u.see(E);
  QualType T = E->getType();
  if (T->isIntegralOrEnumerationType() && !E->isGLValue() && !isa<IntegerLiteral>(E) && !isa<CharacterLiteral>(E) && !names(E)) {
    Expr::EvalResult R;
    if (!E->isValueDependent() && E->EvaluateAsInt(R, C, Expr::SE_NoSideEffects)) return number(R.Val.getInt(), T);
  }
  switch (E->getStmtClass()) {
    case Stmt::ParenExprClass: return plainValue(cast<ParenExpr>(E)->getSubExpr());
    case Stmt::ConstantExprClass: return rv(cast<ConstantExpr>(E)->getSubExpr());
    case Stmt::ExprWithCleanupsClass: return rv(cast<ExprWithCleanups>(E)->getSubExpr());
    case Stmt::SubstNonTypeTemplateParmExprClass: return rv(cast<SubstNonTypeTemplateParmExpr>(E)->getReplacement());
    case Stmt::CXXDefaultArgExprClass: return rv(cast<CXXDefaultArgExpr>(E)->getExpr());
    case Stmt::CXXDefaultInitExprClass: return rv(cast<CXXDefaultInitExpr>(E)->getExpr());
    case Stmt::CXXBindTemporaryExprClass: return rv(cast<CXXBindTemporaryExpr>(E)->getSubExpr());
    case Stmt::CXXRewrittenBinaryOperatorClass: return rv(cast<CXXRewrittenBinaryOperator>(E)->getSemanticForm());
    case Stmt::GenericSelectionExprClass: return rv(cast<GenericSelectionExpr>(E)->getResultExpr());
    case Stmt::ChooseExprClass: return rv(cast<ChooseExpr>(E)->getChosenSubExpr());
    case Stmt::IntegerLiteralClass: return number(llvm::APSInt(cast<IntegerLiteral>(E)->getValue(), T->isUnsignedIntegerOrEnumerationType()), T);
    case Stmt::CharacterLiteralClass: {
      unsigned k = cast<CharacterLiteral>(E)->getValue();
      Val v = number(llvm::APSInt(llvm::APInt(32, k), false), T);
      if (k >= 32 && k < 127) v.s = std::string("'") + (k == '\'' || k == '\\' ? "\\" : "") + char(k) + "'";
      else if (k == '\n') v.s = "'\\n'"; else if (k == '\t') v.s = "'\\t'"; else if (k == '\r') v.s = "'\\r'";
      return v;
    }
    case Stmt::FloatingLiteralClass: {
      double d = cast<FloatingLiteral>(E)->getValueAsApproximateDouble();
      Val z = number(0);
      z.lit = true;
      char b[64];
      snprintf(b, sizeof b, "%.17g", d);
      std::string t = u.bty(T);
      // The shortest text that gives the same number.
      for (int k = 1; k <= 17; k++) { snprintf(b, sizeof b, "%.*g", k, d); if (t == "f32" ? strtof(b, nullptr) == float(d) : strtod(b, nullptr) == d) break; }
      std::string s = b;
      size_t e = s.find('e');
      if (s.find('.') == std::string::npos) s = e == std::string::npos ? s + ".0" : s.substr(0, e) + ".0" + s.substr(e);
      size_t p = s.find("e+");
      if (p != std::string::npos) s.erase(p + 1, 1);
      Val v = atom(s, t);
      v.raw = true;
      if (s[0] == '-') v.p = P_UNARY;
      return v;
    }
    case Stmt::CXXBoolLiteralExprClass: return atom(cast<CXXBoolLiteralExpr>(E)->getValue() ? "true" : "false", "bool");
    case Stmt::CXXNullPtrLiteralExprClass: case Stmt::GNUNullExprClass: return number(0);
    case Stmt::ImplicitValueInitExprClass: case Stmt::CXXScalarValueInitExprClass: {
      if (T->isVoidType()) return atom("()", "");
      Val v = atom(u.zero(T), u.bty(T));
      if (v.s == "0") { v.lit = true; v.n = 0; }
      if (v.s == "0.0") v.raw = true;
      return v;
    }
    case Stmt::UnaryExprOrTypeTraitExprClass: {
      auto *S = cast<UnaryExprOrTypeTraitExpr>(E);
      if (S->getKind() == UETT_SizeOf) return sizeOf(S->getTypeOfArgument());
      break;
    }
    case Stmt::DeclRefExprClass: {
      auto *D = cast<DeclRefExpr>(E)->getDecl();
      if (auto *K = dyn_cast<EnumConstantDecl>(D)) {
        std::string t = u.bty(T);
        Val x = number(K->getInitVal(), T);
        return atom(mark('N', std::to_string(u.constant(K, x.s, t))), t);
      }
      break;
    }
    case Stmt::MemberExprClass: {
      auto *D = cast<MemberExpr>(E)->getMemberDecl();
      if (auto *K = dyn_cast<EnumConstantDecl>(D)) {
        std::string t = u.bty(T);
        Val x = number(K->getInitVal(), T);
        return atom(mark('N', std::to_string(u.constant(K, x.s, t))), t);
      }
      if (!E->isGLValue()) { LV l = lv(E); return load(l, T); }
      break;
    }
    case Stmt::CXXThisExprClass: {
      if (thisCapture) { Val a = add(atom("this", "u64"), fieldOffset(thisCapture)); return thisCapture->getType()->isPointerType() ? loadAt(a, T) : a; }
      if (value) u.fail(E->getExprLoc(), "this as a pointer in a function without memory");
      return atom("this", "u64");
    }
    case Stmt::ImplicitCastExprClass: case Stmt::CStyleCastExprClass: case Stmt::CXXStaticCastExprClass: case Stmt::CXXFunctionalCastExprClass: case Stmt::CXXReinterpretCastExprClass: case Stmt::CXXConstCastExprClass: case Stmt::CXXDynamicCastExprClass: case Stmt::BuiltinBitCastExprClass:
      return rvCast(cast<CastExpr>(E));
    case Stmt::UnaryOperatorClass: return rvUnary(cast<UnaryOperator>(E));
    case Stmt::BinaryOperatorClass: case Stmt::CompoundAssignOperatorClass: return rvBinary(cast<BinaryOperator>(E));
    case Stmt::ConditionalOperatorClass: case Stmt::BinaryConditionalOperatorClass: return conditional(cast<AbstractConditionalOperator>(E));
    case Stmt::CallExprClass: case Stmt::CXXMemberCallExprClass: case Stmt::CXXOperatorCallExprClass: case Stmt::UserDefinedLiteralClass: {
      if (u.isMem(T)) { Val v = atom(tmp(E), "u64"); return v; }
      return call(cast<CallExpr>(E), "");
    }
    case Stmt::CXXConstructExprClass: case Stmt::CXXTemporaryObjectExprClass:
      if (u.isMem(T)) return atom(tmp(E), "u64");
      return construct(cast<CXXConstructExpr>(E));
    case Stmt::MaterializeTemporaryExprClass: { LV l = lv(E); return load(l, T); }
    case Stmt::CXXNewExprClass: return newExpr(cast<CXXNewExpr>(E));
    case Stmt::CXXParenListInitExprClass: {
      if (u.isMem(T)) return atom(tmp(E), "u64");
      auto I = cast<CXXParenListInitExpr>(E)->getInitExprs();
      auto *R = T->getAsRecordDecl();
      if (R && u.repr(R).kind == 1 && !I.empty() && u.repr(R).field->getType()->isReferenceType()) return addr(I.back());
      if (!R || u.repr(R).kind == 1) return I.empty() ? atom(u.zero(T), u.bty(T)) : rv(I.back());
      std::deque<Val> vs;
      size_t base = pend.size();
      auto FI = R->getDefinition()->field_begin();
      for (auto *X : I) { vs.push_back(FI->getType()->isReferenceType() ? addr(X) : rv(X)); pend.push_back(&vs.back()); ++FI; }
      Val v = atom("", u.bty(T));
      std::string s = u.anyClass(R) + " { ";
      unsigned i = 0;
      for (auto *F : R->getDefinition()->fields()) { s += (i ? ", " : "") + u.ident(F->getNameAsString()) + ": " + (i < vs.size() ? vs[i].s : u.zero(F->getType())); if (i < vs.size()) v.fx |= vs[i].fx; i++; }
      pend.resize(base);
      v.s = s + " }";
      return v;
    }
    case Stmt::InitListExprClass: {
      auto *L = cast<InitListExpr>(E);
      if (auto *S = L->getSemanticForm()) L = S;
      if (u.isMem(T)) return atom(tmp(E), "u64");
      auto *R = T->getAsRecordDecl();
      if (!R) { if (L->getNumInits() == 0) return rv(new (C) ImplicitValueInitExpr(T)); return rv(L->getInit(0)); }
      ClassRepr r = u.repr(R);
      const bool late = std::exchange(lateList, false);
      if (r.kind == 1) { if (L->getNumInits() == 0) return atom(u.zero(T), u.bty(T)); if (late && !r.field->getType()->isReferenceType()) return operand(L->getInit(L->getNumInits() - 1)); return r.field->getType()->isReferenceType() ? addr(L->getInit(L->getNumInits() - 1)) : rv(L->getInit(L->getNumInits() - 1)); }
      std::deque<Val> vs;
      size_t base = pend.size();
      std::string s = u.anyClass(R) + " { ";
      unsigned i = 0;
      if (auto *D = dyn_cast<CXXRecordDecl>(R)) i = D->getNumBases();
      auto FI = R->getDefinition()->field_begin();
      for (; i < L->getNumInits(); i++, ++FI) {
        lateList = late && isa<InitListExpr>(L->getInit(i)->IgnoreParens());
        vs.push_back(FI->getType()->isReferenceType() ? addr(L->getInit(i)) : late ? operand(L->getInit(i)) : rv(L->getInit(i)));
        lateList = false;
        pend.push_back(&vs.back());
      }
      Val v = atom("", u.bty(T));
      i = 0;
      if (late) { for (auto &x : vs) if (!x.late) spill(x); v.late = true; }
      for (auto *F : R->getDefinition()->fields()) { s += (i ? ", " : "") + u.ident(F->getNameAsString()) + ": " + (i < vs.size() ? vs[i].s : u.zero(F->getType())); if (i < vs.size()) v.fx |= vs[i].fx; i++; }
      pend.resize(base);
      v.s = s + " }";
      return v;
    }
    case Stmt::CXXThrowExprClass: throwExpr(cast<CXXThrowExpr>(E)); return atom("()", "");
    case Stmt::CXXDeleteExprClass: deleteExpr(cast<CXXDeleteExpr>(E)); return atom("()", "");
    case Stmt::CXXPseudoDestructorExprClass: effect(E); return atom("()", "");
    case Stmt::OpaqueValueExprClass: {
      auto *O = cast<OpaqueValueExpr>(E);
      auto it = opaqueVal.find(O);
      if (it != opaqueVal.end()) return it->second;
      return rv(O->getSourceExpr());
    }
    case Stmt::ArrayInitIndexExprClass: return atom(loopIndex.back(), "u64");
    case Stmt::StmtExprClass: {
      auto *B = cast<StmtExpr>(E)->getSubStmt();
      Fx fx;
      calls(fx);
      std::string t;
      if (!T->isVoidType()) { t = fresh("t"); hoist("let " + t + ": " + u.bty(T) + " = " + u.zero(T), Fx()); }
      const Stmt *Last = B->body_empty() ? nullptr : B->body_back();
      int old = ind;
      ind = 0;
      Full *of = full;
      Region *orr = region;
      std::vector<Val *> op;
      op.swap(pend);
      std::vector<std::string> ls = capture([&] {
        for (auto *S : B->body()) {
          if (S == Last && !t.empty()) { Full x; begin(x); Val v = rv(cast<Expr>(S)); end(x); for (auto &p : x.top.pre) line(p); line(t + " = " + v.s); }
          else stmt(S);
        }
      });
      pend.swap(op);
      full = of;
      region = orr;
      ind = old;
      hoist(nest("{", ls, "}"), fx);
      return t.empty() ? atom("()", "") : atom(t, u.bty(T));
    }
    case Stmt::VAArgExprClass: {
      auto *V = cast<VAArgExpr>(E);
      const Expr *S = V->getSubExpr()->IgnoreParenImpCasts();
      LV l = lv(S);
      settle(l.a);
      // A list of arguments is the address of the next one.
      Val p = loadAt(l.a, C.VoidPtrTy);
      std::string t = fresh("t");
      hoist("let " + t + ": u64 = " + p.s, p.fx);
      Fx fx;
      fx.write();
      writes();
      hoist(memory("set_u64", {l.a.s, t + " + 8"}), fx);
      if (u.isMem(T)) return loadAt(atom(t, "u64"), C.VoidPtrTy);
      return loadAt(atom(t, "u64"), T);
    }
    case Stmt::LambdaExprClass: return atom(tmp(E), "u64");
    case Stmt::CXXStdInitializerListExprClass: {
      if (u.isMem(T)) return atom(tmp(E), "u64");
      // The elements lie in memory, their address and number are the value.
      auto *S = cast<CXXStdInitializerListExpr>(E)->getSubExpr();
      Val v = lv(S).a;
      std::string s = u.anyClass(T->getAsRecordDecl()) + " { ";
      unsigned i = 0;
      for (auto *F : T->getAsRecordDecl()->getDefinition()->fields()) { s += (i ? ", " : "") + u.ident(F->getNameAsString()) + ": " + (i == 0 ? v.s : std::to_string(C.getAsConstantArrayType(S->getType())->getSize().getZExtValue())); i++; }
      v.s = s + " }";
      v.ty = u.bty(T);
      v.p = P_ATOM;
      v.lit = false;
      return v;
    }
    case Stmt::CXXTypeidExprClass: { LV l = lv(E); return l.a; }
    default: break;
  }
  if (E->isGLValue()) return load(lv(E), T);
  u.fail(E->getExprLoc(), std::string("expression ") + E->getStmtClassName());
}

Val Body::rvCast(const CastExpr *E) {
  const Expr *S = E->getSubExpr();
  QualType T = E->getType();
  switch (E->getCastKind()) {
    case CK_LValueToRValue: {
      APValue k;
      if (const VarDecl *V = constVar(S, k)) {
        std::string t = u.bty(T);
        if (k.isInt()) { Val x = number(k.getInt(), T); return atom(mark('N', std::to_string(u.constant(V, x.s, t))), t); }
        double d = k.getFloat().convertToDouble();
        Val x = rv(FloatingLiteral::Create(C, llvm::APFloat(d), true, C.DoubleTy, SourceLocation()));
        return atom(mark('N', std::to_string(u.constant(V, x.s, t))), t);
      }
      if (auto *K = dyn_cast<ConditionalOperator>(S->IgnoreParens())) {
        u.see(K);
        // Reads one of two places: a choice between two values.
        Val c = truth(K->getCond());
        Pend pc(*this, c);
        Val a = inner([&] { return load(lv(K->getTrueExpr()), T); });
        Val b = inner([&] { return load(lv(K->getFalseExpr()), T); });
        Val r = atom("if " + c.s + " { " + typed(a) + " } else { " + typed(b) + " }", u.bty(T));
        r.p = P_BLOCK;
        r.fx = c.fx; r.fx |= a.fx; r.fx |= b.fx;
        return r;
      }
      if (S->getType()->isNullPtrType()) return number(0);
      if (u.isMem(T)) return lv(S).a;
      return load(lv(S), T);
    }
    case CK_NoOp: case CK_ConstructorConversion: case CK_UserDefinedConversion: case CK_NonAtomicToAtomic: case CK_AtomicToNonAtomic:
      if (S->isGLValue()) return load(lv(S), T);
      return rv(S);
    case CK_IntegralCast: case CK_IntegralToFloating: case CK_FloatingToIntegral: case CK_FloatingCast: case CK_IntegralToBoolean: case CK_FloatingToBoolean: case CK_BooleanToSignedIntegral: case CK_PointerToIntegral: case CK_IntegralToPointer: case CK_PointerToBoolean: {
      Val v = rv(S);
      if (E->getCastKind() == CK_BooleanToSignedIntegral) { Val r = atom("if " + v.s + " { -1" + u.bty(T) + " } else { 0" + u.bty(T) + " }", u.bty(T)); r.p = P_BLOCK; r.fx = v.fx; return r; }
      return conv(v, u.bty(T), u.bty(S->getType()));
    }
    case CK_BitCast:
      if (E->getType()->isFunctionPointerType())
        if (auto *D = dyn_cast<DeclRefExpr>(S->IgnoreParenCasts())) if (auto *F = dyn_cast<FunctionDecl>(D->getDecl())) { int s = u.sym(F); u.U.ftypes[u.ftype(E->getType()->getPointeeType())].casts.push_back(s); }
      return rv(S);
    case CK_CPointerToObjCPointerCast: case CK_AddressSpaceConversion: case CK_ReinterpretMemberPointer: return rv(S);
    case CK_LValueToRValueBitCast: {
      Val a = addr(S);
      if (u.isMem(T)) return a;
      return loadAt(a, T);
    }
    case CK_LValueBitCast: return load(lvCast(E), T);
    case CK_ArrayToPointerDecay: case CK_FunctionToPointerDecay: case CK_BuiltinFnToFnPtr: return lv(S).a;
    case CK_NullToPointer: case CK_NullToMemberPointer:
      if (S->HasSideEffects(C)) effect(S); else u.see(S->IgnoreParens());
      return number(E->getCastKind() == CK_NullToMemberPointer && !T->isMemberFunctionPointerType() ? ~uint64_t(0) : 0);
    case CK_DerivedToBase: case CK_UncheckedDerivedToBase: { Val v = rv(S); return baseCast(v, E, true, false); }
    case CK_BaseToDerived: { Val v = rv(S); return baseCast(v, E, true, true); }
    case CK_Dynamic: { Val v = rv(S); return dynamicCast(cast<CXXDynamicCastExpr>(E), v); }
    case CK_ToVoid: effect(S); return atom("()", "");
    case CK_MemberPointerToBoolean: { Val v = rv(S); return bin("!=", P_EQ, v, S->getType()->isMemberFunctionPointerType() ? number(0) : atom("-1", "i64"), "bool"); }
    default: u.fail(E->getExprLoc(), std::string("cast ") + E->getCastKindName());
  }
}

/// Adds to or subtracts from a value of this type.
static std::string step(Unit &u, QualType T, std::string &) {
  if (T->isPointerType()) return "";
  return u.bty(T)[0] == 'f' ? "1.0" : "1";
}

LV Body::incdec(const UnaryOperator *E) {
  QualType T = E->getType();
  LV l = lv(E->getSubExpr());
  if (l.k != LV::Reg) { Pend p(*this, l.a); settle(l.a); }
  std::string x, by = T->isPointerType() ? sizeOf(T->getPointeeType()).s : step(u, T, x);
  const char *op = E->isIncrementOp() ? "+" : "-";
  if (l.k == LV::Reg) {
    Fx fx = l.a.fx;
    fx.w.push_back(l.var);
    Now n(*this, E);
    if (T->isBooleanType()) hoist(l.a.s + " = true" + tag(), fx); else hoist(l.a.s + " " + op + "= " + by + tag(), fx);
    return l;
  }
  Val v = load(l, T);
  Val r = atom(v.at(P_ADD) + " " + op + " " + by, v.ty);
  r.p = P_ADD;
  r.fx = v.fx;
  Now n(*this, E);
  store(l, r, T);
  return l;
}

Val Body::rvUnary(const UnaryOperator *E) {
  const Expr *S = E->getSubExpr();
  QualType T = E->getType();
  switch (E->getOpcode()) {
    case UO_AddrOf: {
      if (T->isMemberFunctionPointerType()) {
        auto *M = cast<CXXMethodDecl>(cast<DeclRefExpr>(S->IgnoreParens())->getDecl());
        return atom(mark('F', std::to_string(M->isVirtual() ? u.dispatcher(M) : u.sym(M))), "u64");
      }
      if (T->isMemberPointerType()) { Val v = fieldOffset(cast<FieldDecl>(cast<DeclRefExpr>(S->IgnoreParens())->getDecl())); return conv(v, "i64", "u64"); }
      LV l = lv(S);
      if (l.k != LV::Mem) u.fail(E->getExprLoc(), "address of a variable that is not in memory");
      return l.a;
    }
    case UO_Deref: return load(lv(E), T);
    case UO_Plus: case UO_Extension: return rv(S);
    case UO_Minus: {
      Val v = rv(S);
      if (v.raw) { v.s = v.s[0] == '-' ? v.s.substr(1) : "-" + v.s; v.p = v.s[0] == '-' ? P_UNARY : P_ATOM; return v; }
      if (v.lit) return conv(number(0 - v.n), v.ty, "u64");
      Val r = atom("-" + v.at(P_UNARY + 1), v.ty); r.p = P_UNARY; r.fx = v.fx; if (v.ty[0] == 'u') { r.s = "0 - " + v.at(P_ADD + 1); r.p = P_ADD; r.s = "0" + v.ty + " - " + v.at(P_ADD + 1); }
      return r;
    }
    case UO_Not: { Val v = rv(S); Val r = atom("~" + (v.lit ? "(" + typed(v) + ")" : v.at(P_UNARY)), v.ty); r.p = P_UNARY; r.fx = v.fx; return r; }
    case UO_LNot: { Val v = truth(S); Val r = atom("!" + v.at(P_UNARY), "bool"); r.p = P_UNARY; r.fx = v.fx; return r; }
    case UO_PreInc: case UO_PreDec: {
      LV l = lv(S);
      if (l.k == LV::Reg) { incdec(E); return l.a; }
      Pend p(*this, l.a);
      settle(l.a);
      std::string x, by = T->isPointerType() ? sizeOf(T->getPointeeType()).s : step(u, T, x), t = fresh("t");
      Val v = load(l, T);
      Fx fx = v.fx;
      hoist("let " + t + ": " + v.ty + " = " + v.at(P_ADD) + (E->isIncrementOp() ? " + " : " - ") + by, fx);
      Val r = atom(t, v.ty);
      { Now n(*this, E); store(l, r, T); }
      if (l.k == LV::Bits) return load(l, T);
      return r;
    }
    case UO_PostInc: case UO_PostDec: {
      LV l = lv(S);
      std::optional<Pend> p;
      if (l.k != LV::Reg) { p.emplace(*this, l.a); settle(l.a); }
      std::string x, by = T->isPointerType() ? sizeOf(T->getPointeeType()).s : step(u, T, x), t = fresh("t");
      Val v = load(l, T);
      hoist("let " + t + ": " + v.ty + " = " + v.s, v.fx);
      Val r = atom(t + (E->isIncrementOp() ? " + " : " - ") + by, v.ty);
      r.p = P_ADD;
      if (T->isBooleanType()) r = atom("true", "bool");
      { Now n(*this, E); store(l, r, T); }
      return atom(t, v.ty);
    }
    default: u.fail(E->getExprLoc(), "operator " + UnaryOperator::getOpcodeStr(E->getOpcode()).str());
  }
}

Val Body::arith(BinaryOperatorKind op, Val a, Val b, QualType T, SourceLocation L) {
  std::string t = a.ty;
  switch (op) {
    case BO_Add: return bin("+", P_ADD, a, b, t);
    case BO_Sub: return bin("-", P_ADD, a, b, t);
    case BO_Mul: return bin("*", P_MUL, a, b, t);
    case BO_Div: return bin("/", P_MUL, a, b, t);
    case BO_Rem: return bin("%", P_MUL, a, b, t);
    case BO_And: if (t == "bool") { Val r = bin("&", P_BAND, a, b, t); r.s = "bool_and(" + a.s + ", " + b.s + ")"; r.p = P_ATOM; return r; } return bin("&", P_BAND, a, b, t);
    case BO_Or: if (t == "bool") { Val r = bin("|", P_BOR, a, b, t); r.s = "bool_or(" + a.s + ", " + b.s + ")"; r.p = P_ATOM; return r; } return bin("|", P_BOR, a, b, t);
    case BO_Xor: if (t == "bool") return bin("!=", P_EQ, a, b, t); return bin("^", P_XOR, a, b, t);
    case BO_Shl: b = conv(b, t, b.ty); return bin("<<", P_SHIFT, a, b, t);
    case BO_Shr: b = conv(b, t, b.ty); return bin(">>", P_SHIFT, a, b, t);
    case BO_LT: return bin("<", P_REL, a, b, "bool");
    case BO_GT: return bin(">", P_REL, a, b, "bool");
    case BO_LE: return bin("<=", P_REL, a, b, "bool");
    case BO_GE: return bin(">=", P_REL, a, b, "bool");
    case BO_EQ: return bin("==", P_EQ, a, b, "bool");
    case BO_NE: return bin("!=", P_EQ, a, b, "bool");
    default: u.fail(L, "operator " + BinaryOperator::getOpcodeStr(op).str());
  }
}

/// Whether an expression names a variable. Conversions that keep the bits do not count.
bool Body::isVariable(const Expr *E) {
  while (true) {
    E = E->IgnoreParens();
    if (auto *X = chosen(E)) { E = X; continue; }
    if (auto *B = dyn_cast<BinaryOperator>(E); B && B->getOpcode() == BO_Comma && !B->getLHS()->HasSideEffects(C)) { E = B->getRHS(); continue; }
    auto *K = dyn_cast<CastExpr>(E);
    if (!K) break;
    QualType T = E->getType(), S = K->getSubExpr()->getType();
    auto k = K->getCastKind();
    bool bits = (k == CK_IntegralCast || k == CK_BitCast || k == CK_PointerToIntegral || k == CK_IntegralToPointer) && C.getTypeSize(T) == C.getTypeSize(S) && T->isBooleanType() == S->isBooleanType();
    if (k != CK_LValueToRValue && k != CK_NoOp && !bits) return false;
    E = K->getSubExpr();
  }
  // `*&x` and `*std::addressof(x)` are `x`.
  if (auto *D = dyn_cast<UnaryOperator>(E); D && D->getOpcode() == UO_Deref) {
    const Expr *P = D->getSubExpr()->IgnoreParenNoopCasts(C);
    if (auto *A = folded(P); A && P->getType()->isPointerType()) return isVariable(A);
    if (auto *A = dyn_cast<UnaryOperator>(P); A && A->getOpcode() == UO_AddrOf) return isVariable(A->getSubExpr());
  }
  if (auto *M = dyn_cast<MemberExpr>(E)) return isa<VarDecl>(M->getMemberDecl()) && !M->getMemberDecl()->getType()->isReferenceType() && !M->getBase()->HasSideEffects(C);
  auto *R = dyn_cast<DeclRefExpr>(E);
  if (!R || R->getDecl()->getType()->isReferenceType()) return false;
  auto c = captures.find(R->getDecl());
  if (c != captures.end()) return !c->second->getType()->isReferenceType();
  // `auto [x, y] = p`: for a pair or a tuple, or a member that is a reference, `x` is a reference, and a bit-field is converted.
  // Otherwise it is a variable for GCC.
  if (auto *B = dyn_cast<BindingDecl>(R->getDecl())) {
    auto *M = dyn_cast_or_null<MemberExpr>(B->getBinding());
    auto *F = M ? dyn_cast<FieldDecl>(M->getMemberDecl()) : nullptr;
    return !B->getHoldingVar() && !(F && (F->getType()->isReferenceType() || F->isBitField()));
  }
  return isa<VarDecl>(R->getDecl());
}

/// Whether an expression changes something, as GCC sees it. `std::move` and the like leave a mark in what stands around them, but
/// `std::move(*p)`, `*std::addressof(*p)` and an element of an array are only a place, like `*p`.
bool Body::hasEffects(const Expr *E) {
  auto place = [&](const Expr *A, bool move) {
    A = A->IgnoreParens();
    if (auto *D = dyn_cast<UnaryOperator>(A)) return D->getOpcode() == UO_Deref;
    auto *S = dyn_cast<ArraySubscriptExpr>(A);
    return S && !move && isa<ImplicitCastExpr>(S->getBase()) && cast<ImplicitCastExpr>(S->getBase())->getCastKind() == CK_ArrayToPointerDecay;
  };
  E = E->IgnoreParens();
  auto *D = dyn_cast<UnaryOperator>(E);
  const Expr *F = D && D->getOpcode() == UO_Deref ? D->getSubExpr()->IgnoreParens() : E;
  if (auto *A = folded(F); A && F->getType()->isPointerType() == (F != E) && place(A, cast<CallExpr>(F)->getBuiltinCallee() == Builtin::BImove)) E = A;
  // `std::addressof(*p)->x` is `p->x`.
  if (auto *M = dyn_cast<MemberExpr>(E); M && M->isArrow() && isa<FieldDecl>(M->getMemberDecl()))
    if (auto *A = folded(M->getBase()->IgnoreParens()); A && place(A, true) && M->getBase()->IgnoreParens()->getType()->isPointerType() && !A->getType()->isPointerType()) return hasEffects(A);
  if (E->HasSideEffects(C)) return true;
  std::function<bool(const Stmt *)> moves = [&](const Stmt *S) {
    if (auto *K = dyn_cast<Expr>(S)) if (folded(K)) return true;
    for (auto *X : S->children()) if (X && moves(X)) return true;
    return false;
  };
  return moves(E);
}

/// Whether the right operand is evaluated before the left one. GCC turns sums and comparisons around so that a variable stands
/// last, and a pointer first.
bool Body::rightFirst(const BinaryOperator *E) {
  const Expr *L = E->getLHS(), *R = E->getRHS();
  switch (E->getOpcode()) {
    case BO_Add: if (R->getType()->isPointerType()) return true; if (L->getType()->isPointerType()) return false; break;
    case BO_Mul: break;
    case BO_And: case BO_Or: case BO_Xor: case BO_LT: case BO_GT: case BO_LE: case BO_GE: case BO_EQ: case BO_NE: {
      // Two small numbers are compared as they are, not as an `int`.
      auto small = [](const Expr *X) { while (true) { X = X->IgnoreParens(); auto *K = dyn_cast<CastExpr>(X); if (!K || K->getCastKind() != CK_IntegralCast) return X; X = K->getSubExpr(); } };
      auto bits = [&](const Expr *X) { return X->getType()->isBooleanType() ? 1 : C.getTypeSize(X->getType()); };
      const Expr *l = small(L), *r = small(R);
      if (bits(l) == bits(r) && bits(l) < bits(L) && l->getType()->isUnsignedIntegerOrEnumerationType() == r->getType()->isUnsignedIntegerOrEnumerationType()) { L = l; R = r; }
      break;
    }
    default: return false;
  }
  return isVariable(L) && !isVariable(R);
}

Val Body::operand(const Expr *E) {
  Val v = rv(E);
  while (true) {
    E = E->IgnoreParens();
    if (auto *K = dyn_cast<CastExpr>(E)) {
      if (u.bty(K->getType()) != v.ty || K->getType()->isPointerType() != K->getSubExpr()->getType()->isPointerType() || K->getSubExpr()->getType()->isFunctionType()) return v;
      E = K->getSubExpr();
    } else if (auto *B = dyn_cast<BinaryOperator>(E)) {
      if (B->getOpcode() != BO_Comma && !B->isAssignmentOp()) return v;
      E = B->isAssignmentOp() ? B->getLHS() : B->getRHS();
    } else if (auto *O = dyn_cast<UnaryOperator>(E)) {
      if (!O->isPrefix() || !O->isIncrementDecrementOp()) return v;
      E = O->getSubExpr();
    } else break;
  }
  auto *R = dyn_cast<DeclRefExpr>(E);
  if (!R || named.count(R->getDecl()) || R->getType()->isRecordType()) return v;
  auto it = locals.find(R->getDecl());
  v.late = it != locals.end() && it->second.k == Local::Reg && v.s == it->second.name;
  return v;
}

LV Body::assign(const BinaryOperator *E, bool used) {
  QualType T = E->getLHS()->getType();
  if (u.isMem(T)) {        // C only
    Val v = lv(E->getRHS()).a;
    std::optional<Pend> pv(std::in_place, *this, v);
    LV l = lv(E->getLHS());
    std::optional<Pend> pl(std::in_place, *this, l.a);
    if (clash(l.a.fx, v.fx)) spill(v);
    settle(l.a);
    pl.reset();
    pv.reset();
    Now n(*this, E);
    copy(l.a.s, v, T);
    return l;
  }
  LV l;
  Val v = sides(E, l);
  if (used && l.k != LV::Reg) { Pend pv(*this, v); Pend pl(*this, l.a); settle(l.a); }
  Now n(*this, E);
  store(l, v, T);
  return l;
}

/// Evaluates both sides of an assignment, the right one first. Two cases are different in GCC: `*p = f()` reads `p` before `f`
/// is called, and `(c ? x : y) = v` looks at `c` first if evaluating `v` changes nothing.
Val Body::sides(const BinaryOperator *E, LV &l) {
  const Expr *L = E->getLHS(), *R = E->getRHS();
  if (isChoice(L) && !hasEffects(R)) {
    l = lv(L);
    std::optional<Pend> pl;
    if (l.k != LV::Reg) { pl.emplace(*this, l.a); spill(l.a); }
    return rv(R);
  }
  bool placed = false;
  // `*p = (f(), g())` calls `f`, then it is `*p = g()`.
  if (auto *V = valueOf(R, false)) { valueOf(R, true); R = V; }
  if (callOf(R) && !hasEffects(L) && !isChoice(L)) between = [&] { l = lv(L); placed = true; this->placed(l, L); };
  Val v = rv(R);
  between = nullptr;
  if (placed) return v;
  Pend pv(*this, v);
  l = lv(L);
  if (l.k != LV::Reg) { Pend pl(*this, l.a); if (clash(l.a.fx, v.fx)) spill(v); }
  return v;
}

LV Body::compound(const CompoundAssignOperator *E) {
  QualType T = E->getLHS()->getType(), CT = E->getComputationLHSType(), RT = E->getComputationResultType();
  Val b;
  LV l;
  if (E->getLHS()->HasSideEffects(C) && !hasEffects(E->getRHS())) {
    // GCC evaluates the right side first only if that changes something.
    l = lv(E->getLHS());
    std::optional<Pend> pl;
    if (l.k != LV::Reg) { pl.emplace(*this, l.a); settle(l.a); }
    b = rv(E->getRHS());
  } else {
    b = rv(E->getRHS());
    Pend pb(*this, b);
    l = lv(E->getLHS());
    if (l.k != LV::Reg) { Pend pl(*this, l.a); settle(l.a); }
    if (b.fx.wr || clashReg(l.a.fx, b.fx)) spill(b);
  }
  BinaryOperatorKind op = BinaryOperator::getOpForCompoundAssignment(E->getOpcode());
  std::string t = u.bty(T);
  if (T->isPointerType()) {
    Val k = conv(b, "u64", b.ty), sz = sizeOf(T->getPointeeType());
    b = k.lit && sz.lit ? number(k.n * sz.n) : sz.lit && sz.n == 1 ? k : bin("*", P_MUL, k, sz, "u64");
    b.ty = "u64";
  }
  static const std::map<BinaryOperatorKind, const char *> direct = {{BO_Add, "+="}, {BO_Sub, "-="}, {BO_Mul, "*="}, {BO_Div, "/="}, {BO_Rem, "%="}, {BO_And, "&="}, {BO_Or, "|="}, {BO_Xor, "^="}, {BO_Shl, "<<="}, {BO_Shr, ">>="}};
  bool same = T->isPointerType() || (u.bty(CT) == t && u.bty(RT) == t);
  if (l.k == LV::Reg && same && t != "bool") {
    if (op == BO_Shl || op == BO_Shr) b = conv(b, t, b.ty);
    Fx fx = b.fx;
    fx |= l.a.fx;
    fx.w.push_back(l.var);
    Now n(*this, E);
    hoist(l.a.s + " " + direct.at(op) + " " + b.s + tag(), fx);
    return l;
  }
  Val a = load(l, T);
  Val r;
  if (T->isPointerType()) r = arith(op, a, b, T, E->getExprLoc());
  else r = conv(arith(op, conv(a, u.bty(CT), t), b, CT, E->getExprLoc()), t, u.bty(RT));
  Now n(*this, E);
  store(l, r, T);
  return l;
}

Val Body::rvBinary(const BinaryOperator *E) {
  const Expr *L = E->getLHS(), *R = E->getRHS();
  QualType T = E->getType();
  BinaryOperatorKind op = E->getOpcode();
  if (op == BO_Comma) { effect(L); return rv(R); }
  if (op == BO_LAnd || op == BO_LOr) {
    Val a = truth(L);
    Pend pa(*this, a);
    Val b = inner([&] { return truth(R); });
    if (clashReg(a.fx, b.fx)) spill(a);
    return op == BO_LAnd ? bin("&&", P_AND, a, b, "bool") : bin("||", P_OR, a, b, "bool");
  }
  if (op == BO_PtrMemD || op == BO_PtrMemI) return load(lv(E), T);
  if (E->isAssignmentOp()) {
    if (E->getLHS()->getType()->isRecordType() && u.isMem(T)) return assign(E, true).a;
    // The value of an assignment is what is in the place then.
    if (op == BO_Assign) {
      LV l;
      Val v = sides(E, l);
      if (l.k == LV::Reg) { Now n(*this, E); store(l, v, L->getType()); return l.a; }
      std::optional<Pend> pv(std::in_place, *this, v), pl(std::in_place, *this, l.a);
      if (l.k == LV::Bits) { settle(l.a); pl.reset(); pv.reset(); { Now n(*this, E); store(l, v, L->getType()); } return load(l, L->getType()); }
      if (!v.lit && !v.fx.none()) spill(v);
      else if (!v.lit && v.s.size() > 20) { std::string t = fresh("t"); hoist("let " + t + ": " + v.ty + " = " + v.s, v.fx); v = atom(t, v.ty); }
      pl.reset();
      pv.reset();
      { Now n(*this, E); store(l, v, L->getType()); }
      return v;
    }
    LV l = compound(cast<CompoundAssignOperator>(E));
    return load(l, L->getType());
  }
  Operands o(*this, 2);
  bool right = rightFirst(E), shift = E->isShiftOp() || op == BO_Cmp;
  for (int i : {int(right), int(!right)}) { const Expr *X = i ? R : L; o.put(i, shift ? rv(X) : operand(X)); }
  o.done();
  Val a = o.v[0], b = o.v[1];
  o.close();
  Pend pa(*this, a);
  bool lp = L->getType()->isPointerType(), rp = R->getType()->isPointerType();
  if ((op == BO_Add || op == BO_Sub) && (lp || rp)) {
    if (lp && rp) {
      uint64_t sz = u.size(L->getType()->getPointeeType());
      Val d = bin("-", P_ADD, a, b, "u64");
      Val r = atom("(" + d.s + ").to_i64()", "i64");
      r.fx = d.fx;
      if (sz == 1) return r;
      if ((sz & (sz - 1)) == 0) { r.s += " >> " + std::to_string(__builtin_ctzll(sz)); r.p = P_SHIFT; }
      else { r.s += " / " + std::to_string(sz); r.p = P_MUL; }
      return r;
    }
    Val &p = lp ? a : b, &i = lp ? b : a;
    QualType PT = (lp ? L : R)->getType()->getPointeeType();
    Val k = conv(i, "u64", i.ty), sz = PT->isVoidType() || PT->isFunctionType() ? number(1) : sizeOf(PT);
    Val m = k.lit && sz.lit ? number(k.n * sz.n) : sz.lit && sz.n == 1 ? k : bin("*", P_MUL, k, sz, "u64");
    if (op == BO_Add) return lp ? add(p, m) : bin("+", P_ADD, m, p, "u64");
    return bin("-", P_ADD, p, m, "u64");
  }
  if (op == BO_Cmp) {
    // Less is -1, greater 1. A number that is none is 2.
    if (E->getType()->isRecordType() && u.repr(E->getType()->getAsRecordDecl()).kind != 1) u.fail(E->getExprLoc(), "comparison with a class as its result");
    Pend pb(*this, b);
    spill(a);
    spill(b);
    Val r = atom("if " + a.s + " < " + b.s + " { -1i8 } else if " + a.s + " == " + b.s + " { 0i8 } else " + (L->getType()->isFloatingType() ? "if " + a.s + " > " + b.s + " { 1i8 } else { 2i8 }" : "{ 1i8 }"), "i8");
    r.p = P_BLOCK;
    return r;
  }
  if (E->getType()->isRecordType()) u.fail(E->getExprLoc(), "comparison with a class as its result");
  return arith(op, a, b, T, E->getExprLoc());
}

const Expr *Body::throwSide(const AbstractConditionalOperator *E) {
  auto throws = [](const Expr *X) { return isa<CXXThrowExpr>(X->IgnoreParenCasts()); };
  if (!isa<ConditionalOperator>(E)) return nullptr;
  bool t = throws(E->getTrueExpr());
  if (!t && !throws(E->getFalseExpr())) return nullptr;
  Val c = truth(E->getCond());
  Fx fx = c.fx;
  fx.write();
  std::optional<Pend> pc(std::in_place, *this, c);
  auto s = innerStmts([&] { effect(t ? E->getTrueExpr() : E->getFalseExpr()); }, fx);
  pc.reset();
  hoist(nest("if " + (t ? c.s : "!" + c.at(P_UNARY)) + " {", s, "}"), fx);
  return t ? E->getFalseExpr() : E->getTrueExpr();
}

Val Body::conditional(const AbstractConditionalOperator *E) {
  QualType T = E->getType();
  if (!T->isVoidType()) if (auto *X = throwSide(E)) return X->isGLValue() ? load(lv(X), T) : rv(X);
  if (u.isMem(T)) return atom(tmp(E), "u64");
  if (auto *B = dyn_cast<BinaryConditionalOperator>(E)) {
    Val v = rv(B->getCommon());
    Pend pv(*this, v);
    spill(v);
    opaqueVal[B->getOpaqueValue()] = v;
  }
  if (T->isVoidType()) { effect(E); return atom("()", ""); }
  Expr::EvalResult K;
  if (E->getCond()->EvaluateAsRValue(K, C) && K.Val.isInt() && !K.HasSideEffects) return rv(K.Val.getInt().getBoolValue() ? E->getTrueExpr() : E->getFalseExpr());
  Val c = truth(E->getCond());
  Pend pc(*this, c);
  auto arm = [&](const Expr *X) { return inner([&] { return X->isGLValue() ? load(lv(X), T) : rv(X); }); };
  Val a = arm(E->getTrueExpr()), b = arm(E->getFalseExpr());
  auto text = [&](Val &v) { return v.p == P_BLOCK && v.s.compare(0, 2, "{ ") == 0 ? v.s : v.p == P_BLOCK && v.s.compare(0, 2, "{\n") == 0 ? v.s : "{ " + typed(v) + " }"; };
  Val r = atom("if " + c.s + " " + text(a) + " else " + text(b), u.bty(T));
  r.p = P_BLOCK;
  r.fx = c.fx; r.fx |= a.fx; r.fx |= b.fx;
  if (clashReg(c.fx, a.fx) || clashReg(c.fx, b.fx)) r.fx.write();
  return r;
}

/// Evaluates an expression whose value nobody wants. Calls of functions that only read are left out: they change nothing
/// and no exception comes out of them (see Unit::quiet, and tests/audit.cpp, which looks for lost calls).
void Body::effect(const Expr *E) {
  E = E->IgnoreParens();
  if (u.lose(E, "effect")) return;
  u.see(E);
  switch (E->getStmtClass()) {
    case Stmt::ExprWithCleanupsClass: effect(cast<ExprWithCleanups>(E)->getSubExpr()); return;
    case Stmt::ConstantExprClass: case Stmt::IntegerLiteralClass: case Stmt::CXXBoolLiteralExprClass: case Stmt::CXXNullPtrLiteralExprClass: case Stmt::DeclRefExprClass: case Stmt::CXXThisExprClass: case Stmt::ImplicitValueInitExprClass: case Stmt::CXXScalarValueInitExprClass: return;
    case Stmt::SubstNonTypeTemplateParmExprClass: return;
    case Stmt::CXXDefaultArgExprClass: effect(cast<CXXDefaultArgExpr>(E)->getExpr()); return;
    case Stmt::ImplicitCastExprClass: case Stmt::CStyleCastExprClass: case Stmt::CXXStaticCastExprClass: case Stmt::CXXFunctionalCastExprClass: case Stmt::CXXReinterpretCastExprClass: case Stmt::CXXConstCastExprClass:
      if (cast<CastExpr>(E)->getCastKind() != CK_Dynamic) { effect(cast<CastExpr>(E)->getSubExpr()); return; }
      break;
    case Stmt::UnaryOperatorClass: {
      auto *U = cast<UnaryOperator>(E);
      if (U->isIncrementDecrementOp()) { incdec(U); return; }
      effect(U->getSubExpr());
      return;
    }
    case Stmt::MemberExprClass: effect(cast<MemberExpr>(E)->getBase()); return;
    case Stmt::BinaryOperatorClass: case Stmt::CompoundAssignOperatorClass: {
      auto *B = cast<BinaryOperator>(E);
      if (B->getOpcode() == BO_Assign) { assign(B, false); return; }
      if (B->isAssignmentOp()) { compound(cast<CompoundAssignOperator>(B)); return; }
      if (B->getOpcode() == BO_LAnd || B->getOpcode() == BO_LOr) {
        Val c = truth(B->getLHS());
        std::optional<Pend> pc(std::in_place, *this, c);
        Fx fx = c.fx;
        auto s = innerStmts([&] { effect(B->getRHS()); }, fx);
        pc.reset();
        if (s.empty()) { if (c.fx.acts()) hoist("let _ = " + c.s, c.fx); return; }
        hoist(nest("if " + (B->getOpcode() == BO_LAnd ? c.s : "!" + c.at(P_UNARY)) + " {", s, "}"), fx);
        return;
      }
      bool right = rightFirst(B);
      effect(right ? B->getRHS() : B->getLHS());
      effect(right ? B->getLHS() : B->getRHS());
      return;
    }
    case Stmt::ConditionalOperatorClass: {
      auto *K = cast<ConditionalOperator>(E);
      Expr::EvalResult R;
      if (K->getCond()->EvaluateAsRValue(R, C) && R.Val.isInt() && !R.HasSideEffects) { effect(R.Val.getInt().getBoolValue() ? K->getTrueExpr() : K->getFalseExpr()); return; }
      Val c = truth(K->getCond());
      std::optional<Pend> pc(std::in_place, *this, c);
      Fx fx = c.fx;
      auto a = innerStmts([&] { effect(K->getTrueExpr()); }, fx), b = innerStmts([&] { effect(K->getFalseExpr()); }, fx);
      pc.reset();
      if (a.empty() && b.empty()) { if (c.fx.acts()) hoist("let _ = " + c.s, c.fx); return; }
      if (a.empty()) { hoist(nest("if !" + c.at(P_UNARY) + " {", b, "}"), fx); return; }
      std::string s = nest("if " + c.s + " {", a, "}");
      if (!b.empty()) s += nest(" else {", b, "}");
      hoist(s, fx);
      return;
    }
    case Stmt::CallExprClass: case Stmt::CXXMemberCallExprClass: case Stmt::CXXOperatorCallExprClass: case Stmt::UserDefinedLiteralClass: {
      if (u.isMem(E->getType()) && !E->isGLValue()) { tmp(E); return; }
      Val v;
      auto *D = cast<CallExpr>(E)->getDirectCallee();
      if (E->isGLValue() && D && (u.pure(D).self || D->getBuiltinID() == Builtin::BImove || D->getBuiltinID() == Builtin::BIforward || (isa<CXXMethodDecl>(D) && (cast<CXXMethodDecl>(D)->isTrivial() || u.plainAssign(cast<CXXMethodDecl>(D)))))) { LV l = lv(E); if (l.k != LV::Reg && l.a.fx.acts()) hoist("let _ = " + l.a.s, l.a.fx); return; }
      v = call(cast<CallExpr>(E), "");
      if (v.s == "()" || (v.fx.none() && !v.ty.empty())) return;
      if (!v.fx.acts() && !v.ty.empty()) return;
      hoist((v.ty.empty() ? "" : "let _ = ") + v.s, v.fx);
      return;
    }
    case Stmt::CXXBindTemporaryExprClass: case Stmt::CXXConstructExprClass: case Stmt::CXXTemporaryObjectExprClass: case Stmt::MaterializeTemporaryExprClass: {
      const Expr *S = E;
      if (auto *M = dyn_cast<MaterializeTemporaryExpr>(S)) S = M->getSubExpr();
      if (u.isMem(S->getType())) { tmp(S); return; }
      Val v = rv(S);
      if (v.fx.acts()) hoist("let _ = " + v.s, v.fx);
      return;
    }
    case Stmt::CXXDeleteExprClass: deleteExpr(cast<CXXDeleteExpr>(E)); return;
    case Stmt::CXXThrowExprClass: throwExpr(cast<CXXThrowExpr>(E)); return;
    case Stmt::CXXPseudoDestructorExprClass: { auto *P = cast<CXXPseudoDestructorExpr>(E); if (P->getBase()->HasSideEffects(C)) effect(P->getBase()); return; }
    case Stmt::LambdaExprClass: return;
    case Stmt::StringLiteralClass: return;
    default: break;
  }
  if (u.isMem(E->getType()) && !E->isGLValue()) { tmp(E); return; }
  Val v = E->isGLValue() ? lv(E).a : rv(E);
  if (v.fx.acts()) hoist((v.ty.empty() ? "" : "let _ = ") + v.s, v.fx);
}
