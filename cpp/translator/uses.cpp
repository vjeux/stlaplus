#include "uses.h"
#include "clang/Basic/Builtins.h"

using namespace clang;

void Uses::function(const FunctionDecl *F) {
  byRef = F->getReturnType()->isReferenceType();
  if (auto *K = dyn_cast<CXXConstructorDecl>(F)) for (auto *I : K->inits()) if (I->getInit()) expr(I->getInit(), I->isMemberInitializer() && I->getMember()->getType()->isReferenceType());
  if (F->getBody()) stmt(F->getBody());
}

void Uses::variable(const VarDecl *V) {
  if (V->getInit() && !V->getInit()->isValueDependent()) expr(V->getInit(), V->getType()->isReferenceType());
  if (auto *D = dyn_cast<DecompositionDecl>(V)) for (auto *B : D->bindings()) if (auto *H = B->getHoldingVar()) variable(H);
}

void Uses::stmt(const Stmt *S) {
  if (!S) return;
  if (auto *E = dyn_cast<Expr>(S)) { expr(E, false); return; }
  if (auto *D = dyn_cast<DeclStmt>(S)) { for (auto *K : D->decls()) if (auto *V = dyn_cast<VarDecl>(K)) variable(V); return; }
  if (auto *R = dyn_cast<ReturnStmt>(S)) { if (R->getRetValue()) expr(R->getRetValue(), byRef); return; }
  if (auto *I = dyn_cast<IfStmt>(S)) {
    if (I->isConstexpr() && I->getNondiscardedCase(u.C)) { stmt(I->getInit()); stmt(*I->getNondiscardedCase(u.C)); return; }
  }
  for (const Stmt *K : S->children()) stmt(K);
}

/// The place that an assignment changes.
void Uses::change(const Expr *E) {
  while (true) {
    E = E->IgnoreParens();
    if (auto *M = dyn_cast<MemberExpr>(E)) { if (M->isArrow()) return; E = M->getBase(); continue; }
    if (auto *C = dyn_cast<ImplicitCastExpr>(E)) { if (C->getCastKind() == CK_NoOp) { E = C->getSubExpr(); continue; } return; }
    if (auto *B = dyn_cast<BinaryOperator>(E)) { if (B->isAssignmentOp()) { E = B->getLHS(); continue; } if (B->getOpcode() == BO_Comma) { E = B->getRHS(); continue; } return; }
    if (auto *U = dyn_cast<UnaryOperator>(E)) { if (U->isPrefix() && U->isIncrementDecrementOp()) { E = U->getSubExpr(); continue; } return; }
    if (auto *D = dyn_cast<DeclRefExpr>(E)) {
      if (auto *B = dyn_cast<BindingDecl>(D->getDecl())) { if (!B->getBinding()) return; E = B->getBinding(); continue; }
      assigned.insert(D->getDecl());
    }
    if (isa<ConditionalOperator>(E)) expr(E, true);
    return;
  }
}

void Uses::args(const FunctionDecl *D, llvm::ArrayRef<const Expr *> A, const FunctionProtoType *P) {
  bool pure = !all && D && u.pure(D).pure;
  for (unsigned i = 0; i < A.size(); i++) {
    bool ref = P && i < P->getNumParams() && P->getParamType(i)->isReferenceType();
    expr(A[i], ref && !pure && (all || !(D && u.readOnlyParam(D, i))));
  }
}

void Uses::object(const FunctionDecl *D, const Expr *O, bool arrow) {
  if (arrow || !O->isGLValue()) { expr(O, false); return; }
  if (D && u.pure(D).pure) { if (u.pure(D).mutThis) change(O); expr(O, false); return; }
  expr(O, true);
}

void Uses::expr(const Expr *E, bool A) {
  if (!E) return;
  switch (E->getStmtClass()) {
    case Stmt::DeclRefExprClass: {
      auto *D = cast<DeclRefExpr>(E)->getDecl();
      if (auto *B = dyn_cast<BindingDecl>(D)) { if (B->getBinding()) expr(B->getBinding(), A); return; }
      if (A) taken.insert(D);
      return;
    }
    case Stmt::ParenExprClass: case Stmt::ConstantExprClass: case Stmt::ExprWithCleanupsClass: case Stmt::SubstNonTypeTemplateParmExprClass:
      for (const Stmt *K : E->children()) if (auto *X = dyn_cast_or_null<Expr>(K)) expr(X, A);
      return;
    case Stmt::ImplicitCastExprClass: case Stmt::CStyleCastExprClass: case Stmt::CXXStaticCastExprClass: case Stmt::CXXFunctionalCastExprClass: case Stmt::CXXReinterpretCastExprClass: case Stmt::CXXConstCastExprClass: case Stmt::CXXDynamicCastExprClass: {
      auto *K = cast<CastExpr>(E);
      const Expr *S = K->getSubExpr();
      if (K->getCastKind() == CK_LValueToRValue) { expr(S, false); return; }
      if (K->getCastKind() == CK_ArrayToPointerDecay || K->getCastKind() == CK_LValueBitCast || K->getCastKind() == CK_LValueToRValueBitCast || K->getCastKind() == CK_Dynamic) { expr(S, true); return; }
      expr(S, S->isGLValue() && A);
      return;
    }
    case Stmt::MemberExprClass: {
      auto *M = cast<MemberExpr>(E);
      bool ref = M->getMemberDecl()->getType()->isReferenceType();
      expr(M->getBase(), !M->isArrow() && A && !ref);
      return;
    }
    case Stmt::UnaryOperatorClass: {
      auto *U = cast<UnaryOperator>(E);
      if (U->getOpcode() == UO_AddrOf) { expr(U->getSubExpr(), true); return; }
      if (U->isIncrementDecrementOp()) { change(U->getSubExpr()); expr(U->getSubExpr(), A && U->isPrefix()); return; }
      expr(U->getSubExpr(), false);
      return;
    }
    case Stmt::BinaryOperatorClass: case Stmt::CompoundAssignOperatorClass: {
      auto *B = cast<BinaryOperator>(E);
      if (B->isAssignmentOp()) { change(B->getLHS()); expr(B->getLHS(), A); expr(B->getRHS(), false); return; }
      if (B->getOpcode() == BO_Comma) { expr(B->getLHS(), false); expr(B->getRHS(), A); return; }
      if (B->getOpcode() == BO_PtrMemD) { expr(B->getLHS(), true); expr(B->getRHS(), false); return; }
      expr(B->getLHS(), false);
      expr(B->getRHS(), false);
      return;
    }
    case Stmt::ConditionalOperatorClass: {
      auto *K = cast<ConditionalOperator>(E);
      expr(K->getCond(), false);
      expr(K->getTrueExpr(), A);
      expr(K->getFalseExpr(), A);
      return;
    }
    case Stmt::CXXOperatorCallExprClass: {
      auto *K = cast<CXXOperatorCallExpr>(E);
      llvm::ArrayRef<const Expr *> Args(K->getArgs(), K->getNumArgs());
      auto *D = K->getDirectCallee();
      auto *M = dyn_cast_or_null<CXXMethodDecl>(D);
      auto *P = D ? D->getType()->getAs<FunctionProtoType>() : nullptr;
      if (M && !M->isStatic()) {
        if ((M->isCopyAssignmentOperator() || M->isMoveAssignmentOperator()) && M->isTrivial() && !u.isMem(Args[0]->getType())) { change(Args[0]); expr(Args[0], A); expr(Args[1], false); return; }
        if (A && u.pure(M).self) expr(Args[0], true);
        object(M, Args[0], false);
        args(M, Args.drop_front(), P);
        return;
      }
      if (!D) expr(K->getCallee(), false);
      args(D, Args, P);
      return;
    }
    case Stmt::CXXMemberCallExprClass: {
      auto *K = cast<CXXMemberCallExpr>(E);
      auto *D = K->getMethodDecl();
      if (auto *M = dyn_cast<MemberExpr>(K->getCallee()->IgnoreParens())) {
        if (D && A && u.pure(D).self && !M->isArrow()) expr(M->getBase(), true);
        object(D, M->getBase(), M->isArrow());
      } else expr(K->getCallee(), false);
      args(D, llvm::ArrayRef<const Expr *>(K->getArgs(), K->getNumArgs()), D ? D->getType()->getAs<FunctionProtoType>() : nullptr);
      return;
    }
    case Stmt::CallExprClass: case Stmt::UserDefinedLiteralClass: {
      auto *K = cast<CallExpr>(E);
      auto *D = K->getDirectCallee();
      if (D) {
        unsigned id = D->getBuiltinID();
        if (id == Builtin::BImove || id == Builtin::BIforward || id == Builtin::BIas_const || id == Builtin::BImove_if_noexcept) { expr(K->getArg(0), A); return; }
        if (id == Builtin::BIaddressof || id == Builtin::BI__addressof || id == Builtin::BI__builtin_addressof) { expr(K->getArg(0), true); return; }
        // `x.f()` with a static `f` evaluates `x` all the same.
        if (auto *M = dyn_cast<MemberExpr>(K->getCallee()->IgnoreParenImpCasts())) expr(M->getBase(), false);
      } else expr(K->getCallee(), false);
      const FunctionProtoType *P = nullptr;
      if (D) P = D->getType()->getAs<FunctionProtoType>();
      else if (auto *T = K->getCallee()->getType()->getAs<PointerType>()) P = T->getPointeeType()->getAs<FunctionProtoType>();
      args(D, llvm::ArrayRef<const Expr *>(K->getArgs(), K->getNumArgs()), P);
      return;
    }
    case Stmt::CXXConstructExprClass: case Stmt::CXXTemporaryObjectExprClass: {
      auto *K = cast<CXXConstructExpr>(E);
      llvm::ArrayRef<const Expr *> Args(K->getArgs(), K->getNumArgs());
      auto *D = K->getConstructor();
      if (D->isCopyOrMoveConstructor() && (D->isTrivial() || K->isElidable())) { for (auto *X : Args) expr(X, u.isMem(K->getType()) && X->isGLValue()); return; }
      args(D, Args, D->getType()->getAs<FunctionProtoType>());
      return;
    }
    case Stmt::MaterializeTemporaryExprClass: expr(cast<MaterializeTemporaryExpr>(E)->getSubExpr(), false); return;
    case Stmt::CXXDefaultArgExprClass: expr(cast<CXXDefaultArgExpr>(E)->getExpr(), A); return;
    case Stmt::CXXDefaultInitExprClass: expr(cast<CXXDefaultInitExpr>(E)->getExpr(), A); return;
    case Stmt::LambdaExprClass: {
      auto *L = cast<LambdaExpr>(E);
      auto I = L->capture_init_begin();
      for (auto &K : L->captures()) {
        const Expr *X = *I++;
        if (K.capturesVariable() && K.getCaptureKind() == LCK_ByRef) { if (X) expr(X, true); else taken.insert(K.getCapturedVar()); }
        else if (X) expr(X, false);
      }
      return;
    }
    case Stmt::InitListExprClass: {
      auto *L = cast<InitListExpr>(E);
      if (auto *S = L->getSemanticForm()) L = S;
      auto *R = L->getType()->getAsRecordDecl();
      if (R && !R->isUnion()) {
        unsigned i = 0;
        if (auto *D = dyn_cast<CXXRecordDecl>(R)) for (unsigned k = 0; k < D->getNumBases() && i < L->getNumInits(); k++) expr(L->getInit(i++), false);
        for (auto *F : R->fields()) { if (F->isUnnamedBitField()) continue; if (i < L->getNumInits()) expr(L->getInit(i++), F->getType()->isReferenceType()); }
        return;
      }
      for (unsigned i = 0; i < L->getNumInits(); i++) expr(L->getInit(i), false);
      return;
    }
    case Stmt::StmtExprClass: stmt(cast<StmtExpr>(E)->getSubStmt()); return;
    case Stmt::OpaqueValueExprClass: if (auto *S = cast<OpaqueValueExpr>(E)->getSourceExpr()) expr(S, A); return;
    case Stmt::CXXRewrittenBinaryOperatorClass: expr(cast<CXXRewrittenBinaryOperator>(E)->getSemanticForm(), A); return;
    case Stmt::UnaryExprOrTypeTraitExprClass: case Stmt::CXXNoexceptExprClass: case Stmt::RequiresExprClass: return;
    default:
      for (const Stmt *K : E->children()) {
        if (auto *X = dyn_cast_or_null<Expr>(K)) expr(X, X->isGLValue()); else stmt(K);
      }
  }
}
