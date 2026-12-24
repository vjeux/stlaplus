// `--audit`: does every assignment and every statement of a function come out in Blood? This walks the syntax tree on its
// own, without the code that translates it, and looks for each assignment's mark in the text that came out.
#include "emit.h"
#include "clang/AST/RecursiveASTVisitor.h"
#include "clang/Analysis/CFG.h"
#include <iostream>
using namespace clang;

namespace {
struct Walk : RecursiveASTVisitor<Walk> {
  using Base = RecursiveASTVisitor<Walk>;
  Unit &u;
  const std::string &body;
  Walk(Unit &u, const std::string &body) : u(u), body(body) {}
  bool shouldVisitTemplateInstantiations() const { return true; }
  bool shouldVisitImplicitCode() const { return true; }

  // What never runs.
  bool TraverseUnaryExprOrTypeTraitExpr(UnaryExprOrTypeTraitExpr *) { return true; }
  bool TraverseCXXNoexceptExpr(CXXNoexceptExpr *) { return true; }
  bool TraverseRequiresExpr(RequiresExpr *) { return true; }
  bool TraverseTypeTraitExpr(TypeTraitExpr *) { return true; }
  bool TraverseConceptSpecializationExpr(ConceptSpecializationExpr *) { return true; }
  bool TraverseDecltypeTypeLoc(DecltypeTypeLoc, bool = true) { return true; }
  bool TraverseTypeLoc(TypeLoc, bool = true) { return true; }
  bool TraverseCXXTypeidExpr(CXXTypeidExpr *) { return true; }
  // Functions of their own.
  bool TraverseLambdaExpr(LambdaExpr *E) { for (auto *I : E->capture_inits()) if (I) TraverseStmt(I); return true; }
  bool TraverseCXXRecordDecl(CXXRecordDecl *) { return true; }
  bool TraverseClassTemplateSpecializationDecl(ClassTemplateSpecializationDecl *) { return true; }
  bool TraverseFunctionDecl(FunctionDecl *) { return true; }
  bool TraverseTypedefDecl(TypedefDecl *) { return true; }
  bool TraverseTypeAliasDecl(TypeAliasDecl *) { return true; }
  bool TraverseStaticAssertDecl(StaticAssertDecl *) { return true; }

  bool constant(const Expr *E, bool &v) {
    Expr::EvalResult R;
    if (!E || E->isValueDependent() || !E->EvaluateAsRValue(R, u.C) || R.HasSideEffects || !R.Val.isInt()) return false;
    v = R.Val.getInt().getBoolValue();
    return true;
  }
  bool TraverseIfStmt(IfStmt *S) {
    see(S);
    if (S->isConstexpr()) {
      if (S->getInit()) TraverseStmt(S->getInit());
      u.tally["branches of `if constexpr` that Clang leaves out"]++;
      if (auto N = S->getNondiscardedCase(u.C)) if (*N) TraverseStmt(*N);
      return true;
    }
    return Base::TraverseIfStmt(S);
  }
  bool TraverseConditionalOperator(ConditionalOperator *E) {
    bool v;
    if (constant(E->getCond(), v)) { u.tally["sides of `?:` whose condition is known"]++; return TraverseStmt(v ? E->getTrueExpr() : E->getFalseExpr()); }
    return Base::TraverseConditionalOperator(E);
  }
  bool TraverseStmt(Stmt *S, DataRecursionQueue * = nullptr) {
    if (!S) return true;
    if (auto *E = dyn_cast<Expr>(S)) {
      // A number that Clang can compute, without any effect.
      Expr::EvalResult R;
      if (!E->isValueDependent() && !E->isGLValue() && E->getType()->isIntegralOrEnumerationType() && E->EvaluateAsInt(R, u.C, Expr::SE_NoSideEffects)) { u.tally["numbers that Clang computes"]++; return true; }
      if (auto *D = dyn_cast<CXXDefaultArgExpr>(E)) return TraverseStmt(D->getExpr());
      if (auto *D = dyn_cast<CXXDefaultInitExpr>(E)) return TraverseStmt(D->getExpr());
      if (auto *D = dyn_cast<SubstNonTypeTemplateParmExpr>(E)) return TraverseStmt(D->getReplacement());
      if (auto *D = dyn_cast<InitListExpr>(E)) { if (D->isSemanticForm()) { for (auto *I : D->inits()) TraverseStmt(I); return true; } }
      if (auto *D = dyn_cast<OpaqueValueExpr>(E)) { (void)D; return true; }
    }
    return Base::TraverseStmt(S);
  }

  /// Whether the program can come to a statement, by Clang's own graph of the function.
  const FunctionDecl *F = nullptr;
  std::unique_ptr<CFG> graph;
  llvm::DenseSet<const Stmt *> reached;
  bool never(const Stmt *S) {
    if (!graph) {
      CFG::BuildOptions o;
      o.setAllAlwaysAdd();
      graph = CFG::buildCFG(F, F->getBody(), &u.C, o);
      if (!graph) return false;
      std::vector<const CFGBlock *> todo{&graph->getEntry()};
      llvm::DenseSet<const CFGBlock *> seen;
      while (!todo.empty()) {
        auto *b = todo.back();
        todo.pop_back();
        if (!b || !seen.insert(b).second) continue;
        for (auto &e : *b) if (auto s = e.getAs<CFGStmt>()) reached.insert(s->getStmt());
        for (auto &n : b->succs()) todo.push_back(n.getReachableBlock());
      }
    }
    return graph && !reached.count(S);
  }

  void where(const char *what, const Stmt *S) {
    if (isa<Expr>(S) && never(S)) { u.tally[std::string("never reached, says Clang: ") + what]++; return; }
    u.tally["LOST " + std::string(what) + "\t" + S->getStmtClassName() + "\t" + S->getBeginLoc().printToString(u.SM) + "\t" + u.context]++;
  }
  void assigned(const char *what, const Expr *E) {
    u.tally[what]++;
    auto it = u.marks.find(E);
    std::string m = std::string(1, ir::OPEN) + "#" + (it == u.marks.end() ? "?" : std::to_string(it->second)) + ir::CLOSE;
    if (body.find(m) != std::string::npos || u.written.count(E)) return;
    where(what, E);
  }
  bool VisitBinaryOperator(BinaryOperator *E) { if (E->getOpcode() == BO_Assign) assigned("assignments", E); return true; }
  bool VisitCompoundAssignOperator(CompoundAssignOperator *E) { assigned("assignments with an operation", E); return true; }
  bool VisitUnaryOperator(UnaryOperator *E) { if (E->isIncrementDecrementOp()) assigned("increments and decrements", E); return true; }
  bool VisitCallExpr(CallExpr *E) {
    auto *M = dyn_cast_or_null<CXXMethodDecl>(E->getDirectCallee());
    if (M && (M->isCopyAssignmentOperator() || M->isMoveAssignmentOperator()) && M->isTrivial()) assigned("assignments of whole objects", E);
    return true;
  }

  // Statements: each has to go through the translation, and to leave something unless it does nothing.
  void see(Stmt *S) {
    u.tally[std::string("statements: ") + S->getStmtClassName()]++;
    auto it = u.written.find(S);
    if (it == u.written.end()) { where("statement", S); return; }
    if (it->second == 0) { u.tally[std::string("without code: ") + S->getStmtClassName()]++; if (isa<IfStmt>(S)) u.tally["EMPTY\t" + S->getBeginLoc().printToString(u.SM)]++; }
  }
#define SEE(T) bool Visit##T(T *S) { see(S); return true; }
  SEE(ReturnStmt) SEE(BreakStmt) SEE(ContinueStmt) SEE(GotoStmt) SEE(WhileStmt) SEE(DoStmt) SEE(ForStmt) SEE(CXXForRangeStmt) SEE(SwitchStmt) SEE(CXXTryStmt)
#undef SEE
  bool VisitDeclStmt(DeclStmt *S) {
    bool here = u.written.count(S);
    for (auto *D : S->decls()) if (auto *V = dyn_cast<VarDecl>(D)) {
      u.tally["local variables"]++;
      if (!u.declared.count(V)) where("variable", S);
      here = true;
    }
    if (!here) see(S);
    return true;
  }
};
} // namespace

void Unit::check(const FunctionDecl *F, const std::string &body) {
  Walk w(*this, body);
  w.F = F;
  tally["functions"]++;
  if (auto *K = dyn_cast<CXXConstructorDecl>(F)) for (auto *I : K->inits()) if (I->getInit()) w.TraverseStmt(I->getInit());
  if (F->getBody()) w.TraverseStmt(F->getBody());
}
