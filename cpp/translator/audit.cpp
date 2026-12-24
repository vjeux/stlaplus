// `--audit`: does every assignment and every statement of a function come out in Blood? This walks the syntax tree on its
// own, without the code that translates it, and looks for each assignment's mark in the text that came out.
#include "emit.h"
#include "clang/AST/RecursiveASTVisitor.h"
#include "clang/Analysis/CFG.h"
#include <cmath>
#include <iostream>
#include <unordered_set>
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
  bool TraverseType(QualType, bool = true) { return true; }
  /// `auto [a, b] = f();`: names for parts of an object, or for what `get<0>` gives.
  bool TraverseBindingDecl(BindingDecl *D) { u.tally["names of structured bindings"]++; auto *V = D->getHoldingVar(); return V && V->getInit() ? TraverseStmt(V->getInit()) : true; }
  bool TraverseCXXTypeidExpr(CXXTypeidExpr *) { return true; }
  /// `f<true>(x)`: the argument is part of the name of the function.
  bool TraverseTemplateArgumentLoc(const TemplateArgumentLoc &) { u.tally["arguments of templates"]++; return true; }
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
  bool TraverseGCCAsmStmt(GCCAsmStmt *) { u.tally["inline assembly, left out"]++; return true; }
  /// A static variable whose first value Clang computes is a piece of memory with this value.
  bool TraverseVarDecl(VarDecl *V) {
    if (V->isStaticLocal() && V->getInit() && V->evaluateValue()) { came("static variables with a value that Clang computes", V->getInit()); return true; }
    return Base::TraverseVarDecl(V);
  }
  /// `p->~T()` for a number: only `p` counts, when it does something.
  bool TraverseCXXPseudoDestructorExpr(CXXPseudoDestructorExpr *E) { return E->getBase()->HasSideEffects(u.C) ? TraverseStmt(E->getBase()) : true; }
  bool TraverseIfStmt(IfStmt *S) {
    see(S);
    known(S->getCond());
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
      if (!E->isValueDependent() && !E->isGLValue() && E->getType()->isIntegralOrEnumerationType() && E->EvaluateAsInt(R, u.C, Expr::SE_NoSideEffects)) {
        came("numbers", E);
        if (number(E, R.Val.getInt())) return true;
        // It is written out: its parts have to be there.
        if (E->child_begin() == E->child_end()) { where("number", E); return true; }
        u.tally["numbers of which the parts are there"]++;
        return Base::TraverseStmt(S);
      }
      if (auto *D = dyn_cast<CastExpr>(E); D && D->getCastKind() == CK_IntegralToFloating && D->getSubExpr()->EvaluateAsInt(R, u.C, Expr::SE_NoSideEffects)) {
        came("conversions", E);
        came("numbers", D->getSubExpr());
        auto x = R.Val.getInt();
        if (words.empty()) read();
        if (words.count(std::to_string(x.extOrTrunc(64).getZExtValue()))) { u.tally["floating-point numbers"]++; return true; }      // converted when it runs
        floating(E, x.isSigned() ? double(x.getSExtValue()) : double(x.getZExtValue()));
        return true;
      }
      if (auto *D = dyn_cast<FloatingLiteral>(E)) floating(E, D->getValueAsApproximateDouble());
      // `(void)0`: nothing is there to arrive.
      if (auto *D = dyn_cast<CastExpr>(E); D && D->getCastKind() == CK_ToVoid && D->getSubExpr()->IgnoreParens()->EvaluateAsRValue(R, u.C) && !R.HasSideEffects) { u.tally["numbers that are thrown away"]++; return true; }
      if (auto *D = dyn_cast<CXXDefaultArgExpr>(E)) { came("default arguments", E); return TraverseStmt(D->getExpr()); }
      if (auto *D = dyn_cast<CXXDefaultInitExpr>(E)) { came("default initializers", E); return TraverseStmt(D->getExpr()); }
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
    if (!F) return false;      // the initial value of a global variable
    if (!graph) {
      CFG::BuildOptions o;
      o.setAllAlwaysAdd();
      o.AddInitializers = true;      // those of a constructor, which are not in its body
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
    if (isa<Expr>(S) && never(S)) { u.tally[std::string("never reached, says Clang: ") + what + "\t" + S->getStmtClassName() + "\t" + S->getBeginLoc().printToString(u.SM) + "\t" + u.context]++; return; }
    u.tally["LOST " + std::string(what) + "\t" + S->getStmtClassName() + "\t" + S->getBeginLoc().printToString(u.SM) + "\t" + u.context]++;
  }
  void assigned(const char *what, const Expr *E) {
    u.tally[what]++;
    auto it = u.marks.find(E);
    std::string m = std::string(1, ir::OPEN) + "#" + (it == u.marks.end() ? "?" : std::to_string(it->second)) + ir::CLOSE;
    if (body.find(m) != std::string::npos || u.written.count(E)) return;
    where(what, E);
  }
  /// The numbers in the text that came out, also those that have a name there.
  std::unordered_set<std::string> words;
  llvm::DenseSet<const Expr *> distance;      // numbers that are in the text in another form
  void read() {
    for (size_t i = 0; i < body.size();) {
      unsigned char c = body[i];
      if (c == ir::OPEN) {
        // A constant with a name counts as its value.
        if (body[i + 1] == 'N' || body[i + 1] == 'A') { std::string v = u.U.consts[atoi(body.c_str() + i + 2)].value; if (v[0] == '-') v.erase(0, 1); words.insert(v); }
        while (i < body.size() && body[i] != ir::SEP && body[i] != ir::CLOSE) i++;
        continue;
      }
      if (c == '\'' && i + 2 < body.size()) {
        size_t e = i + (body[i + 1] == '\\' ? 3 : 2);
        if (e < body.size() && body[e] == '\'') {
          char k = body[e - 1];
          if (e == i + 3) k = k == 'n' ? '\n' : k == 't' ? '\t' : k == 'r' ? '\r' : k;
          words.insert(std::to_string(int(k)));
          i = e + 1;
          continue;
        }
      }
      if (!isalnum(c) && c != '_') { i++; continue; }
      size_t s = i;
      bool digit = isdigit(c);
      while (i < body.size() && (digit ? isdigit((unsigned char)body[i]) : isalnum((unsigned char)body[i]) || body[i] == '_')) i++;
      if (digit && i + 1 < body.size() && (body[i] == '.' || body[i] == 'e') && isdigit((unsigned char)body[i + 1])) {
        char *e;
        double d = strtod(body.c_str() + s, &e);
        words.insert("f" + std::to_string(llvm::bit_cast<uint64_t>(d)));
        words.insert("s" + std::to_string(llvm::bit_cast<uint32_t>(strtof(body.c_str() + s, nullptr))));
        i = e - body.c_str();
      }
      words.insert(body.substr(s, i - s));
      if (digit) while (i < body.size() && isalnum((unsigned char)body[i])) i++;      // the type after a number
    }
  }
  /// `while (true)` is `loop`, and an `if` whose condition Clang knows is only what it comes to.
  void known(const Expr *E) {
    bool v;
    if (E && constant(E, v)) { u.tally["conditions that Clang knows"]++; distance.insert(E); u.see(E); }
  }
  bool TraverseWhileStmt(WhileStmt *S) { known(S->getCond()); return Base::TraverseWhileStmt(S); }
  bool TraverseDoStmt(DoStmt *S) { known(S->getCond()); return Base::TraverseDoStmt(S); }
  bool TraverseForStmt(ForStmt *S) { known(S->getCond()); return Base::TraverseForStmt(S); }
  static bool named(const Stmt *S) {
    if (isa<DeclRefExpr>(S) || isa<MemberExpr>(S)) return true;
    if (isa<UnaryExprOrTypeTraitExpr>(S)) return false;
    for (auto *K : S->children()) if (K && named(K)) return true;
    return false;
  }
  /// `a[3]` and `p + 3`: the text has the distance in bytes, which may be part of a longer one.
  void index(const Expr *E, QualType T) {
    Expr::EvalResult R;
    if (!E->EvaluateAsInt(R, u.C, Expr::SE_NoSideEffects)) return;
    if (words.empty()) read();
    int64_t k = R.Val.getInt().getExtValue();
    int64_t n = k * int64_t(T->isVoidType() || T->isFunctionType() ? 1 : u.C.getTypeSizeInChars(T).getQuantity());
    u.tally["numbers as a distance"]++;
    distance.insert(E);
    auto is = [&](int64_t x) { return words.count(std::to_string(uint64_t(x))) || words.count(std::to_string(x < 0 ? 0 - uint64_t(x) : uint64_t(x))); };
    // The size of a class has a name in the text.
    if (n == 0 || is(n) || (T->getAsRecordDecl() && (k == 1 || k == -1 || is(k))) || (is(k) && is(n / k))) return;
    where("distance", E);
  }
  bool TraverseArraySubscriptExpr(ArraySubscriptExpr *E) { index(E->getIdx(), E->getType()); return Base::TraverseArraySubscriptExpr(E); }
  bool TraverseCompoundAssignOperator(CompoundAssignOperator *E) {
    if (auto T = E->getLHS()->getType()->getPointeeType(); !T.isNull()) index(E->getRHS(), T);
    return Base::TraverseCompoundAssignOperator(E);
  }
  bool TraverseBinaryOperator(BinaryOperator *E) {
    if (E->isAdditiveOp()) {
      if (auto T = E->getLHS()->getType()->getPointeeType(); !T.isNull() && !E->getRHS()->getType()->isPointerType()) index(E->getRHS(), T);
      if (auto T = E->getRHS()->getType()->getPointeeType(); !T.isNull() && !E->getLHS()->getType()->isPointerType()) index(E->getLHS(), T);
    }
    return Base::TraverseBinaryOperator(E);
  }
  /// A number that Clang computes has to stand in the text, as a number or as a name with this value.
  bool number(const Expr *E, const llvm::APSInt &v) {
    if (distance.count(E)) return true;
    if (words.empty()) read();
    u.tally[named(E) ? "numbers with a name" : "numbers"]++;
    std::string t = u.bty(E->getType());
    uint64_t n = v.extOrTrunc(64).getZExtValue();
    if (words.count(std::to_string(n)) || (t == "bool" && words.count(n ? "true" : "false"))) return true;
    if (!v.isSigned() || int64_t(n) >= 0) return false;
    return words.count(std::to_string(0 - n)) || words.count(std::to_string(uint32_t(n))) || (t == "i64" && words.count("I64_MIN")) || (t == "i32" && words.count("I32_MIN"));
  }
  void floating(const Expr *E, double d) {
    if (words.empty()) read();
    u.tally["floating-point numbers"]++;
    d = std::fabs(d);
    if (std::isinf(d) ? words.count("INFINITY") : std::isnan(d) ? words.count("NAN") : words.count("f" + std::to_string(llvm::bit_cast<uint64_t>(d))) || (E->getType()->isSpecificBuiltinType(BuiltinType::Float) && words.count("s" + std::to_string(llvm::bit_cast<uint32_t>(float(d)))))) return;
    where("floating-point number", E);
  }
  /// The labels of a `switch`.
  bool TraverseCaseStmt(CaseStmt *S) {
    for (auto *L : {S->getLHS(), S->getRHS()}) {
      Expr::EvalResult R;
      if (!L) continue;
      u.tally["labels of `case`"]++;
      if (!L->EvaluateAsInt(R, u.C)) { where("label", S); continue; }
      if (words.empty()) read();
      uint64_t n = R.Val.getInt().extOrTrunc(64).getZExtValue();
      if (words.count(std::to_string(n)) || words.count(std::to_string(0 - n)) || words.count(n ? "true" : "false")) continue;
      const Stmt *N = S->getSubStmt();
      while (auto *K = dyn_cast<CaseStmt>(N)) N = K->getSubStmt();
      if (isa<DefaultStmt>(N)) u.tally["labels of `case` beside a `default`"]++; else where("label", S);
    }
    return TraverseStmt(S->getSubStmt());
  }
  /// Every expression that is evaluated: did the translation come to it? This starts at the tree that Clang has made of
  /// the source, before anything of the translator has looked at it.
  void came(const char *what, const Expr *E) {
    u.tally[std::string("tree: ") + what]++;
    const Expr *P = E->IgnoreParens();
    if (!u.seen.count(E) && !u.seen.count(P)) where((std::string("tree: ") + what).c_str(), E);
  }
  bool VisitExpr(Expr *E) {
    if (auto *K = dyn_cast<ImplicitCastExpr>(E)) {
      switch (K->getCastKind()) {
        case CK_LValueToRValue: came("reads", E); break;
        case CK_NoOp: case CK_FunctionToPointerDecay: case CK_BuiltinFnToFnPtr: case CK_ArrayToPointerDecay: break;
        default: came("implicit conversions", E);
      }
    }
    else if (isa<ExplicitCastExpr>(E)) came("conversions", E);
    else if (isa<CallExpr>(E)) came("calls", E);
    else if (isa<CXXConstructExpr>(E)) came("constructors", E);
    else if (isa<CXXThrowExpr>(E)) came("throws", E);
    else if (isa<CXXNewExpr>(E) || isa<CXXDeleteExpr>(E)) came("new and delete", E);
    else if (isa<FloatingLiteral>(E) || isa<StringLiteral>(E) || isa<CXXNullPtrLiteralExpr>(E) || isa<IntegerLiteral>(E) || isa<CharacterLiteral>(E) || isa<CXXBoolLiteralExpr>(E)) came("other constants", E);
    else if (isa<CXXBindTemporaryExpr>(E)) came("temporaries with a destructor", E);
    else if (isa<BinaryOperator>(E) || isa<UnaryOperator>(E) || isa<AbstractConditionalOperator>(E)) came("operators", E);
    else if (isa<ArraySubscriptExpr>(E) || (isa<MemberExpr>(E) && isa<FieldDecl>(cast<MemberExpr>(E)->getMemberDecl()))) came("members and elements", E);
    else if (isa<LambdaExpr>(E)) came("lambdas", E);
    return true;
  }
  bool VisitCXXCatchStmt(CXXCatchStmt *S) { u.tally["tree: handlers"]++; if (!u.written.count(S)) where("tree: handlers", S); return true; }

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

void Unit::drop(const Stmt *S) {
  if (!audit || !S) return;
  if (auto *E = dyn_cast<Expr>(S)) tally[E->HasSideEffects(C) ? "LOST left out with an effect" : "left out: an object that a method does not look at, or parts of one"]++;
  seen.insert(S);
  for (auto *K : S->children()) if (K) { seen.insert(K); for (auto *L : K->children()) drop(L); }
}

bool Unit::lose(const Stmt *S, const char *kind) {
  if (!S || loses.empty()) return false;
  if (S == forgotten) return true;
  const std::string k = loses;
  auto is = [&](const char *a) { return k == a; };
  auto *K = dyn_cast<ImplicitCastExpr>(S);
  bool hit = std::string(kind) == "handler"   ? is("handler")
           : std::string(kind) == "statement" ? (is("if") && isa<IfStmt>(S)) || (is("return") && isa<ReturnStmt>(S)) || (is("variable") && isa<DeclStmt>(S))
           : std::string(kind) == "effect"    ? (is("call") && isa<CallExpr>(S)) || (is("throw") && isa<CXXThrowExpr>(S)) || (is("assignment") && isa<BinaryOperator>(S) && cast<BinaryOperator>(S)->isAssignmentOp()) || (is("delete") && isa<CXXDeleteExpr>(S))
                                              : (is("constant") && (isa<IntegerLiteral>(S) || isa<FloatingLiteral>(S))) || (is("conversion") && K && K->getCastKind() != CK_LValueToRValue && K->getCastKind() != CK_NoOp && K->getCastKind() != CK_FunctionToPointerDecay && K->getCastKind() != CK_ArrayToPointerDecay && K->getCastKind() != CK_BuiltinFnToFnPtr && K->getCastKind() != CK_NullToPointer && K->getCastKind() != CK_ToVoid) || (is("default") && isa<CXXDefaultArgExpr>(S)) || (is("operator") && isa<BinaryOperator>(S) && !cast<BinaryOperator>(S)->isAssignmentOp());
  if (std::string(kind) == "object") hit = is("object") && (isa<CXXConstructExpr>(S) || isa<InitListExpr>(S) || isa<CallExpr>(S));
  if (std::string(kind) == "place") hit = is("place") && (isa<MemberExpr>(S) || isa<ArraySubscriptExpr>(S) || isa<UnaryOperator>(S));
  if (!hit || --loseAt != 0) return false;
  forgotten = S;
  tally["forgotten on purpose\t" + std::string(S->getStmtClassName()) + "\t" + S->getBeginLoc().printToString(SM) + "\t" + context]++;
  return true;
}

void Unit::check(const FunctionDecl *F, const std::string &body) {
  Walk w(*this, body);
  w.F = F;
  tally["functions"]++;
  if (auto *K = dyn_cast<CXXConstructorDecl>(F)) for (auto *I : K->inits()) if (I->getInit()) w.TraverseStmt(I->getInit());
  if (F->getBody()) w.TraverseStmt(F->getBody());
}

void Unit::check(const VarDecl *V, const std::string &body) {
  Walk w(*this, body);
  tally["initial values of global variables that the program computes"]++;
  if (V->getInit()) w.TraverseStmt(const_cast<Expr *>(V->getInit()));
}
