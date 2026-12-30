// The translator: `unit` turns one C++ file into a file for the second phase, `link` turns those into Blood files.
#include "emit.h"
#include "link.h"
#include "clang/AST/ASTConsumer.h"
#include "clang/Basic/Version.h"
#include "clang/AST/RecursiveASTVisitor.h"
#include "clang/Frontend/CompilerInstance.h"
#include "clang/Frontend/FrontendActions.h"
#include "clang/Tooling/CompilationDatabase.h"
#include "clang/Tooling/Tooling.h"
#include "clang/Frontend/TextDiagnosticPrinter.h"
#include "llvm/Support/Signals.h"
#include <algorithm>
#include <fstream>
#include <iostream>
#include <sstream>
#include <filesystem>
#include <spawn.h>
#include <sys/wait.h>
#include <unistd.h>

using namespace clang;

// Where Clang's own headers are.
#ifndef RESOURCES
#define RESOURCES "/usr/lib/clang/" CLANG_VERSION_MAJOR_STRING
#endif

namespace {
struct Options { bool audit = false; std::string out, root; std::vector<std::string> strip; std::vector<std::pair<std::string, std::string>> dirs; bool all = false; } opt;

/// Everything that a file defines itself. What it needs from headers follows from there.
struct Roots : RecursiveASTVisitor<Roots> {
  Unit &u;
  explicit Roots(Unit &u) : u(u) {}
  bool shouldVisitTemplateInstantiations() const { return false; }
  bool shouldVisitImplicitCode() const { return false; }
  bool here(SourceLocation L) { L = u.SM.getExpansionLoc(L); return u.SM.isInMainFile(L); }
  bool TraverseStmt(Stmt *) { return true; }
  /// `template class C<int>;` defines every member here, `template void C<int>::f();` and `template void f(int);` only that function.
  bool VisitClassTemplateDecl(ClassTemplateDecl *T) {
    if (T->isCanonicalDecl()) for (auto *S : T->specializations()) members(S->getDefinition(), S->getSpecializationKind() == TSK_ExplicitInstantiationDefinition);
    return true;
  }
  bool VisitFunctionTemplateDecl(FunctionTemplateDecl *T) {
    if (T->isCanonicalDecl()) for (auto *F : T->specializations()) if (F->getTemplateSpecializationKind() == TSK_ExplicitInstantiationDefinition) define(F);
    return true;
  }
  void members(const CXXRecordDecl *R, bool all) {
    if (!R) return;
    for (auto *D : R->decls()) {
      if (auto *T = dyn_cast<FunctionTemplateDecl>(D)) { for (auto *F : T->specializations()) if (F->getTemplateSpecializationKind() == TSK_ExplicitInstantiationDefinition) define(F); }
      else if (auto *F = dyn_cast<FunctionDecl>(D)) { if (all || F->getTemplateSpecializationKind() == TSK_ExplicitInstantiationDefinition) define(F); }
      else if (auto *K = dyn_cast<CXXRecordDecl>(D)) { if (!K->isInjectedClassName() && K->isThisDeclarationADefinition()) members(K, all || K->getTemplateSpecializationKind() == TSK_ExplicitInstantiationDefinition); }
      else if (auto *V = dyn_cast<VarDecl>(D)) if (V->getDefinition() && (all || V->getTemplateSpecializationKind() == TSK_ExplicitInstantiationDefinition)) { V = V->getDefinition(); u.later.push_back([&u = u, V] { u.global(V); }); }
    }
  }
  void define(FunctionDecl *F) {
    const FunctionDecl *Def = nullptr;
    if (F->isDependentContext() || F->isDeleted() || !F->isDefined(Def) || !Def->hasBody()) return;
    if (auto *D = dyn_cast<CXXDestructorDecl>(F)) u.sym(GlobalDecl(D, Dtor_Complete));
    else if (auto *K = dyn_cast<CXXConstructorDecl>(F)) u.sym(GlobalDecl(K, Ctor_Complete));
    else u.sym(F);
  }
  bool VisitFunctionDecl(FunctionDecl *F) {
    if (F->isDependentContext() || F->getDescribedFunctionTemplate() || !F->isThisDeclarationADefinition() || F->isDeleted()) return true;
    // Functions of headers too when they are not inline: this file is the one that defines them.
    if (!here(F->getLocation()) && !u.C.DeclMustBeEmitted(F)) return true;
    if (F->isDefaulted() && !F->hasBody()) return true;
    if (auto *M = dyn_cast<CXXMethodDecl>(F)) if (M->getParent()->isLambda()) return true;
    if (auto *D = dyn_cast<CXXDestructorDecl>(F)) u.sym(GlobalDecl(D, Dtor_Complete));
    else if (auto *K = dyn_cast<CXXConstructorDecl>(F)) u.sym(GlobalDecl(K, Ctor_Complete));
    else u.sym(F);
    return true;
  }
  bool VisitVarDecl(VarDecl *V) {
    if (!V->hasGlobalStorage() || V->isStaticLocal() || V->getDeclContext()->isDependentContext() || isa<VarTemplateSpecializationDecl>(V) || V->getDescribedVarTemplate()) return true;
    if (V->isThisDeclarationADefinition() != VarDecl::Definition && V->isThisDeclarationADefinition() != VarDecl::TentativeDefinition) return true;
    if (V->isInvalidDecl()) return true;
    // Variables of headers too when their initialization or destruction does something: nobody has to name them.
    if (!here(V->getLocation()) && !u.C.DeclMustBeEmitted(V)) return true;
    u.rank.emplace(V, u.rank.size());
    u.later.push_back([&u = u, V] { u.global(V); });
    return true;
  }
};

/// `__LINE__` in the text of a macro that is used over several lines: GCC gives the line where the use begins, Clang the one
/// where it ends. The originals are compiled with GCC.
struct Lines : RecursiveASTVisitor<Lines> {
  ASTContext &C;
  explicit Lines(ASTContext &C) : C(C) {}
  bool shouldVisitTemplateInstantiations() const { return true; }
  bool shouldVisitImplicitCode() const { return true; }
  bool VisitIntegerLiteral(IntegerLiteral *I) {
    auto &SM = C.getSourceManager();
    SourceLocation L = I->getLocation();
    while (L.isMacroID() && SM.isMacroArgExpansion(L)) L = SM.getImmediateSpellingLoc(L);
    if (!L.isMacroID() || !SM.isWrittenInScratchSpace(SM.getSpellingLoc(L))) return true;
    L = SM.getImmediateExpansionRange(L).getBegin();
    if (!StringRef(SM.getCharacterData(SM.getSpellingLoc(L))).starts_with("__LINE__")) return true;
    I->setValue(C, llvm::APInt(C.getIntWidth(I->getType()), SM.getPresumedLoc(SM.getFileLoc(L)).getLine()));
    return true;
  }
};

struct Consumer : ASTConsumer {
  CompilerInstance &CI;
  explicit Consumer(CompilerInstance &CI) : CI(CI) {}
  void HandleTranslationUnit(ASTContext &C) override {
    if (CI.getDiagnostics().hasErrorOccurred()) { std::cerr << "errors, nothing translated" << std::endl; std::_Exit(2); }
    Lines(C).TraverseDecl(C.getTranslationUnitDecl());
    std::unique_ptr<ItaniumMangleContext> MC(ItaniumMangleContext::create(C, CI.getDiagnostics()));
    ir::Unit U;
    // The names of types come from a second one, so that they do not change the numbers that lambdas get in the names of functions.
    std::unique_ptr<ItaniumMangleContext> TC(ItaniumMangleContext::create(C, CI.getDiagnostics()));
    Unit u(C, *MC, U);
    u.TC = TC.get();
    u.root = opt.root;
    u.strip = opt.strip;
    u.dirs = opt.dirs;
    auto FE = C.getSourceManager().getFileEntryRefForID(C.getSourceManager().getMainFileID());
    U.tu = u.where(C.getSourceManager().getLocForStartOfFile(C.getSourceManager().getMainFileID()), nullptr);
    (void)FE;
    u.collectOuter(C.getTranslationUnitDecl());
    Roots(u).TraverseDecl(C.getTranslationUnitDecl());
    u.audit = opt.audit;
    if (const char *l = getenv("TRANSLATOR_LOSE")) { std::string s = l; size_t c = s.find(':'); u.loses = s.substr(0, c); u.loseAt = c == std::string::npos ? 1 : atoi(s.c_str() + c + 1); }
    u.run();
    if (opt.audit) { std::ofstream t(opt.out + ".audit"); for (auto &p : u.tally) t << p.second << "\t" << p.first << "\n"; }
    ir::Out o;
    ir::write(U, o);
    std::ofstream f(opt.out, std::ios::binary);
    f << o.s;
    f.close();
    if (!f) { std::cerr << "cannot write " << opt.out << std::endl; std::_Exit(2); }
  }
};
struct Action : ASTFrontendAction {
  std::unique_ptr<ASTConsumer> CreateASTConsumer(CompilerInstance &CI, StringRef) override { return std::make_unique<Consumer>(CI); }
  bool BeginInvocation(CompilerInstance &CI) override { CI.getLangOpts().CommentOpts.ParseAllComments = true; CI.getFrontendOpts().SkipFunctionBodies = false; return true; }
};
} // namespace

/// Does everything for one program: the first phase for each file, several at a time, then the second.
/// The configuration has a word and a value on each line; its paths start where it lies.
static int translate(const char *self, const std::vector<std::string> &a) {
  if (a.size() < 3) { std::cerr << "usage: translator all CONFIG SOURCES BUILD-DIRECTORY [JOBS]" << std::endl; return 2; }
  namespace fs = std::filesystem;
  fs::path here = fs::absolute(a[0]).parent_path(), src = fs::canonical(a[1]), tmp = fs::absolute(a[2]);
  unsigned jobs = a.size() > 3 ? std::stoul(a[3]) : 4;
  fs::create_directories(tmp);
  std::ifstream in(a[0]);
  if (!in) { std::cerr << "cannot read " << a[0] << std::endl; return 2; }
  std::vector<std::string> owns, files, flags, unit, last = {"--source", "=" + src.string() + "/", "--absent", (tmp / "absent.txt").string(), "--names", (tmp / "names.txt").string()};
  std::string l, out = here.string(), as;
  // TRANSLATOR_AUDIT=1: counts in the build directory what became of each assignment and statement, see audit.cpp.
  if (getenv("TRANSLATOR_AUDIT")) unit.push_back("--audit");
  while (std::getline(in, l)) {
    std::istringstream w(l);
    std::string k, v;
    if (!(w >> k) || k[0] == '#') continue;
    std::getline(w >> std::ws, v);
    if (k == "file") files.push_back(v);
    else if (k == "extra") files.push_back("/" + fs::canonical(here / v).string());
    else if (k == "files") { std::ifstream f(here / v); while (std::getline(f, v)) if (!v.empty() && v[0] != '#') files.push_back(v); }
    else if (k == "flag") flags.push_back(v);
    else if (k == "include") flags.push_back("-I" + (src / v).string());
    else if (k == "own") { std::string h = fs::canonical(here / v).string() + "/"; owns.push_back(h); flags.push_back("-I" + h); unit.push_back("--dir"); unit.push_back(h + "=" + v + "/"); last.push_back("--source"); last.push_back(v + "/=" + h); }
    else if (k == "strip") { unit.push_back("--strip"); unit.push_back(v); }
    else if (k == "headers") { std::string h = fs::canonical(here / v).string() + "/"; flags.push_back("-isystem"); flags.push_back(h); unit.push_back("--dir"); unit.push_back(h + "=cxx/"); last.push_back("--source"); last.push_back("cxx/=" + h); }
    else if (k == "runtime") { last.push_back("--runtime"); last.push_back((here / v).string()); }
    // A file with one function on each line that other programs call: its name here and there.
    else if (k == "exports") { std::ifstream f(here / v); std::string n, m; while (std::getline(f, v)) if (!v.empty() && v[0] != '#') { std::istringstream x(v); x >> n >> m; last.push_back("--export"); last.push_back(n); last.push_back(m); } }
    else if (k == "namespace" || k == "program" || k == "stops" || k == "counts" || k == "instead" || k == "escaped" || k == "system") { last.push_back("--" + k); last.push_back(v); }
    else if (k == "out") out = (here / v).string();
    // What the original has in `__FILE__` in front of the name.
    else if (k == "files-as") as = v;
    else { std::cerr << "unknown word in the configuration: " << k << std::endl; return 2; }
  }
  std::vector<std::string> units;
  size_t next = 0, running = 0;
  bool bad = false;
  while (next < files.size() || running) {
    if (next < files.size() && running < jobs) {
      std::string f = files[next++], u = f;
      // Files of our own that belong to every program.
      std::string dir;
      if (f[0] == '/') { f = f.substr(1); u = "lib_" + fs::path(f).filename().string(); dir = fs::path(f).parent_path().string() + "/"; }
      for (char &c : u) if (c == '/') c = '_';
      u = (tmp / (u + ".unit")).string();
      if (std::find(units.begin(), units.end(), u) != units.end()) { std::cerr << "two source files would share " << u << std::endl; return 1; }
      units.push_back(u);
      std::vector<std::string> c = {self, "unit", "-o", u, "--root", src.string() + "/"};
      c.insert(c.end(), unit.begin(), unit.end());
      if (!dir.empty()) { c.push_back("--dir"); c.push_back(dir + "=cxx/lib/"); last.insert(last.begin(), {"--source", "cxx/lib/=" + dir}); }
      for (const char *x : {"--", "-nostdinc++", "-Wno-everything"}) c.push_back(x);
      bool plainC = f.size() > 2 && f.compare(f.size() - 2, 2, ".c") == 0;
      // `__FILE__`. The proof manager compiles LS4's file in C where it lies, with `cc -c aiger.c`.
      c.push_back("-fmacro-prefix-map=" + (plainC && dir.empty() ? (src / f).parent_path() : src).string() + "/=" + as);
      // A source file that lies in a directory of our own under the same name takes the place of the original one, as headers do.
      std::string at = dir.empty() ? (src / f).string() : f;
      if (dir.empty()) for (auto &h : owns) if (fs::exists(h + f)) { at = h + f; c.push_back("-fmacro-prefix-map=" + h + "=" + as); }
      if (plainC) c.insert(c.end(), {"-x", "c", "-std=gnu11"});
      for (auto &x : flags) if (!plainC || x.compare(0, 5, "-std=") != 0) c.push_back(x);
      c.push_back(at);
      std::vector<char *> v;
      for (auto &x : c) v.push_back(const_cast<char *>(x.c_str()));
      v.push_back(nullptr);
      pid_t p;
      if (posix_spawn(&p, "/proc/self/exe", nullptr, nullptr, v.data(), environ) != 0) { std::cerr << "cannot start another process" << std::endl; return 1; }
      running++;
      continue;
    }
    int st;
    if (wait(&st) > 0) { running--; if (st) bad = true; }
  }
  if (bad) { std::cerr << "a file could not be translated" << std::endl; return 1; }
  last.insert(last.end(), {"-o", out});
  last.insert(last.end(), units.begin(), units.end());
  return link(last);
}

int main(int argc, char **argv) {
  llvm::sys::PrintStackTraceOnErrorSignal(argv[0]);
  std::vector<std::string> a(argv + 1, argv + argc);
  if (!a.empty() && a[0] == "all") return translate(argv[0], std::vector<std::string>(a.begin() + 1, a.end()));
  if (a.empty()) { std::cerr << "usage: translator all CONFIG SOURCES BUILD-DIRECTORY [JOBS]\n       translator unit -o FILE [--root DIR] [--strip NAMESPACE] [--dir DIR=NAME] -- CLANG ARGUMENTS\n       translator link ..." << std::endl; return 2; }
  if (a[0] == "link") return link(std::vector<std::string>(a.begin() + 1, a.end()));
  size_t i = 1;
  for (; i < a.size() && a[i] != "--"; i++) {
    if (a[i] == "-o") opt.out = a[++i];
    else if (a[i] == "--root") opt.root = a[++i];
    else if (a[i] == "--strip") opt.strip.push_back(a[++i]);
    else if (a[i] == "--audit") opt.audit = true;
    else if (a[i] == "--dir") { std::string d = a[++i]; size_t e = d.find('='); opt.dirs.push_back({d.substr(0, e), d.substr(e + 1)}); }
    else { std::cerr << "unknown option " << a[i] << std::endl; return 2; }
  }
  std::vector<std::string> args = {"clang", "-resource-dir", RESOURCES};
  for (i++; i < a.size(); i++) args.push_back(a[i]);
  args.push_back("-fsyntax-only");
  llvm::IntrusiveRefCntPtr<FileManager> FM(new FileManager(FileSystemOptions()));
  tooling::ToolInvocation inv(args, std::make_unique<Action>(), FM.get());
  return inv.run() ? 0 : 1;
}
