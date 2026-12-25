// Types, names, classes and global variables of one C++ file.
#include "clang/AST/RecursiveASTVisitor.h"
#include "emit.h"
#include "llvm/Support/FileSystem.h"
#include "uses.h"
#include "clang/AST/Attr.h"
#include "clang/Basic/Builtins.h"
#include "llvm/Support/raw_ostream.h"
#include <cstdlib>
#include <iostream>

using namespace clang;

void Unit::fail(SourceLocation L, const std::string &why) {
  std::cerr << (L.isValid() ? SM.getExpansionLoc(L).printToString(SM) : std::string("?")) << ": " << why << "\n  in " << context << std::endl;
  std::_Exit(3);
}

// ---------------------------------------------------------------- types

static bool isPair(const CXXRecordDecl *D) { return D->getIdentifier() && D->getName() == "pair" && D->isInStdNamespace(); }

bool Unit::plain(const CXXRecordDecl *D) {
  D = D->getDefinition();
  if (!D || D->isDependentContext()) return false;
  if (D->isTriviallyCopyable()) return D->hasTrivialDestructor();
  if (D->isUnion() || D->isDynamicClass() || !D->hasTrivialDestructor() || D->hasNonTrivialCopyConstructor() || D->hasNonTrivialMoveConstructor()) return false;
  for (auto *M : D->methods()) if ((M->isCopyAssignmentOperator() || M->isMoveAssignmentOperator()) && !M->isDeleted() && !M->isTrivial() && M->isUserProvided() && !isPair(D)) return false;
  auto part = [&](QualType T) {
    T = C.getBaseElementType(T);
    if (T.isVolatileQualified()) return false;
    auto *R = T->getAsCXXRecordDecl();
    return !R || plain(R);
  };
  for (auto &B : D->bases()) if (!part(B.getType())) return false;
  for (auto *F : D->fields()) if (!part(F->getType())) return false;
  return true;
}

bool Unit::plainAssign(const CXXMethodDecl *M) {
  if (!M || (!M->isCopyAssignmentOperator() && !M->isMoveAssignmentOperator())) return false;
  return M->isTrivial() || ((M->isDefaulted() || isPair(M->getParent())) && plain(M->getParent()));
}

ClassRepr Unit::repr(const RecordDecl *R) {
  static ClassRepr memory;
  R = R->getDefinition() ? R->getDefinition() : R;
  static llvm::DenseMap<const RecordDecl *, ClassRepr> known;
  auto it = known.find(R);
  if (it != known.end()) return it->second;
  ClassRepr r;
  auto decide = [&]() -> ClassRepr {
    ClassRepr no, y;
    if (!R->isCompleteDefinition() || R->isUnion() || R->isLambda()) return no;
    if (auto *D = dyn_cast<CXXRecordDecl>(R)) {
      if (D->isDependentContext() || D->isDynamicClass() || !plain(D)) return no;
      for (auto &B : D->bases()) if (!B.getType()->getAsCXXRecordDecl()->isEmpty()) return no;
    }
    int n = 0;
    for (auto *F : R->fields()) {
      if (F->isBitField() || F->isUnnamedBitField() || F->isAnonymousStructOrUnion() || F->getType().isVolatileQualified()) return no;
      QualType T = F->getType().getCanonicalType();
      if (T->isArrayType() || T->isAnyComplexType() || T->isMemberFunctionPointerType() || T->isAtomicType()) return no;
      if (auto *S = T->getAsRecordDecl()) { if (repr(S).kind == 0) return no; }
      else if (T->isBuiltinType() && (T->isSpecificBuiltinType(BuiltinType::Int128) || T->isSpecificBuiltinType(BuiltinType::UInt128) || T->isSpecificBuiltinType(BuiltinType::LongDouble))) return no;
      n++;
      y.field = F;
    }
    if (n == 0 || n > 4) return no;
    y.kind = 2;
    if (n == 1) {
      QualType T = y.field->getType();
      if (auto *S = T->getAsRecordDecl()) {
        if (repr(S).kind == 1) { y.kind = 1; y.leaf = repr(S).leaf; }
      } else { y.kind = 1; y.leaf = T; }
    }
    if (y.kind == 2) y.field = nullptr;
    return y;
  };
  r = decide();
  (void)memory;
  return known[R] = r;
}

bool Unit::isMem(QualType T) {
  T = T.getCanonicalType();
  if (T->isArrayType()) return true;
  if (auto *R = T->getAsRecordDecl()) return repr(R).kind == 0;
  return false;
}

std::string Unit::scalarName(QualType T) {
  T = T.getCanonicalType().getUnqualifiedType();
  if (auto *A = T->getAs<AtomicType>()) return scalarName(A->getValueType());
  if (auto *E = T->getAs<EnumType>()) return scalarName(E->getDecl()->getDefinitionOrSelf()->getIntegerType());
  if (T->isPointerType() || T->isReferenceType() || T->isNullPtrType() || T->isMemberFunctionPointerType()) return "u64";
  if (T->isMemberPointerType()) return "i64";
  if (auto *B = T->getAs<BuiltinType>()) switch (B->getKind()) {
    case BuiltinType::Bool: return "bool";
    case BuiltinType::Char_S: case BuiltinType::SChar: return "i8";
    case BuiltinType::Char_U: case BuiltinType::UChar: case BuiltinType::Char8: return "u8";
    case BuiltinType::Short: return "i16";
    case BuiltinType::UShort: case BuiltinType::Char16: return "u16";
    case BuiltinType::Int: case BuiltinType::WChar_S: return "i32";
    case BuiltinType::UInt: case BuiltinType::Char32: return "u32";
    case BuiltinType::Long: case BuiltinType::LongLong: return "i64";
    case BuiltinType::ULong: case BuiltinType::ULongLong: return "u64";
    case BuiltinType::Float: return "f32";
    case BuiltinType::Double: return "f64";
    default: break;
  }
  fail(SourceLocation(), "type " + T.getAsString());
}

std::string Unit::bty(QualType T) {
  T = T.getCanonicalType();
  if (T->isVoidType()) return "";
  if (auto *R = T->getAsRecordDecl()) {
    ClassRepr r = repr(R);
    if (r.kind == 1) return scalarName(r.leaf);
    if (r.kind == 2) return anyClass(R);
    return "u64";
  }
  if (T->isArrayType() || T->isFunctionType()) return "u64";
  return scalarName(T);
}

std::string Unit::zero(QualType T) {
  T = T.getCanonicalType();
  if (auto *R = T->getAsRecordDecl()) {
    ClassRepr r = repr(R);
    if (r.kind == 1) return zero(r.leaf);
    std::string s = anyClass(R) + " { ";
    bool first = true;
    for (auto *F : R->getDefinition()->fields()) { s += (first ? "" : ", ") + ident(F->getNameAsString()) + ": " + zero(F->getType()); first = false; }
    return s + " }";
  }
  std::string t = scalarName(T);
  return t == "bool" ? "false" : t[0] == 'f' ? "0.0" : "0";
}

bool Unit::destructible(QualType T) {
  T = C.getBaseElementType(T);
  auto *R = T->getAsCXXRecordDecl();
  return R && R->hasDefinition() && !R->hasTrivialDestructor();
}

// ---------------------------------------------------------------- names

static const std::set<std::string> &keywords() {
  static const std::set<std::string> k = {
    "namespace", "priv", "fn", "struct", "enum", "const", "test", "requires", "ensures", "view", "mut", "move", "let", "if", "else", "match", "loop", "for", "recur",
    "continue", "while", "return", "break", "region", "self", "true", "false", "assert", "fail", "try", "provide", "scope", "fork", "all", "race", "quote", "race_ok",
    "with_timeout", "dyn", "buf", "simd", "is", "as", "in", "where", "from", "needs", "fails", "catch", "extern", "service", "layer", "bundle", "default", "trait",
    "impl", "type", "linear", "defer", "copy", "clone", "errdefer", "shareable", "pub", "prop", "main", "Self", "this", "mem", "sp", "fp", "ret", "jmp", "std", "dbg",
    "bool", "u8", "u16", "u32", "u64", "i8", "i16", "i32", "i64", "f32", "f64", "str", "c", "rt", "Vec", "Option", "Map", "Set", "Box", "Result", "Ordering", "Mem", "Ex",
    "Some", "None", "Ok", "Err", "Copy", "Eq", "Ord", "Hash", "Show", "Shared", "Mutex", "Atomic", "Channel", "Sink", "NotFound", "Storable", "Discard", "abi"};
  return k;
}

std::string Unit::ident(const std::string &s) {
  std::string r;
  for (char ch : s) r += isalnum((unsigned char)ch) || ch == '_' ? ch : '_';
  if (r.empty()) return "u_";
  if (r == "_") return "u_";
  if (isdigit((unsigned char)r[0])) r = "n" + r;
  return keywords().count(r) ? r + "_" : r;
}

/// Makes a name out of a type as C++ prints it.
static std::string squeeze(const std::string &in) {
  std::string s;
  for (size_t i = 0; i < in.size(); i++) {
    for (const char *drop : {"const ", " const", "(anonymous namespace)::", "struct ", "class ", "enum ", "union "}) {
      size_t n = strlen(drop);
      if (in.compare(i, n, drop) == 0 && (i == 0 || !isalnum((unsigned char)in[i - 1]) || drop[0] == ' ')) { i += n; if (i >= in.size()) return s; }
    }
    s += in[i];
  }
  return s;
}
static std::string flat(const std::string &in) {
  std::string s = squeeze(in), r;
  int depth = 0;
  size_t word = 0;          // where the last component of a qualified name starts in `r`
  for (size_t i = 0; i < s.size(); i++) {
    char ch = s[i];
    if (ch == ':' && i + 1 < s.size() && s[i + 1] == ':') {
      i++;
      if (depth) r.resize(word); else { r += '.'; word = r.size(); }
    } else if (isalnum((unsigned char)ch) || ch == '_') r += ch;
    else if (ch == '*') { r += "_p"; }
    else if (ch == '&') { r += "_r"; }
    else if (ch == '-') { r += "neg"; }
    else {
      if (ch == '<') depth++;
      if (ch == '>') { depth--; continue; }
      if (ch == ' ' && i + 1 < s.size() && (s[i + 1] == '*' || s[i + 1] == '&' || s[i + 1] == '<' || s[i + 1] == '>')) continue;
      if (!r.empty() && r.back() != '_' && r.back() != '.') r += '_';
      word = r.size();
    }
  }
  while (!r.empty() && r.back() == '_') r.pop_back();
  return r;
}

static PrintingPolicy policy(ASTContext &C) {
  PrintingPolicy P(C.getLangOpts());
  P.SuppressTagKeyword = true;
  P.SuppressUnwrittenScope = true;
  P.SuppressInlineNamespace = llvm::to_underlying(PrintingPolicy::SuppressInlineNamespaceMode::All);
  P.Bool = true;
  P.TerseOutput = true;
  P.SuppressDefaultTemplateArgs = true;
  P.AnonymousTagNameStyle = llvm::to_underlying(PrintingPolicy::AnonymousTagMode::Plain);
  return P;
}

std::string Unit::idType(QualType T) { return flat(T.getNonReferenceType().getUnqualifiedType().getAsString(policy(C)) + (T->isReferenceType() ? " &" : "")); }

std::string Unit::scopeOf(const DeclContext *DC) {
  std::string s;
  while (DC && !DC->isTranslationUnit()) {
    if (auto *N = dyn_cast<NamespaceDecl>(DC)) {
      std::string n = N->getNameAsString();
      bool skip = N->isAnonymousNamespace() || N->isInline();
      for (auto &x : strip) skip |= x == n;
      if (!skip) s = (n == "std" ? "cxx" : ident(n)) + "." + s;
    } else if (auto *R = dyn_cast<RecordDecl>(DC)) return idRecord(R) + "." + s;
    else if (auto *F = dyn_cast<FunctionDecl>(DC)) return idFunction(F) + "." + s;
    DC = DC->getParent();
  }
  return s;
}

std::string Unit::idRecord(const RecordDecl *R) {
  std::string scope = scopeOf(R->getDeclContext()), n;
  auto *D = dyn_cast<CXXRecordDecl>(R);
  if (D && D->isLambda()) {
    int &k = lambdaNo[D];
    if (!k) k = lambdaNo.size();
    unsigned line = SM.getExpansionLineNumber(D->getLocation());
    n = "lambda" + std::to_string(line);
  } else if (auto *S = dyn_cast<ClassTemplateSpecializationDecl>(R)) {
    std::string t;
    llvm::raw_string_ostream os(t);
    printTemplateArgumentList(os, S->getTemplateArgs().asArray(), policy(C), S->getSpecializedTemplate()->getTemplateParameters());
    n = flat(S->getNameAsString() + os.str());
  } else if (R->getIdentifier()) n = ident(R->getNameAsString());
  else if (auto *T = R->getTypedefNameForAnonDecl()) n = ident(T->getNameAsString());
  else {
    n = "anon" + std::to_string(SM.getExpansionLineNumber(R->getLocation()));
  }
  return scope + n;
}

static const char *operatorName(OverloadedOperatorKind k, unsigned params) {
  switch (k) {
    case OO_New: return "op_new"; case OO_Delete: return "op_delete"; case OO_Array_New: return "op_new_array"; case OO_Array_Delete: return "op_delete_array";
    case OO_Plus: return "op_add"; case OO_Minus: return params == 1 ? "op_neg" : "op_sub"; case OO_Star: return params == 1 ? "op_deref" : "op_mul"; case OO_Slash: return "op_div"; case OO_Percent: return "op_rem";
    case OO_Caret: return "op_xor"; case OO_Amp: return "op_and"; case OO_Pipe: return "op_or"; case OO_Tilde: return "op_compl"; case OO_Exclaim: return "op_not"; case OO_Equal: return "op_assign";
    case OO_Less: return "op_lt"; case OO_Greater: return "op_gt"; case OO_PlusEqual: return "op_add_assign"; case OO_MinusEqual: return "op_sub_assign"; case OO_StarEqual: return "op_mul_assign";
    case OO_SlashEqual: return "op_div_assign"; case OO_PercentEqual: return "op_rem_assign"; case OO_CaretEqual: return "op_xor_assign"; case OO_AmpEqual: return "op_and_assign"; case OO_PipeEqual: return "op_or_assign";
    case OO_LessLess: return "op_shl"; case OO_GreaterGreater: return "op_shr"; case OO_LessLessEqual: return "op_shl_assign"; case OO_GreaterGreaterEqual: return "op_shr_assign";
    case OO_EqualEqual: return "op_eq"; case OO_ExclaimEqual: return "op_ne"; case OO_LessEqual: return "op_le"; case OO_GreaterEqual: return "op_ge"; case OO_Spaceship: return "op_cmp";
    case OO_AmpAmp: return "op_land"; case OO_PipePipe: return "op_lor"; case OO_PlusPlus: return params == 1 ? "op_inc" : "op_postinc"; case OO_MinusMinus: return params == 1 ? "op_dec" : "op_postdec"; case OO_Comma: return "op_comma";
    case OO_ArrowStar: return "op_arrow_star"; case OO_Arrow: return "op_arrow"; case OO_Call: return "op_call"; case OO_Subscript: return "op_index";
    default: return "op";
  }
}

std::string Unit::idFunction(const FunctionDecl *F) {
  std::string scope = scopeOf(F->getDeclContext()), n;
  unsigned params = F->getNumParams() + (hasThis(F) ? 1 : 0);
  if (isa<CXXConstructorDecl>(F)) n = "ctor";
  else if (isa<CXXDestructorDecl>(F)) n = "dtor";
  else if (auto *V = dyn_cast<CXXConversionDecl>(F)) n = "to_" + idType(V->getConversionType());
  else if (F->isOverloadedOperator()) n = operatorName(F->getOverloadedOperator(), params);
  else if (F->getIdentifier()) n = F->getNameAsString() == "main" ? "main_" : ident(F->getNameAsString());
  else if (F->getLiteralIdentifier()) n = "lit_" + ident(F->getLiteralIdentifier()->getName().str());
  else n = "f";
  if (auto *A = F->getTemplateSpecializationArgs()) if (!isa<CXXConstructorDecl>(F)) {
    std::string t;
    llvm::raw_string_ostream os(t);
    printTemplateArgumentList(os, A->asArray(), policy(C), F->getPrimaryTemplate() ? F->getPrimaryTemplate()->getTemplateParameters() : nullptr);
    std::string a = flat("x" + os.str());
    n += a.substr(1);
  }
  return scope + n;
}

/// What Clang itself calls a type: the name in its `type_info`. All files have to give the same type the same key, and printed names do
/// not do that: where a file says `template class X<y>;`, Clang prints the argument as it stands there, without its namespace.
/// A type that belongs to one file has the name of that file in front.
std::string Unit::typeKey(QualType T) {
  T = T.getCanonicalType();
  std::string s;
  llvm::raw_string_ostream os(s);
  TC->mangleCanonicalTypeName(T, os);
  return isExternallyVisible(T->getLinkage()) ? s : U.tu + "|" + s;
}

/// Whether the printed name of a type says which one it is: nothing in it is without a name or belongs to a function.
bool Unit::named(QualType T) {
  T = T.getCanonicalType();
  if (auto *P = T->getAs<PointerType>()) return named(P->getPointeeType());
  if (auto *P = T->getAs<ReferenceType>()) return named(P->getPointeeType());
  if (auto *P = T->getAs<MemberPointerType>()) return named(P->getPointeeType());
  if (auto *A = C.getAsArrayType(T)) return named(A->getElementType());
  if (auto *P = T->getAs<FunctionProtoType>()) { for (QualType X : P->param_types()) if (!named(X)) return false; return named(P->getReturnType()); }
  auto *D = T->getAsTagDecl();
  if (!D) return T->isBuiltinType();
  for (const DeclContext *DC = D; DC && !DC->isTranslationUnit(); DC = DC->getParent()) {
    if (DC->isFunctionOrMethod()) return false;
    if (auto *N = dyn_cast<NamespaceDecl>(DC)) if (N->isAnonymousNamespace()) return false;
    if (auto *X = dyn_cast<TagDecl>(DC)) if (!X->getIdentifier()) return false;
    auto *S = dyn_cast<ClassTemplateSpecializationDecl>(DC);
    std::function<bool(const TemplateArgument &)> ok = [&](const TemplateArgument &A) {
      switch (A.getKind()) {
        case TemplateArgument::Type: return named(A.getAsType());
        case TemplateArgument::Integral: return true;
        case TemplateArgument::Pack: return llvm::all_of(A.pack_elements(), ok);
        default: return false;
      }
    };
    if (S) for (auto &A : S->getTemplateArgs().asArray()) if (!ok(A)) return false;
  }
  return true;
}

/// The name of a type for people. Clang writes the place of a class without a name into it, `(lambda at /some/where/f.cpp:12:3)`;
/// the result must not depend on where the sources are.
std::string Unit::typeText(QualType T) {
  PrintingPolicy P(C.getLangOpts());
  P.PrintAsCanonical = true;
  P.SuppressTagKeyword = true;
  std::string s = T.getCanonicalType().getAsString(P), r;
  size_t i = 0;
  for (size_t at; (at = s.find(" at /", i)) != std::string::npos;) {
    size_t e = s.find(':', at);
    if (e == std::string::npos) break;
    std::string file = s.substr(at + 4, e - at - 4);
    auto k = places.try_emplace(file);
    if (k.second) {
      llvm::SmallString<256> real;
      std::string n = llvm::sys::fs::real_path(file, real) ? file : std::string(real.str());
      if (!root.empty() && n.compare(0, root.size(), root) == 0) n = n.substr(root.size());
      else for (auto &d : dirs) if (n.compare(0, d.first.size(), d.first) == 0) { n = d.second + n.substr(d.first.size()); break; }
      k.first->second = n;
    }
    r += s.substr(i, at + 4 - i) + k.first->second;
    i = e;
  }
  return r + s.substr(i);
}

std::string Unit::where(SourceLocation L, uint32_t *offset) {
  L = SM.getExpansionLoc(L);
  if (L.isInvalid()) { if (offset) *offset = 0; return ""; }
  if (offset) *offset = SM.getFileOffset(L);
  std::string n = SM.getFilename(L).str();
  llvm::SmallString<256> real;
  if (auto FE = SM.getFileEntryRefForID(SM.getFileID(L))) if (!FE->getFileEntry().tryGetRealPathName().empty()) n = FE->getFileEntry().tryGetRealPathName().str();
  if (!root.empty() && n.compare(0, root.size(), root) == 0) return n.substr(root.size());
  for (auto &d : dirs) if (n.compare(0, d.first.size(), d.first) == 0) return d.second + n.substr(d.first.size());
  // Headers of the system.
  size_t at = n.rfind("/include/");
  return "sys/" + (at == std::string::npos ? n.substr(n.rfind('/') + 1) : n.substr(at + 9));
}

namespace {
/// Looks for what each file has for itself: variables that stay, functions that have such variables, and classes.
struct Own : RecursiveASTVisitor<Own> {
  Unit &u;
  bool found = false;
  explicit Own(Unit &u) : u(u) {}
  bool shouldVisitImplicitCode() const { return true; }
  bool shouldVisitTemplateInstantiations() const { return true; }
  void type(QualType T) { if (!T.isNull() && !T->isDependentType() && !isExternallyVisible(T.getCanonicalType()->getLinkage())) found = true; }
  void function(const FunctionDecl *F) { if (F && !F->isExternallyVisible() && !u.alike(F)) found = true; }
  bool VisitVarDecl(VarDecl *V) { type(V->getType()); found |= V->isStaticLocal(); return !found; }
  bool VisitExpr(Expr *E) { type(E->getType()); return !found; }
  bool VisitDeclRefExpr(DeclRefExpr *E) {
    if (auto *V = dyn_cast<VarDecl>(E->getDecl())) { if (V->hasGlobalStorage() && !V->isExternallyVisible() && (V->isStaticLocal() || !u.alike(V))) found = true; }
    else function(dyn_cast<FunctionDecl>(E->getDecl()));
    return !found;
  }
  bool VisitMemberExpr(MemberExpr *E) { function(dyn_cast<FunctionDecl>(E->getMemberDecl())); return !found; }
  bool VisitCXXConstructExpr(CXXConstructExpr *E) { function(E->getConstructor()); return !found; }
  bool VisitCXXTypeidExpr(CXXTypeidExpr *E) { if (E->isTypeOperand()) type(E->getTypeOperand(u.C)); return !found; }
};
} // namespace

/// Whether a function or a variable that a header defines for each file does the same in all of them, so that one is enough. It must not
/// change, and nothing that it uses may belong to one file.
bool Unit::alike(const Decl *D) {
  D = D->getCanonicalDecl();
  auto r = likes.try_emplace(D, true);
  if (!r.second) return r.first->second;
  Own own(*this);
  if (auto *V = dyn_cast<VarDecl>(D)) {
    own.type(V->getType());
    auto *R = V->getType()->getAsCXXRecordDecl();
    if (!V->getType().isConstQualified() || (R && R->hasDefinition() && R->hasMutableFields())) own.found = true;
    if (const Expr *I = V->getAnyInitializer()) own.TraverseStmt(const_cast<Expr *>(I));
  } else if (auto *F = dyn_cast<FunctionDecl>(D)) {
    const FunctionDecl *Def = nullptr;
    if (F->isDefined(Def)) own.TraverseDecl(const_cast<FunctionDecl *>(Def));
  }
  return likes[D] = !own.found;
}

std::string Unit::mangled(GlobalDecl GD) {
  auto *D = cast<NamedDecl>(GD.getDecl());
  std::string s;
  llvm::raw_string_ostream os(s);
  if (MC.shouldMangleDeclName(D)) MC.mangleName(GD, os); else os << D->getNameAsString();
  // In C a `static` variable of a function has only its own name, and another function or block can have one with the same name.
  if (auto *V = dyn_cast<VarDecl>(D); V && V->isStaticLocal() && !MC.shouldMangleDeclName(D)) { uint32_t o; where(V->getLocation(), &o); os << "@" << o; }
  if (!D->isExternallyVisible()) {
    // Things that a header defines for each file that includes it are the same everywhere, if they do not change.
    bool instance = false;
    if (auto *F = dyn_cast<FunctionDecl>(D)) instance = F->isTemplateInstantiation();
    if (auto *V = dyn_cast<VarDecl>(D)) instance = isTemplateInstantiation(V->getTemplateSpecializationKind());
    for (const DeclContext *DC = D->getDeclContext(); DC; DC = DC->getParent()) { if (isa<ClassTemplateSpecializationDecl>(DC)) instance = true; if (auto *F = dyn_cast<FunctionDecl>(DC)) instance |= F->isTemplateInstantiation(); }
    auto *V = dyn_cast<VarDecl>(D);
    if (!instance && !SM.isInMainFile(SM.getExpansionLoc(D->getLocation())) && !(V && V->isStaticLocal()) && alike(D)) return "@" + where(D->getLocation(), nullptr) + "|" + s;
    return U.tu + "|" + s;
  }
  return s;
}

// ---------------------------------------------------------------- tables

int Unit::str(const std::string &b) {
  auto r = strIdx.try_emplace(b, U.strings.size());
  if (r.second) U.strings.push_back(b);
  return r.first->second;
}

int Unit::typeId(QualType T) {
  T = T.getCanonicalType().getUnqualifiedType();
  std::string k = typeKey(T);
  auto r = typeIdx.try_emplace(k, U.types.size());
  if (r.second) {
    ir::TypeId t;
    t.key = k;
    t.name = typeText(T);
    if (named(T)) t.text = t.name;
    if (auto *R = T->getAsCXXRecordDecl()) t.rec = rec(R);
    U.types.push_back(t);
  }
  return r.first->second;
}

/// Types of a function's parameters in Blood, without its object.
void Unit::signature(const FunctionProtoType *P, std::vector<std::string> &ps, std::string &r) {
  QualType R = P->getReturnType();
  if (R->isReferenceType()) r = "u64";
  else if (R->isVoidType()) r = "";
  else if (isMem(R)) { ps.push_back("u64"); r = ""; }
  else r = bty(R);
  for (QualType T : P->param_types()) ps.push_back(T->isReferenceType() || isMem(T) ? "u64" : bty(T));
  if (P->isVariadic()) ps.push_back("u64");
}

int Unit::ftype(QualType T, bool method) {
  T = T.getCanonicalType();
  if (auto *P = T->getAs<FunctionProtoType>()) T = C.getFunctionType(P->getReturnType(), P->getParamTypes(), FunctionProtoType::ExtProtoInfo());
  // The linker asks whether the function gives something back.
  auto *Q = T->getAs<FunctionType>();
  std::string k = (method ? "this " : "") + std::string(Q && Q->getReturnType()->isVoidType() ? "void " : "") + typeKey(T);
  auto r = ftypeIdx.try_emplace(k, U.ftypes.size());
  if (r.second) {
    int i = r.first->second;
    U.ftypes.emplace_back();
    ir::FType t;
    t.key = k;
    if (auto *P = T->getAs<FunctionProtoType>()) {
      signature(P, t.ptypes, t.rtype);
      if (method) t.ptypes.insert(t.ptypes.begin() + (!P->getReturnType()->isReferenceType() && isMem(P->getReturnType()) ? 1 : 0), "u64");
    }
    U.ftypes[i] = t;
  }
  return r.first->second;
}

int Unit::constant(const ValueDecl *D, const std::string &value, const std::string &ty) {
  std::string scope = scopeOf(D->getDeclContext());
  if (auto *E = dyn_cast<EnumConstantDecl>(D)) {
    auto *P = cast<EnumDecl>(E->getDeclContext());
    if (P->isScoped()) scope = scopeOf(P->getDeclContext()) + ident(P->getNameAsString()) + "."; else scope = scopeOf(P->getDeclContext());
  }
  std::string name = scope + ident(D->getNameAsString());
  ir::Const c;
  c.file = where(D->getLocation(), &c.offset);
  c.key = c.file + ":" + std::to_string(c.offset) + ":" + name;
  // Instances of a template have constants of their own at the same place.
  if (auto *V = dyn_cast<VarDecl>(D)) if (isTemplateInstantiation(V->getTemplateSpecializationKind())) c.key += "@" + mangled(GlobalDecl(V));
  for (const DeclContext *DC = D->getDeclContext(); DC && !DC->isTranslationUnit(); DC = DC->getParent()) {
    if (auto *S = dyn_cast<ClassTemplateSpecializationDecl>(DC)) c.key += "@" + typeKey(C.getCanonicalTagType(S));
    if (auto *F = dyn_cast<FunctionDecl>(DC)) if (F->isTemplateInstantiation()) c.key += "@" + mangled(isa<CXXConstructorDecl>(F) ? GlobalDecl(cast<CXXConstructorDecl>(F), Ctor_Complete) : isa<CXXDestructorDecl>(F) ? GlobalDecl(cast<CXXDestructorDecl>(F), Dtor_Complete) : GlobalDecl(F));
  }
  auto r = constIdx.try_emplace(c.key, U.consts.size());
  if (r.second) { c.name = name; c.type = ty; c.value = value; U.consts.push_back(c); }
  return r.first->second;
}

int Unit::rec(const RecordDecl *R) {
  if (auto *D = R->getDefinition()) R = D;
  auto it = crecIdx.find(R);
  if (it != crecIdx.end()) return it->second;
  int i = U.recs.size();
  crecIdx[R] = i;
  U.recs.emplace_back();
  ir::Rec r;
  QualType T = C.getCanonicalTagType(R);
  auto *D = dyn_cast<CXXRecordDecl>(R);
  std::string key = typeKey(T);
  // Lambdas and other classes without a name have only a number in Clang's name. Their place is the same in every file.
  if ((D && D->isLambda()) || !R->getIdentifier()) {
    uint32_t o;
    std::string f = where(R->getLocation(), &o);
    key += "@" + f + ":" + std::to_string(o);
  }
  if (named(T)) r.text = typeText(T);
  r.key = key;
  r.name = idRecord(R);
  r.kind = R->getKindName().str();
  r.file = where(R->getLocation(), &r.offset);
  if (R->isCompleteDefinition() && !R->isInvalidDecl()) {
    const ASTRecordLayout &L = C.getASTRecordLayout(R);
    r.size = L.getSize().getQuantity();
    r.align = L.getAlignment().getQuantity();
    ClassRepr p = repr(R);
    r.value = p.kind;
    if (p.kind == 1) r.scalar = scalarName(p.leaf);
    if (D) for (auto &B : D->bases()) {
      auto *BD = B.getType()->getAsCXXRecordDecl();
      if (B.isVirtual()) fail(R->getLocation(), "virtual base class");
      r.bases.push_back({rec(BD), uint64_t(L.getBaseClassOffset(BD).getQuantity()), B.getAccessSpecifier() == AS_public});
    }
    int un = 0;
    for (auto *F : R->fields()) {
      ir::Field f;
      f.name = F->getIdentifier() ? ident(F->getNameAsString()) : "_" + std::to_string(++un);
      QualType FT = F->getType();
      uint64_t bits = L.getFieldOffset(F->getFieldIndex());
      if (F->isBitField()) { uint64_t w = C.getTypeSize(FT); f.offset = bits / w * (w / 8); } else f.offset = bits / 8;
      f.type = isMem(FT) ? FT.getAsString(policy(C)) : bty(FT);
      if (F->isBitField()) f.type += " : " + std::to_string(F->getBitWidthValue());
      if (auto *S = FT->getAsRecordDecl()) if (S->isCompleteDefinition() && p.kind == 2) f.rec = rec(S);
      r.fields.push_back(f);
    }
  }
  U.recs[i] = r;
  return i;
}

int Unit::sym(GlobalDecl GD) {
  auto *F = cast<FunctionDecl>(GD.getDecl());
  if (auto *CD = dyn_cast<CXXConstructorDecl>(F)) GD = GlobalDecl(CD, Ctor_Complete);
  std::string key = mangled(GD);
  auto r = symIdx.try_emplace(key, U.syms.size());
  if (!r.second) return r.first->second;
  int i = U.syms.size();
  U.syms.emplace_back();
  ir::Sym s;
  s.key = key;
  s.func = true;
  s.name = idFunction(F);
  bool deleting = isa<CXXDestructorDecl>(F) && GD.getDtorType() == Dtor_Deleting;
  if (deleting) s.name = s.name.substr(0, s.name.size() - 4) + "delete_";
  s.internal = !F->isExternallyVisible();
  for (auto *P : F->parameters()) s.suffix += "_" + idType(P->getType());
  if (auto *M = dyn_cast<CXXMethodDecl>(F)) {
    if (M->isConst()) s.suffix += "_c";
    s.parent = rec(M->getParent());
    s.isVirtual = M->isVirtual();
    if (M->isVirtual()) {
      GlobalDecl V = GD;
      if (auto *DD = dyn_cast<CXXDestructorDecl>(F)) V = GlobalDecl(DD, deleting ? Dtor_Deleting : Dtor_Complete);
      s.slot = VT.getMethodVTableIndex(V);
    }
  }
  if (auto *P = F->getType()->getAs<FunctionProtoType>()) s.noexcept_ = P->canThrow() == CT_Cannot;
  s.type = U.ftypes[ftype(F->getType(), hasThis(F))].key;
  if (auto *P = F->getType()->getAs<FunctionProtoType>()) {
    signature(P, s.ptypes, s.rtype);
    if (hasThis(F)) s.ptypes.insert(s.ptypes.begin() + (!P->getReturnType()->isReferenceType() && isMem(P->getReturnType()) ? 1 : 0), "u64");
  } else if (F->getReturnType()->isVoidType()) s.rtype = ""; else s.rtype = bty(F->getReturnType());
  s.file = where(F->getLocation(), nullptr);
  const FunctionDecl *Def = nullptr;
  bool body = F->isDefined(Def) && Def && !Def->isDeleted() && (Def->doesThisDeclarationHaveABody() || Def->isDefaulted());
  if (body) s.pure = pure(F).pure;
  U.syms[i] = s;
  if (body || deleting) work.push_back(GD);
  else if (auto *M = dyn_cast<CXXMethodDecl>(F)) { if (M->isLambdaStaticInvoker()) work.push_back(GD); }
  return i;
}

int Unit::symVar(const VarDecl *V) {
  V = V->getCanonicalDecl();
  std::string key = mangled(GlobalDecl(V));
  auto r = symIdx.try_emplace(key, U.syms.size());
  if (!r.second) return r.first->second;
  int i = U.syms.size();
  ir::Sym s;
  s.key = key;
  s.name = scopeOf(V->getDeclContext()) + ident(V->getNameAsString());
  s.internal = !V->isExternallyVisible();
  s.file = where(V->getLocation(), nullptr);
  U.syms.push_back(s);
  // Variables of a function and of an instance of a template are defined where they are used.
  if (const VarDecl *D = V->getDefinition()) {
    later.push_back([this, D] { global(D); });
  } else if (V->isStaticDataMember() && V->getInit()) later.push_back([this, V] { global(V); });
  return i;
}

// ---------------------------------------------------------------- functions without memory

namespace {
struct PureWalk {
  Unit &u;
  const FunctionDecl *F;
  const CXXRecordDecl *parent = nullptr;
  bool thisUsed = false, mut = false, self = false;

  bool valueType(QualType T) { return !T->isReferenceType() && !u.isMem(T); }
  bool isThisDeref(const Expr *E) {
    E = E->IgnoreParens();
    auto *U = dyn_cast<UnaryOperator>(E);
    return U && U->getOpcode() == UO_Deref && isa<CXXThisExpr>(U->getSubExpr()->IgnoreParenImpCasts());
  }
  /// Marks what an assignment to this place changes.
  bool target(const Expr *E) {
    E = E->IgnoreParens();
    while (true) {
      if (auto *M = dyn_cast<MemberExpr>(E)) {
        if (M->isArrow()) { if (!isa<CXXThisExpr>(M->getBase()->IgnoreParenImpCasts())) return false; mut = true; return true; }
        E = M->getBase()->IgnoreParens();
        continue;
      }
      if (isThisDeref(E)) { mut = true; return true; }
      if (auto *I = dyn_cast<ImplicitCastExpr>(E)) if (I->getCastKind() == CK_NoOp) { E = I->getSubExpr()->IgnoreParens(); continue; }
      auto *D = dyn_cast<DeclRefExpr>(E);
      if (!D) return false;
      auto *V = dyn_cast<VarDecl>(D->getDecl());
      return V && V->isLocalVarDeclOrParm() && !V->getType()->isReferenceType();
    }
  }
  bool all(const Stmt *S) { for (const Stmt *K : S->children()) if (K && !ok(K)) return false; return true; }
  bool callee(const FunctionDecl *D, const Expr *object, bool arrow, llvm::ArrayRef<const Expr *> args) {
    unsigned id = D->getBuiltinID();
    if (id == Builtin::BImove || id == Builtin::BIforward || id == Builtin::BIas_const || id == Builtin::BImove_if_noexcept) return ok(args[0]);
    Pure p = u.pure(D);
    if (!p.pure) return false;
    if (p.self) return false;
    if (object) {
      if (arrow) { if (!isa<CXXThisExpr>(object->IgnoreParenImpCasts())) return false; thisUsed = true; if (p.mutThis) mut = true; }
      else { if (p.mutThis && !target(object)) return false; if (!ok(object)) return false; }
    }
    for (auto *A : args) if (!ok(A)) return false;
    return true;
  }
  bool ok(const Stmt *S) {
    switch (S->getStmtClass()) {
      case Stmt::CompoundStmtClass: case Stmt::IfStmtClass: case Stmt::WhileStmtClass: case Stmt::ForStmtClass: case Stmt::DoStmtClass: case Stmt::NullStmtClass:
      case Stmt::BreakStmtClass: case Stmt::ContinueStmtClass: case Stmt::SwitchStmtClass: case Stmt::CaseStmtClass: case Stmt::DefaultStmtClass: case Stmt::AttributedStmtClass:
      case Stmt::ParenExprClass: case Stmt::ConditionalOperatorClass: case Stmt::ConstantExprClass: case Stmt::ExprWithCleanupsClass: case Stmt::MaterializeTemporaryExprClass:
      case Stmt::SubstNonTypeTemplateParmExprClass:
        if (auto *M = dyn_cast<MaterializeTemporaryExpr>(S)) if (u.isMem(M->getType())) return false;
        return all(S);
      case Stmt::ReturnStmtClass: {
        auto *E = cast<ReturnStmt>(S)->getRetValue();
        if (!E) return true;
        if (F->getReturnType()->isReferenceType()) { if (!isThisDeref(E)) return false; thisUsed = self = true; return true; }
        return ok(E);
      }
      case Stmt::DeclStmtClass:
        for (auto *D : cast<DeclStmt>(S)->decls()) {
          if (auto *V = dyn_cast<VarDecl>(D)) {
            if (isa<DecompositionDecl>(V) || !V->hasLocalStorage() || !valueType(V->getType())) return false;
            if (V->getInit() && !ok(V->getInit())) return false;
          } else if (!isa<TypeDecl>(D) && !isa<StaticAssertDecl>(D) && !isa<EmptyDecl>(D)) return false;
        }
        return true;
      case Stmt::IntegerLiteralClass: case Stmt::CharacterLiteralClass: case Stmt::FloatingLiteralClass: case Stmt::CXXBoolLiteralExprClass: case Stmt::CXXNullPtrLiteralExprClass:
      case Stmt::ImplicitValueInitExprClass: case Stmt::CXXScalarValueInitExprClass: case Stmt::UnaryExprOrTypeTraitExprClass: case Stmt::TypeTraitExprClass: case Stmt::CXXNoexceptExprClass: case Stmt::GNUNullExprClass:
        return !u.isMem(cast<Expr>(S)->getType());
      case Stmt::DeclRefExprClass: {
        auto *R = cast<DeclRefExpr>(S);
        if (isa<EnumConstantDecl>(R->getDecl())) return true;
        auto *V = dyn_cast<VarDecl>(R->getDecl());
        if (!V || R->refersToEnclosingVariableOrCapture()) return false;
        if (V->isLocalVarDeclOrParm() && V->hasLocalStorage()) return !u.isMem(V->getType().getNonReferenceType());
        return V->getType().isConstQualified() && V->getType()->isScalarType() && V->getAnyInitializer() && !V->getAnyInitializer()->isValueDependent() && V->evaluateValue() && !V->getType()->isPointerType();
      }
      case Stmt::MemberExprClass: {
        auto *M = cast<MemberExpr>(S);
        auto *D = dyn_cast<FieldDecl>(M->getMemberDecl());
        if (!D) { auto *V = dyn_cast<VarDecl>(M->getMemberDecl()); return V && (M->isImplicitAccess() || ok(M->getBase())) && V->getType().isConstQualified() && V->getType()->isIntegralOrEnumerationType() && V->getAnyInitializer() && V->evaluateValue(); }
        if (u.repr(D->getParent()).kind == 0 || D->getType()->isReferenceType()) return false;
        if (M->isArrow()) { thisUsed = true; return isa<CXXThisExpr>(M->getBase()->IgnoreParenImpCasts()); }
        return ok(M->getBase());
      }
      case Stmt::UnaryOperatorClass: {
        auto *U = cast<UnaryOperator>(S);
        if (U->getOpcode() == UO_AddrOf) return false;
        if (U->getOpcode() == UO_Deref) { if (!isThisDeref(U)) return false; thisUsed = true; return parent && u.repr(parent).kind != 0; }
        if (U->isIncrementDecrementOp() && !target(U->getSubExpr())) return false;
        return ok(U->getSubExpr());
      }
      case Stmt::BinaryOperatorClass: case Stmt::CompoundAssignOperatorClass: {
        auto *B = cast<BinaryOperator>(S);
        if (B->isPtrMemOp()) return false;
        if (B->isAssignmentOp() && !target(B->getLHS())) return false;
        return ok(B->getLHS()) && ok(B->getRHS());
      }
      case Stmt::ImplicitCastExprClass: case Stmt::CStyleCastExprClass: case Stmt::CXXStaticCastExprClass: case Stmt::CXXFunctionalCastExprClass: case Stmt::CXXReinterpretCastExprClass: case Stmt::CXXConstCastExprClass: {
        auto *E = cast<CastExpr>(S);
        switch (E->getCastKind()) {
          case CK_LValueToRValue: case CK_NoOp: case CK_IntegralCast: case CK_IntegralToBoolean: case CK_IntegralToFloating: case CK_FloatingToIntegral: case CK_FloatingCast: case CK_FloatingToBoolean:
          case CK_BooleanToSignedIntegral: case CK_PointerToBoolean: case CK_PointerToIntegral: case CK_IntegralToPointer: case CK_NullToPointer: case CK_ConstructorConversion: case CK_ToVoid:
            return !u.isMem(E->getType().getNonReferenceType()) && ok(E->getSubExpr());
          case CK_BitCast: return E->getType()->isPointerType() && ok(E->getSubExpr());
          default: return false;
        }
      }
      case Stmt::CallExprClass: {
        auto *E = cast<CallExpr>(S);
        auto *D = E->getDirectCallee();
        if (!D || D->isVariadic()) return false;
        if (auto *ME = dyn_cast<MemberExpr>(E->getCallee()->IgnoreParenImpCasts())) if (!ME->isImplicitAccess() && !ok(ME->getBase())) return false;
        return callee(D, nullptr, false, llvm::ArrayRef<const Expr *>(E->getArgs(), E->getNumArgs()));
      }
      case Stmt::CXXMemberCallExprClass: {
        auto *E = cast<CXXMemberCallExpr>(S);
        auto *M = dyn_cast<MemberExpr>(E->getCallee()->IgnoreParens());
        if (!M || !E->getMethodDecl() || E->getMethodDecl()->isVirtual()) return false;
        return callee(E->getMethodDecl(), M->getBase(), M->isArrow(), llvm::ArrayRef<const Expr *>(E->getArgs(), E->getNumArgs()));
      }
      case Stmt::CXXOperatorCallExprClass: {
        auto *E = cast<CXXOperatorCallExpr>(S);
        auto *D = E->getDirectCallee();
        if (!D) return false;
        llvm::ArrayRef<const Expr *> A(E->getArgs(), E->getNumArgs());
        auto *M = dyn_cast<CXXMethodDecl>(D);
        if (M && !M->isStatic()) {
          if (u.plainAssign(M)) return target(A[0]) && ok(A[0]) && ok(A[1]);
          return callee(D, A[0], false, A.drop_front());
        }
        return callee(D, nullptr, false, A);
      }
      case Stmt::CXXConstructExprClass: case Stmt::CXXTemporaryObjectExprClass: {
        auto *E = cast<CXXConstructExpr>(S);
        if (u.isMem(E->getType())) return false;
        auto *D = E->getConstructor();
        if (D->isTrivial()) return all(E);
        if (!u.pure(D).pure) return false;
        return all(E);
      }
      case Stmt::InitListExprClass: { auto *E = cast<InitListExpr>(S); if (u.isMem(E->getType())) return false; return all(E); }
      case Stmt::CXXDefaultArgExprClass: return ok(cast<CXXDefaultArgExpr>(S)->getExpr());
      case Stmt::CXXDefaultInitExprClass: return ok(cast<CXXDefaultInitExpr>(S)->getExpr());
      default: return false;
    }
  }
};
} // namespace

/// A pointer to a virtual method calls the method of the object's own class: a small function does that.
int Unit::dispatcher(const CXXMethodDecl *M) {
  int m = sym(M);
  ir::Sym s = U.syms[m];
  s.key += "$dispatch";
  if (!done.insert(s.key).second) for (size_t i = 0; i < U.syms.size(); i++) if (U.syms[i].key == s.key) return i;
  s.name += ".dispatch";
  s.isVirtual = s.pure = false;
  s.slot = -1;
  ir::Fn g;
  s.file = g.file = where(M->getParent()->getLocation(), &g.offset);
  g.order = 4;
  g.inline_ = true;
  std::vector<std::string> a;
  QualType R = M->getReturnType();
  if (!R->isReferenceType() && isMem(R)) { g.params.push_back({"ret", "u64"}); a.push_back("ret"); }
  else if (!R->isVoidType()) g.ret = R->isReferenceType() ? "u64" : bty(R);
  g.params.push_back({"this", "u64"});
  a.push_back("this");
  for (auto *P : M->parameters()) {
    QualType T = P->getType();
    std::string n = "a" + std::to_string(a.size());
    g.params.push_back({n, T->isReferenceType() || isMem(T) ? "u64" : bty(T)});
    a.push_back(n);
  }
  g.body = std::string("    ") + (g.ret.empty() ? "" : "return ") + Body::mark('V', std::to_string(m), a) + "\n";
  g.sym = U.syms.size();
  U.syms.push_back(s);
  U.fns.push_back(std::move(g));
  return U.fns.back().sym;
}

// ---------------------------------------------------------------- functions that only read

/// Whether a statement of a function changes nothing but the function's own variables.
bool Unit::reads(const Stmt *S) {
  auto all = [&] { for (const Stmt *K : S->children()) if (K && !reads(K)) return false; return true; };
  auto own = [](const Expr *E) {
    auto *D = dyn_cast<DeclRefExpr>(E->IgnoreParens());
    auto *V = D ? dyn_cast<VarDecl>(D->getDecl()) : nullptr;
    return V && V->hasLocalStorage() && !V->getType()->isReferenceType() && !D->refersToEnclosingVariableOrCapture();
  };
  switch (S->getStmtClass()) {
    case Stmt::CompoundStmtClass: case Stmt::IfStmtClass: case Stmt::WhileStmtClass: case Stmt::ForStmtClass: case Stmt::DoStmtClass: case Stmt::NullStmtClass: case Stmt::ReturnStmtClass:
    case Stmt::BreakStmtClass: case Stmt::ContinueStmtClass: case Stmt::SwitchStmtClass: case Stmt::CaseStmtClass: case Stmt::DefaultStmtClass: case Stmt::AttributedStmtClass:
    case Stmt::ParenExprClass: case Stmt::ConditionalOperatorClass: case Stmt::ConstantExprClass: case Stmt::SubstNonTypeTemplateParmExprClass: case Stmt::MemberExprClass: case Stmt::ArraySubscriptExprClass:
    case Stmt::ImplicitCastExprClass: case Stmt::CStyleCastExprClass: case Stmt::CXXStaticCastExprClass: case Stmt::CXXFunctionalCastExprClass: case Stmt::CXXReinterpretCastExprClass: case Stmt::CXXConstCastExprClass:
      return all();
    case Stmt::IntegerLiteralClass: case Stmt::CharacterLiteralClass: case Stmt::FloatingLiteralClass: case Stmt::CXXBoolLiteralExprClass: case Stmt::CXXNullPtrLiteralExprClass: case Stmt::StringLiteralClass:
    case Stmt::UnaryExprOrTypeTraitExprClass: case Stmt::TypeTraitExprClass: case Stmt::GNUNullExprClass: case Stmt::DeclRefExprClass: case Stmt::CXXThisExprClass:
      return true;
    case Stmt::DeclStmtClass:
      for (auto *D : cast<DeclStmt>(S)->decls()) {
        auto *V = dyn_cast<VarDecl>(D);
        if (!V || isa<DecompositionDecl>(V) || !V->hasLocalStorage() || (!V->getType()->isReferenceType() && isMem(V->getType())) || (V->getInit() && !reads(V->getInit()))) return false;
      }
      return true;
    case Stmt::UnaryOperatorClass: return (!cast<UnaryOperator>(S)->isIncrementDecrementOp() || own(cast<UnaryOperator>(S)->getSubExpr())) && all();
    case Stmt::BinaryOperatorClass: case Stmt::CompoundAssignOperatorClass: return (!cast<BinaryOperator>(S)->isAssignmentOp() || own(cast<BinaryOperator>(S)->getLHS())) && all();
    case Stmt::CallExprClass: case Stmt::CXXMemberCallExprClass: case Stmt::CXXOperatorCallExprClass: {
      auto *D = cast<CallExpr>(S)->getDirectCallee();
      if (!D || D->getBuiltinID()) return false;
      if (auto *M = dyn_cast<CXXMethodDecl>(D)) if (M->isVirtual()) return false;
      return quiet(D) && all();
    }
    default: return false;
  }
}

bool Unit::quiet(const FunctionDecl *F0) {
  F0 = F0->getCanonicalDecl();
  auto it = quiets.find(F0);
  if (it != quiets.end()) return it->second;
  quiets[F0] = false;      // the answer while it is being looked for
  const FunctionDecl *F = nullptr;
  bool r = F0->isDefined(F) && F && !F->isDeleted() && F->hasBody() && !F->isVariadic() && !isa<CXXConstructorDecl>(F) && !isa<CXXDestructorDecl>(F) &&
           (F->getReturnType()->isReferenceType() || !isMem(F->getReturnType())) && reads(F->getBody());
  return quiets[F0] = r;
}

/// A method that changes its object and has a reference to a value of a type that is in the object, too: `x.add(x)`,
/// `x.add(x.count)`. The reference may be to the object itself, and then the method sees its own changes. This looks for
/// a read of the parameter after such a change; then the object has to stay in memory.
struct AliasWalk {
  Unit &u;
  const ParmVarDecl *P;
  llvm::DenseSet<const FieldDecl *> changed;
  bool any = false, all = false, bad = false;

  static bool thisOrDeref(const Expr *E) {
    E = E->IgnoreParenImpCasts();
    if (isa<CXXThisExpr>(E)) return true;
    auto *U = dyn_cast<UnaryOperator>(E);
    return U && U->getOpcode() == UO_Deref && isa<CXXThisExpr>(U->getSubExpr()->IgnoreParenImpCasts());
  }
  /// The first field on the way from the object to a place, or null.
  static const FieldDecl *first(const Expr *E, bool &self) {
    E = E->IgnoreParenImpCasts();
    const FieldDecl *f = nullptr;
    while (auto *M = dyn_cast<MemberExpr>(E)) { f = dyn_cast<FieldDecl>(M->getMemberDecl()); E = M->getBase()->IgnoreParenImpCasts(); }
    self = thisOrDeref(E);
    return f;
  }
  void change(const Expr *E) {
    bool self = false;
    auto *f = first(E, self);
    if (!self) return;
    any = true;
    if (f) changed.insert(f); else all = true;
  }
  bool isP(const Expr *E) { auto *D = dyn_cast<DeclRefExpr>(E->IgnoreParenImpCasts()); return D && D->getDecl() == P; }
  void walk(const Stmt *S) {
    if (!S || bad) return;
    if (auto *M = dyn_cast<MemberExpr>(S)) if (isP(M->getBase()) && !M->isArrow()) {
      auto *f = dyn_cast<FieldDecl>(M->getMemberDecl());
      if (f && u.sameClass(f->getParent(), changed)) { bad |= all || changed.count(f); return; }
    }
    if (auto *D = dyn_cast<DeclRefExpr>(S)) { if (D->getDecl() == P) bad |= any; return; }
    if (auto *B = dyn_cast<BinaryOperator>(S)) if (B->isAssignmentOp()) { walk(B->getRHS()); walk(B->getLHS()); change(B->getLHS()); return; }
    if (isa<WhileStmt>(S) || isa<ForStmt>(S) || isa<DoStmt>(S)) { for (int k = 0; k < 2; k++) for (auto *K : S->children()) walk(K); return; }
    for (auto *K : S->children()) walk(K);
    if (auto *U = dyn_cast<UnaryOperator>(S)) if (U->isIncrementDecrementOp()) change(U->getSubExpr());
    if (auto *C = dyn_cast<CallExpr>(S)) {
      auto *M = dyn_cast_or_null<CXXMethodDecl>(C->getDirectCallee());
      if (!M || M->isStatic()) return;
      const Expr *O = nullptr;
      if (auto *X = dyn_cast<CXXMemberCallExpr>(C)) { if (auto *ME = dyn_cast<MemberExpr>(X->getCallee()->IgnoreParens())) O = ME->getBase(); }
      else if (isa<CXXOperatorCallExpr>(C) && C->getNumArgs()) O = C->getArg(0);
      if (O && !M->isConst()) change(O);
    }
  }
};

/// Whether the fields of a class are among those that the object has itself.
bool Unit::sameClass(const RecordDecl *R, const llvm::DenseSet<const FieldDecl *> &fields) {
  for (auto *f : fields) if (f->getParent()->getCanonicalDecl() == R->getCanonicalDecl()) return true;
  return false;
}

/// Whether an object of a class can contain a value of a type.
bool Unit::canHold(const CXXRecordDecl *R, QualType T) {
  if (C.hasSameUnqualifiedType(C.getCanonicalTagType(R), T)) return true;
  for (auto &B : R->bases()) if (auto *K = B.getType()->getAsCXXRecordDecl()) if (canHold(K, T)) return true;
  for (auto *F : R->fields()) {
    QualType X = F->getType();
    while (auto *A = C.getAsArrayType(X)) X = A->getElementType();
    if (C.hasSameUnqualifiedType(X, T)) return true;
    if (auto *K = X->getAsCXXRecordDecl()) if (K->hasDefinition() && canHold(K->getDefinition(), T)) return true;
  }
  return false;
}

Pure Unit::pure(const FunctionDecl *F0) {
  static const Pure no;
  const FunctionDecl *F = nullptr;
  F0 = F0->getCanonicalDecl();
  auto it = pures.find(F0);
  if (it != pures.end()) return it->second;
  if (asking.count(F0)) return no;
  Pure r;
  asking.insert(F0);
  auto decide = [&]() {
    if (!F0->isDefined(F) || !F || F->isDeleted() || !F->hasBody() || F->isVariadic() || F->isMain()) return;
    if (!F->isInlined() && !F->isTemplateInstantiation() && !F->isDefaulted() && !(isa<CXXMethodDecl>(F) && cast<CXXMethodDecl>(F)->getParent()->isLambda())) return;
    auto *M = dyn_cast<CXXMethodDecl>(F);
    if (M && (M->isVirtual() || M->isLambdaStaticInvoker() || isa<CXXDestructorDecl>(M))) return;
    PureWalk w{*this, F};
    if (M && !M->isStatic()) w.parent = M->getParent();
    if (F->getReturnType()->isReferenceType() ? !(M && !M->isStatic() && repr(M->getParent()).kind) : isMem(F->getReturnType())) return;
    for (auto *P : F->parameters()) {
      QualType T = P->getType();
      if (T->isReferenceType()) {
        if (!T.getNonReferenceType().isConstQualified() && !T->isRValueReferenceType()) return;
        T = T.getNonReferenceType();
      }
      if (isMem(T) || T.isVolatileQualified() || T->isFunctionType()) return;
    }
    if (auto *K = dyn_cast<CXXConstructorDecl>(F)) {
      if (repr(K->getParent()).kind == 0) return;
      for (auto *I : K->inits()) {
        if (I->isDelegatingInitializer()) return;
        // An empty base class: there is nothing to build, but its initializer may do something.
        if (I->isBaseInitializer()) { if (I->getInit()->HasSideEffects(C) && !w.ok(I->getInit())) return; continue; }
        if (!I->isMemberInitializer() || I->getMember()->getType()->isReferenceType() || !w.ok(I->getInit())) return;
      }
      w.thisUsed = true;
    }
    if (!w.ok(F->getBody())) return;
    if (w.thisUsed && w.parent && repr(w.parent).kind == 0) return;
    r.pure = true;
    r.mutThis = w.mut && !isa<CXXConstructorDecl>(F);
    r.self = w.self;
    // Changing a parameter that is a reference would change the caller's object.
    Uses us(*this);
    us.function(F);
    for (auto *P : F->parameters()) if (P->getType()->isReferenceType() && (us.taken.count(P) || us.assigned.count(P))) { r = Pure(); return; }
    for (auto *V : us.taken) if (isa<VarDecl>(V)) { r = Pure(); return; }
    if (r.mutThis) for (auto *P : F->parameters()) if (P->getType()->isReferenceType() && canHold(w.parent, P->getType().getNonReferenceType())) {
      AliasWalk a{*this, P};
      a.walk(F->getBody());
      if (a.bad) { r = Pure(); return; }
    }
  };
  decide();
  asking.erase(F0);
  return pures[F0] = r;
}

/// Whether the function only reads what this parameter refers to, so that it cannot tell a copy from the original.
bool Unit::readOnlyParam(const FunctionDecl *F, unsigned i, int depth) {
  const FunctionDecl *D = nullptr;
  if (!F->isDefined(D) || !D || !D->hasBody() || i >= D->getNumParams()) return false;
  const ParmVarDecl *P = D->getParamDecl(i);
  if (!P->getType()->isLValueReferenceType() || !P->getType().getNonReferenceType().isConstQualified()) return false;
  auto it = roParam.find(P);
  if (it != roParam.end()) return it->second == 1;
  roParam[P] = 0;
  Uses us(*this);
  us.function(D);
  bool r = !us.taken.count(P) && !us.assigned.count(P);
  roParam[P] = r;
  return r;
}

// ---------------------------------------------------------------- global variables

bool Unit::constBytes(const APValue &V, QualType T, uint64_t at, ir::Var &out) {
  T = T.getCanonicalType();
  auto put = [&](uint64_t v, unsigned n) { for (unsigned i = 0; i < n; i++) out.bytes[at + i] = char(v >> (8 * i)); };
  switch (V.getKind()) {
    case APValue::Int: put(V.getInt().extOrTrunc(64).getZExtValue(), size(T)); return true;
    case APValue::Float: put(V.getFloat().bitcastToAPInt().getZExtValue(), size(T)); return true;
    case APValue::LValue: {
      if (V.isNullPointer()) return true;
      if (!V.getLValueBase()) { put(V.getLValueOffset().getQuantity(), 8); return true; }
      if (T->isReferenceType() || T->isPointerType() || T->isIntegerType()) {
        ir::Reloc r;
        r.offset = at;
        r.add = V.getLValueOffset().getQuantity();
        if (auto *D = V.getLValueBase().dyn_cast<const ValueDecl *>()) {
          if (auto *F = dyn_cast<FunctionDecl>(D)) { r.kind = 'F'; r.target = sym(F); }
          else if (auto *X = dyn_cast<VarDecl>(D)) { r.kind = 'G'; r.target = symVar(X); }
          else return false;
        } else if (auto *E = V.getLValueBase().dyn_cast<const Expr *>()) {
          auto *S = dyn_cast<StringLiteral>(E->IgnoreParens());
          if (!S || S->getCharByteWidth() != 1) return false;
          r.kind = 'S';
          r.target = str(S->getBytes().str() + std::string(1, '\0'));
        } else return false;
        out.relocs.push_back(r);
        return true;
      }
      return false;
    }
    case APValue::Struct: {
      auto *R = T->getAsRecordDecl()->getDefinition();
      auto &L = C.getASTRecordLayout(R);
      if (auto *D = dyn_cast<CXXRecordDecl>(R)) {
        if (D->isDynamicClass()) return false;
        unsigned i = 0;
        for (auto &B : D->bases()) if (!constBytes(V.getStructBase(i++), B.getType(), at + L.getBaseClassOffset(B.getType()->getAsCXXRecordDecl()).getQuantity(), out)) return false;
      }
      for (auto *F : R->fields()) {
        if (F->isBitField()) {
          if (F->isUnnamedBitField()) continue;
          const APValue &X = V.getStructField(F->getFieldIndex());
          if (!X.isInt()) return false;
          uint64_t bit = L.getFieldOffset(F->getFieldIndex()), n = F->getBitWidthValue(), v = X.getInt().extOrTrunc(64).getZExtValue();
          for (uint64_t k = 0; k < n; k++) if (v >> k & 1) out.bytes[at + (bit + k) / 8] |= char(1 << ((bit + k) % 8));
          continue;
        }
        if (!constBytes(V.getStructField(F->getFieldIndex()), F->getType(), at + L.getFieldOffset(F->getFieldIndex()) / 8, out)) return false;
      }
      return true;
    }
    case APValue::Union:
      if (!V.getUnionField()) return true;
      return constBytes(V.getUnionValue(), V.getUnionField()->getType(), at, out);
    case APValue::Array: {
      QualType E = C.getAsArrayType(T)->getElementType();
      uint64_t n = size(E);
      for (unsigned i = 0; i < V.getArraySize(); i++) {
        const APValue &X = i < V.getArrayInitializedElts() ? V.getArrayInitializedElt(i) : V.getArrayFiller();
        if (!constBytes(X, E, at + i * n, out)) return false;
      }
      return true;
    }
    case APValue::Indeterminate: return true;
    case APValue::None: return true;
    default: return false;
  }
}

bool Unit::constInit(const VarDecl *V, ir::Var &v) {
  QualType T = V->getType();
  v.size = T->isReferenceType() ? 8 : size(T);
  if (destructible(T)) return false;
  const VarDecl *D = V;
  const Expr *I = V->getAnyInitializer(D);
  if (!I) return true;
  V = D;
  if (I->isValueDependent()) fail(V->getLocation(), "initializer that depends on a template");
  auto *K = dyn_cast<CXXConstructExpr>(I->IgnoreImplicit());
  if (K && K->getConstructor()->isTrivial() && K->getNumArgs() == 0) return true;
  if (!V->hasConstantInitialization() && !I->isConstantInitializer(C, T->isReferenceType())) return false;
  const APValue *A = V->evaluateValue();
  if (!A) return false;
  v.bytes.assign(v.size, '\0');
  if (!constBytes(*A, T, 0, v)) { v.bytes.clear(); v.relocs.clear(); return false; }
  if (v.relocs.empty() && v.bytes.find_first_not_of('\0') == std::string::npos) v.bytes.clear();
  return true;
}

/// A byte that says whether a static variable of a function was initialized.
int Unit::guard(const VarDecl *V) {
  int s = symVar(V);
  std::string key = U.syms[s].key + "$guard";
  auto r = symIdx.try_emplace(key, U.syms.size());
  if (!r.second) return r.first->second;
  ir::Sym g;
  g.key = key;
  g.name = U.syms[s].name + ".done";
  g.internal = U.syms[s].internal;
  g.file = U.syms[s].file;
  int i = U.syms.size();
  U.syms.push_back(g);
  ir::Var v;
  v.sym = i;
  v.file = where(V->getLocation(), &v.offset);
  v.type = "bool";
  v.size = 1;
  U.vars.push_back(v);
  return i;
}

void Unit::global(const VarDecl *V) {
  if (auto *D = V->getDefinition()) V = D;
  std::string key = mangled(GlobalDecl(V->getCanonicalDecl()));
  if (!done.insert("v" + key).second) return;
  std::string old = context;
  context = "variable " + V->getQualifiedNameAsString();
  ir::Var v;
  v.sym = symVar(V);
  v.file = where(V->getLocation(), &v.offset);
  QualType T = V->getType();
  v.type = isMem(T) ? T.getAsString(policy(C)) : bty(T);
  v.align = T->isReferenceType() ? 8 : alignOf(T);
  bool constant = constInit(V, v);
  if (audit && constant) tally["initial values of global variables that Clang computes"]++;
  if (!constant && !V->isStaticLocal()) {
    // A function of its own runs the initializer when the program starts.
    ir::Sym s;
    s.key = key + "$init";
    s.name = U.syms[v.sym].name + ".init";
    s.func = true;
    s.file = v.file;
    s.internal = !V->isExternallyVisible();
    v.init = U.syms.size();
    U.syms.push_back(s);
    ir::Fn f;
    f.sym = v.init;
    f.file = v.file;
    f.offset = v.offset;
    f.order = 1;
    Body b(*this, f);
    if (audit) { seen.clear(); written.clear(); declared.clear(); }
    b.globalInit(V);
    if (audit) check(V, f.body);
    U.fns.push_back(std::move(f));
  }
  // As Clang's code does it: first the variables that several files may define, then the others in their order.
  auto r = rank.find(V);
  size_t at = r != rank.end() ? r->second : rank.size() + vars.size();
  if (!V->isInline() && !isTemplateInstantiation(V->getTemplateSpecializationKind())) at += size_t(1) << 40;
  vars.push_back({at, std::move(v)});
  context = old;
}

/// Itanium's table: what a class's virtual functions are, for each part of the object that has a pointer to one.
void Unit::vtable(const CXXRecordDecl *R) {
  int i = rec(R);
  if (!U.recs[i].vtable.empty()) return;
  R = R->getDefinition();
  const VTableLayout &L = VT.getVTableLayout(R);
  std::vector<ir::VEntry> es;
  for (auto &K : L.vtable_components()) {
    ir::VEntry e;
    switch (K.getKind()) {
      case VTableComponent::CK_OffsetToTop: e.value = K.getOffsetToTop().getQuantity(); break;
      case VTableComponent::CK_VBaseOffset: e.value = K.getVBaseOffset().getQuantity(); break;
      case VTableComponent::CK_VCallOffset: e.value = K.getVCallOffset().getQuantity(); break;
      case VTableComponent::CK_RTTI: e.kind = 2; e.sym = typeId(C.getCanonicalTagType(K.getRTTIDecl())); break;
      case VTableComponent::CK_FunctionPointer: { auto *M = K.getFunctionDecl(); if (M->isPureVirtual() && !M->hasBody()) e.kind = 3; else { e.kind = 1; e.sym = sym(M); } break; }
      case VTableComponent::CK_CompleteDtorPointer: e.kind = 1; e.sym = sym(GlobalDecl(K.getDestructorDecl(), Dtor_Complete)); break;
      case VTableComponent::CK_DeletingDtorPointer: e.kind = 1; e.sym = sym(GlobalDecl(K.getDestructorDecl(), Dtor_Deleting)); break;
      case VTableComponent::CK_UnusedFunctionPointer: e.kind = 3; break;
    }
    es.push_back(e);
  }
  for (auto &t : L.vtable_thunks()) {
    auto &e = es[t.first];
    if (t.second.This.Virtual.Itanium.VCallOffsetOffset) fail(R->getLocation(), "virtual base class in a table");
    e.thisAdj = t.second.This.NonVirtual;
    if (t.second.Return.Virtual.Itanium.VBaseOffsetOffset) fail(R->getLocation(), "virtual base class in a result");
    e.retAdj = t.second.Return.NonVirtual;
  }
  std::vector<std::pair<std::pair<int, uint64_t>, uint64_t>> ps;
  for (auto &a : L.getAddressPoints()) ps.push_back({{rec(a.first.getBase()), uint64_t(a.first.getBaseOffset().getQuantity())}, L.getVTableOffset(a.second.VTableIndex) + a.second.AddressPointIndex});
  std::sort(ps.begin(), ps.end());
  U.recs[i].vtable = es;
  U.recs[i].points = ps;
}

// ---------------------------------------------------------------- the worklist

void Unit::function(GlobalDecl GD) {
  auto *F = cast<FunctionDecl>(GD.getDecl());
  int s = sym(GD);
  if (!done.insert(U.syms[s].key).second) return;
  const FunctionDecl *Def = nullptr;
  F->isDefined(Def);
  if (!Def) Def = F;
  if (isa<CXXDestructorDecl>(Def)) GD = GlobalDecl(cast<CXXDestructorDecl>(Def), GD.getDtorType());
  else if (isa<CXXConstructorDecl>(Def)) GD = GlobalDecl(cast<CXXConstructorDecl>(Def), Ctor_Complete);
  else GD = GlobalDecl(Def);
  std::string old = context;
  context = Def->getQualifiedNameAsString();
  ir::Fn f;
  f.sym = s;
  f.file = where(Def->getLocation(), &f.offset);
  f.line = SM.getExpansionLineNumber(Def->getLocation());
  if (!Def->isImplicit()) { where(Def->getOuterLocStart(), &f.begin); where(Def->getEndLoc(), &f.end); }
  f.order = isa<CXXDestructorDecl>(Def) && GD.getDtorType() == Dtor_Deleting ? 2 : Def->isImplicit() || Def->isDefaulted() ? 1 : 0;
  f.inline_ = Def->isInlined() || Def->isTemplateInstantiation() || Def->isImplicit();
  if (auto *P = Def->getType()->getAs<FunctionProtoType>()) f.noexcept_ = P->canThrow() == CT_Cannot;
  Body b(*this, f);
  if (audit) { seen.clear(); written.clear(); declared.clear(); }      // each version of a function counts for itself
  b.run(GD);
  // The deleting destructor only calls the other one.
  if (audit && !(isa<CXXDestructorDecl>(Def) && GD.getDtorType() == Dtor_Deleting)) check(Def, f.body);
  U.fns.push_back(std::move(f));
  context = old;
}

/// Names that stand at the start of dotted names. No variable may have one of them.
void Unit::collectOuter(const DeclContext *DC) {
  for (auto *D : DC->decls()) {
    if (auto *L = dyn_cast<LinkageSpecDecl>(D)) { collectOuter(L); continue; }
    if (auto *N = dyn_cast<NamespaceDecl>(D)) {
      bool skip = N->isAnonymousNamespace() || N->isInline();
      for (auto &x : strip) skip |= x == N->getNameAsString();
      if (skip) collectOuter(N); else outer.insert(ident(N->getNameAsString()));
      continue;
    }
    if (auto *T = dyn_cast<ClassTemplateDecl>(D)) { outer.insert(ident(T->getNameAsString())); continue; }
    if (auto *T = dyn_cast<TagDecl>(D)) if (T->getIdentifier()) outer.insert(ident(T->getNameAsString()));
    if (auto *T = dyn_cast<TypedefNameDecl>(D)) if (T->getUnderlyingType()->getAsTagDecl()) outer.insert(ident(T->getNameAsString()));
    if (auto *F = dyn_cast<FunctionDecl>(D)) if (F->getIdentifier() && !isa<CXXMethodDecl>(F)) outer.insert(ident(F->getNameAsString()));
  }
}

void Unit::run() {
  while (!work.empty() || !later.empty()) {
    if (!work.empty()) { GlobalDecl GD = work.front(); work.pop_front(); function(GD); }
    else { auto g = later.front(); later.pop_front(); g(); }
  }
  std::stable_sort(vars.begin(), vars.end(), [](auto &a, auto &b) { return a.first < b.first; });
  for (auto &v : vars) U.vars.push_back(std::move(v.second));
}
