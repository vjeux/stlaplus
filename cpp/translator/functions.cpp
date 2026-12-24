// Whole functions: parameters, constructors, destructors, initializers of global variables.
#include "emit.h"
#include "uses.h"
#include "clang/AST/Attr.h"

using namespace clang;

void Body::params() {
  bool method = hasThis(F);
  QualType RT = F->getReturnType();
  if (!value) {
    if (!isa<CXXConstructorDecl>(F) && !isa<CXXDestructorDecl>(F) && !RT->isReferenceType() && u.isMem(RT)) f.params.push_back({"ret", "u64"});
    if (method) f.params.push_back({"this", "u64"});
  } else if (method && !ctor && u.repr(cast<CXXMethodDecl>(F)->getParent()).kind) f.params.push_back({pure.mutThis ? "mut this" : "this", u.bty(C.getCanonicalTagType(cast<CXXMethodDecl>(F)->getParent()))});
  unsigned i = 0;
  std::set<std::string> names;
  for (auto *P : F->parameters()) {
    QualType T = P->getType();
    std::string n = P->getIdentifier() ? local(P->getNameAsString()) : "a" + std::to_string(i);
    while (!names.insert(n).second) n += "_";
    i++;
    Local &L = locals[P];
    L.name = n;
    if (T->isReferenceType() && !value) { f.params.push_back({n, "u64"}); L.k = Local::Ref; if (assigned.count(P)) assigned.erase(P); continue; }
    if (value) T = T.getNonReferenceType();
    if (u.isMem(T)) { f.params.push_back({n, "u64"}); L.k = Local::Addr; continue; }
    std::string t = u.bty(T);
    if (taken.count(P)) {
      std::string given = n + "0";
      while (used.count(given) || !names.insert(given).second) given += "_";
      f.params.push_back({given, t});
      L.k = Local::Addr;
      std::string a = slot(u.size(T), u.alignOf(T));
      line("let " + n + " = " + a);
      Full x;
      begin(x);
      LV l;
      l.a = atom(n, "u64");
      store(l, atom(given, t), T);
      end(x);
      for (auto &p : x.top.pre) line(p);
      continue;
    }
    f.params.push_back({n, t});
    L.k = Local::Reg;
    if (assigned.count(P)) line("let " + n + ": " + t + " = " + n);
  }
  if (F->isVariadic()) f.params.push_back({"va", "u64"});
  if (RT->isReferenceType()) f.ret = pure.self ? "" : "u64"; else if (!u.isMem(RT)) f.ret = u.bty(RT);
}

void Body::setVptrs(const CXXRecordDecl *R) {
  if (!R->isDynamicClass()) return;
  u.vtable(R);
  int k = u.rec(R);
  std::map<uint64_t, uint64_t> at;
  for (auto &p : u.U.recs[k].points) at[p.first.second] = p.second;
  writes();
  for (auto &p : at) line(memory("set_u64", {plus("this", p.first), mark('T', std::to_string(k) + ";" + std::to_string(p.second))}));
}

void Body::constructorInits(const CXXConstructorDecl *D) {
  auto *R = D->getParent();
  auto &L = C.getASTRecordLayout(R);
  QualType RT = C.getCanonicalTagType(R);
  bool vptrs = false;
  auto print = [&](Full &x) {
    if (x.scope) { line("{"); ind++; }
    for (auto &p : x.top.pre) line(p);
    if (x.scope) { ind--; line("}"); }
    for (auto &a : x.after) line(a);
  };
  auto undo = [&](QualType T, const std::string &a) { if (u.destructible(T)) lines.push_back(mark('E', "", {std::string(4 * ind, ' ') + "errdefer " + destroy(T, a)})); };
  for (auto *I : D->inits()) {
    uint64_t m = cur;
    comments(I->isWritten() ? I->getSourceLocation() : SourceLocation());
    Full x;
    begin(x);
    if (I->isDelegatingInitializer()) {
      if (value) u.fail(D->getLocation(), "delegating constructor without memory");
      init(I->getInit(), RT, atom("this", "u64"));
      end(x);
      print(x);
      cur = m;
      undo(RT, "this");
      return;
    }
    if (I->isBaseInitializer()) {
      auto *B = QualType(I->getBaseClass(), 0)->getAsCXXRecordDecl()->getDefinition();
      auto *K = dyn_cast<CXXConstructExpr>(I->getInit()->IgnoreImplicit());
      bool trivial = K && K->getConstructor()->isTrivial();
      if (B->isEmpty() && (value || trivial)) {
        // There is nothing to build. What the initializer does besides that still happens.
        if (trivial) { for (auto *A : K->arguments()) if (A->HasSideEffects(C)) effect(A); }
        else if (I->getInit()->HasSideEffects(C) && !(K && u.pure(K->getConstructor()).pure)) u.fail(I->getSourceLocation(), "initializer of an empty base class");
        u.drop(I->getInit());
        end(x);
        print(x);
        cur = m;
        continue;
      }
      std::string a = "this";
      if (uint64_t o = L.getBaseClassOffset(B).getQuantity()) {
        unsigned i = 0;
        for (auto &X : R->bases()) { if (X.getType()->getAsCXXRecordDecl()->getDefinition() == B) break; i++; }
        (void)o;
        a += " + " + mark('O', std::to_string(u.rec(R)) + ";b" + std::to_string(i));
      }
      init(I->getInit(), C.getCanonicalTagType(B), atom(a, "u64"));
      end(x);
      print(x);
      cur = m;
      undo(C.getCanonicalTagType(B), a);
      continue;
    }
    if (!vptrs) { vptrs = true; end(x); if (!value) setVptrs(R); begin(x); }
    if (I->isIndirectMemberInitializer()) {
      Val a = atom("this", "u64");
      const FieldDecl *FD = nullptr;
      for (auto *X : I->getIndirectMember()->chain()) { FD = cast<FieldDecl>(X); a = add(a, fieldOffset(FD)); }
      if (FD->isBitField()) { LV l; l.k = LV::Bits; l.bit = FD; l.a = a; Val v = rv(I->getInit()); store(l, v, FD->getType()); }
      else init(I->getInit(), FD->getType(), a);
      end(x);
      print(x);
      cur = m;
      continue;
    }
    auto *FD = I->getMember();
    if (value) {
      Val v = I->getInit()->isGLValue() ? load(lv(I->getInit()), FD->getType()) : rv(I->getInit());
      ClassRepr r = u.repr(R);
      hoist((r.kind == 2 ? "this." + u.ident(FD->getNameAsString()) : std::string("this")) + " = " + v.s, v.fx);
    } else {
      Val a = add(atom("this", "u64"), fieldOffset(FD));
      if (FD->isBitField()) { LV l; l.k = LV::Bits; l.bit = FD; l.a = a; Val v = rv(I->getInit()); store(l, v, FD->getType()); }
      else init(I->getInit(), FD->getType(), a);
    }
    end(x);
    print(x);
    cur = m;
    if (!value && !FD->getType()->isReferenceType()) undo(FD->getType(), "this + " + fieldOffset(FD).s);
  }
  if (!vptrs && !value) setVptrs(R);
}

/// The parts of the object die after the body, last one first.
void Body::destructorParts(const CXXDestructorDecl *D) {
  auto *R = D->getParent();
  auto &L = C.getASTRecordLayout(R);
  if (R->isUnion()) return;
  unsigned i = 0;
  for (auto &B : R->bases()) {
    auto *BD = B.getType()->getAsCXXRecordDecl()->getDefinition();
    std::string a = "this";
    if (L.getBaseClassOffset(BD).getQuantity()) a += " + " + mark('O', std::to_string(u.rec(R)) + ";b" + std::to_string(i));
    i++;
    if (u.destructible(B.getType())) line("defer " + destroy(B.getType(), a));
  }
  for (auto *FD : R->fields()) if (!FD->getType()->isReferenceType() && u.destructible(FD->getType()) && !(FD->isAnonymousStructOrUnion())) line("defer " + destroy(FD->getType(), "this + " + fieldOffset(FD).s));
}

/// The function behind a lambda without captures that turned into a pointer.
void Body::invoker(const CXXMethodDecl *M) {
  auto *R = M->getParent();
  F = M;
  params();
  const CXXMethodDecl *Op = R->getLambdaCallOperator();
  if (Op->getDescribedFunctionTemplate() || Op->isDependentContext()) {
    auto *T = R->getLambdaCallOperator()->getDescribedFunctionTemplate();
    void *pos = nullptr;
    Op = T ? cast_or_null<CXXMethodDecl>(T->findSpecialization(M->getTemplateSpecializationArgs()->asArray(), pos)) : Op;
    if (!Op) u.fail(M->getLocation(), "pointer to a generic lambda");
  }
  std::vector<std::string> a;
  bool mem = u.isMem(M->getReturnType()) && !M->getReturnType()->isReferenceType();
  bool p = u.pure(Op).pure;
  if (mem) a.push_back("ret");
  if (!p) a.push_back("0");
  for (auto *P : M->parameters()) a.push_back(p && P->getType()->isReferenceType() ? loadAt(atom(locals[P].name, "u64"), P->getType().getNonReferenceType()).s : locals[P].name);
  std::string c = mark('C', std::to_string(u.sym(Op)), a);
  line(f.ret.empty() ? c : "return " + c);
}

void Body::finish() {
  std::string s;
  if (usesJump) s += "    let jmp: i32 = 0\n";
  for (auto &l : lines) s += l + "\n";
  f.body = s;
  f.frame = (top + 15) / 16 * 16;
  f.value = value;
}

void Body::run(GlobalDecl GD) {
  F = cast<FunctionDecl>(GD.getDecl());
  auto *M = dyn_cast<CXXMethodDecl>(F);
  if (M && M->isLambdaStaticInvoker()) { invoker(M); finish(); return; }
  if (isa<CXXDestructorDecl>(F) && GD.getDtorType() == Dtor_Deleting) {
    // `delete` through a pointer to a base.
    auto *D = cast<CXXDestructorDecl>(F);
    f.params.push_back({"this", "u64"});
    line(mark('C', std::to_string(u.sym(GlobalDecl(D, Dtor_Complete))), {"this"}));
    auto *O = D->getOperatorDelete();
    if (O && !O->isReplaceableGlobalAllocationFunction() && !O->getBuiltinID()) {
      std::vector<std::string> v = {"this"};
      if (O->getNumParams() > 1) v.push_back(mark('Z', std::to_string(u.rec(D->getParent()))));
      line(mark('C', std::to_string(u.sym(O)), v));
    } else line(mark('R', "c.free", {"this"}));
    finish();
    return;
  }
  pure = u.pure(F);
  value = pure.pure;
  ctor = isa<CXXConstructorDecl>(F);
  Uses us(u);
  us.function(F);
  taken = us.taken;
  assigned = us.assigned;
  Uses all(u);
  all.all = true;
  all.function(F);
  named = all.taken;
  const Stmt *B = F->getBody();
  if (B) targets(B, nullptr, nullptr);
  if (M && M->getParent()->isLambda() && F->getOverloadedOperator() == OO_Call) {
    llvm::DenseMap<const ValueDecl *, FieldDecl *> caps;
    M->getParent()->getCaptureFields(caps, thisCapture);
    captures = caps;
  }
  if (B && B->getBeginLoc().isValid() && !F->isImplicit()) {
    SourceLocation L = u.SM.getExpansionLoc(B->getBeginLoc());
    commentFile = u.SM.getFileID(L);
    SourceLocation S = L;
    if (ctor) for (auto *I : cast<CXXConstructorDecl>(F)->inits()) if (I->isWritten()) { S = u.SM.getExpansionLoc(I->getSourceLocation()); break; }
    cpos = u.SM.getFileOffset(S);
    haveComments = u.SM.getFileID(S) == commentFile;
  }
  params();
  if (value && ctor) line("let this: " + u.bty(C.getCanonicalTagType(M->getParent())) + " = " + u.zero(C.getCanonicalTagType(M->getParent())));
  if (auto *K = dyn_cast<CXXConstructorDecl>(F)) constructorInits(K);
  if (auto *D = dyn_cast<CXXDestructorDecl>(F)) {
    setVptrs(D->getParent());
    destructorParts(D);
  }
  if (auto *T = dyn_cast_or_null<CXXTryStmt>(B)) u.fail(T->getBeginLoc(), "function that is one try block");
  bool open = true;
  if (B) {
    ind--;
    scoped(B);
    ind++;
    open = completes(B);
    if (!f.ret.empty() && !value && F->isMain() && open) line("return 0");
    else if (!f.ret.empty() && !ends(B)) line("return " + u.zero(F->getReturnType()->isReferenceType() ? C.VoidPtrTy : F->getReturnType()));
  }
  if (value && ctor) { f.ret = u.bty(C.getCanonicalTagType(M->getParent())); if (open) line("this"); }
  if (value && top) u.fail(F->getLocation(), "function without memory needs memory");
  finish();
}

void Body::globalInit(const VarDecl *V) {
  QualType T = V->getType();
  std::string a = mark('G', std::to_string(u.symVar(V)));
  Uses us(u);
  if (V->getInit()) us.expr(V->getInit(), T->isReferenceType());
  taken = us.taken;
  Full x;
  begin(x);
  if (const Expr *I = V->getAnyInitializer()) init(I, T, atom(a, "u64"));
  end(x);
  if (x.scope) { line("{"); ind++; }
  for (auto &p : x.top.pre) line(p);
  if (x.scope) { ind--; line("}"); }
  for (auto &p : x.after) (void)p;
  if (u.destructible(T) && !T->isReferenceType() && !T->isArrayType()) line(mark('R', "rt.atexit", {mark('F', std::to_string(u.sym(GlobalDecl(T->getAsCXXRecordDecl()->getDestructor(), Dtor_Complete)))), a}));
  finish();
}
