// From the typed syntax tree of one C++ file to the text of Blood functions.
#pragma once
#include "ir.h"
#include "clang/AST/ASTContext.h"
#include "clang/AST/CXXInheritance.h"
#include "clang/AST/DeclCXX.h"
#include "clang/AST/DeclTemplate.h"
#include "clang/AST/ExprCXX.h"
#include "clang/AST/GlobalDecl.h"
#include "clang/AST/Mangle.h"
#include "clang/AST/RecordLayout.h"
#include "clang/AST/StmtCXX.h"
#include "clang/AST/VTableBuilder.h"
#include "clang/Basic/SourceManager.h"
#include "llvm/ADT/DenseMap.h"
#include "llvm/ADT/DenseSet.h"
#include "llvm/ADT/SmallVector.h"
#include <deque>
#include <functional>
#include <optional>
#include <set>
#include <string>

using clang::ASTContext;
using clang::CXXConstructorDecl;
using clang::CXXDestructorDecl;
using clang::CXXMethodDecl;
using clang::CXXRecordDecl;
using clang::Expr;
using clang::FieldDecl;
using clang::FunctionDecl;
using clang::GlobalDecl;
using clang::QualType;
using clang::SourceLocation;
using clang::Stmt;
using clang::VarDecl;

/// What evaluating an expression does to others around it.
struct Fx {
  bool rd = false, wr = false;                 // memory
  llvm::SmallVector<const void *, 2> r, w;     // variables that are not in memory
  Fx &operator|=(const Fx &o) {
    rd |= o.rd; wr |= o.wr;
    r.append(o.r.begin(), o.r.end()); w.append(o.w.begin(), o.w.end());
    return *this;
  }
  bool none() const { return !rd && !wr && r.empty() && w.empty(); }
};

// How tightly a piece of Blood text binds.
enum { P_BLOCK = 0, P_OR = 10, P_AND = 20, P_EQ = 30, P_REL = 35, P_BOR = 40, P_XOR = 45, P_BAND = 50, P_SHIFT = 60, P_ADD = 70, P_MUL = 80, P_UNARY = 90, P_ATOM = 100 };

/// A value: Blood text, its type, how it binds, what it does.
struct Val {
  std::string s, ty;
  int p = P_ATOM;
  Fx fx;
  bool lit = false;       // a number without a type of its own
  uint64_t n = 0;         // that number, extended to 64 bits
  std::string at(int min) const { return p < min ? "(" + s + ")" : s; }
};

/// A place: a variable, an address, or bits at an address.
struct LV {
  enum Kind { Reg, Mem, Bits } k = Mem;
  Val a;                  // the variable's text, or the address
  const void *var = nullptr;
  const FieldDecl *bit = nullptr;
  bool pack = false;
};

/// How objects of a class appear outside of memory.
struct ClassRepr {
  int kind = 0;           // 0: only in memory, 1: as their single scalar, 2: as a struct
  QualType leaf;
  const FieldDecl *field = nullptr;
};

/// What the translation knows about a function that can work without memory.
struct Pure { bool pure = false, mutThis = false, self = false; };

/// Whether a function belongs to an object. The definition of a static method outside of its class does not say `static`.
inline bool hasThis(const clang::FunctionDecl *F) { auto *M = llvm::dyn_cast<clang::CXXMethodDecl>(F); return M && !M->isStatic(); }

class Unit;

/// One TU.
class Unit {
public:
  ASTContext &C;
  clang::SourceManager &SM;
  clang::ItaniumMangleContext &MC;
  clang::ItaniumVTableContext &VT;
  ir::Unit &U;
  std::string root;                 // paths are relative to it
  std::vector<std::string> strip;   // namespaces that names leave out
  std::vector<std::pair<std::string, std::string>> dirs;   // other source directories and how to show them

  Unit(ASTContext &C, clang::ItaniumMangleContext &MC, ir::Unit &U)
      : C(C), SM(C.getSourceManager()), MC(MC), VT(*static_cast<clang::ItaniumVTableContext *>(C.getVTableContext())), U(U) {}

  // Tables, numbered on first use.
  std::map<std::string, int> symIdx, strIdx, constIdx, typeIdx, ftypeIdx;
  llvm::DenseMap<const CXXRecordDecl *, int> recIdx;
  llvm::DenseMap<const clang::RecordDecl *, int> crecIdx;
  std::map<std::string, int> recKey;
  std::deque<GlobalDecl> work;
  std::set<std::string> done;
  std::deque<std::function<void()>> later;
  std::map<const VarDecl *, size_t> rank;           // variables of the file in the order of their definitions
  std::vector<std::pair<size_t, ir::Var>> vars;     // with what they are sorted by

  int sym(GlobalDecl GD);                       // registers it, and queues its body if there is one here
  int symVar(const VarDecl *V);
  int str(const std::string &bytes);
  int rec(const clang::RecordDecl *RD);
  int typeId(QualType T);
  /// The type of a function that is called through a pointer. A method gets its object first.
  int ftype(QualType T, bool method = false);
  void signature(const clang::FunctionProtoType *P, std::vector<std::string> &ps, std::string &r);
  int constant(const clang::ValueDecl *D, const std::string &value, const std::string &ty);
  std::string anyClass(const clang::RecordDecl *RD) { return std::string(1, ir::OPEN) + "K" + std::to_string(rec(RD)) + ir::CLOSE; }

  // Types.
  bool isMem(QualType T);                       // a class or array that lives in memory only
  std::string bty(QualType T);                  // type in Blood of anything else
  std::string scalarName(QualType T);           // u32, i8, ...
  const ClassRepr &repr(const clang::RecordDecl *RD);
  uint64_t size(QualType T) { return C.getTypeSizeInChars(T).getQuantity(); }
  uint64_t alignOf(QualType T) { return C.getTypeAlignInChars(T).getQuantity(); }
  std::string zero(QualType T);
  bool destructible(QualType T);                // destroying it does something

  // Names.
  std::string ident(const std::string &s);
  std::string idType(QualType T);
  std::string idRecord(const clang::RecordDecl *RD);
  std::string idArgs(llvm::ArrayRef<clang::TemplateArgument> A);
  std::string scopeOf(const clang::DeclContext *DC);
  std::string idFunction(const FunctionDecl *F);
  std::string where(SourceLocation L, uint32_t *offset);
  std::string mangled(GlobalDecl GD);

  // Functions without memory.
  llvm::DenseMap<const FunctionDecl *, Pure> pures;
  llvm::DenseSet<const FunctionDecl *> asking;
  const Pure &pure(const FunctionDecl *F);
  bool readOnlyParam(const FunctionDecl *F, unsigned i, int depth = 0);
  llvm::DenseMap<const clang::ParmVarDecl *, int> roParam;

  void global(const VarDecl *V);
  void function(GlobalDecl GD);
  void run();
  std::set<std::string> outer;
  void collectOuter(const clang::DeclContext *DC);
  bool constBytes(const clang::APValue &V, QualType T, uint64_t at, ir::Var &out);
  bool constInit(const VarDecl *V, ir::Var &v);     // whether its value is known before the program runs
  int guard(const VarDecl *V);
  void vtable(const CXXRecordDecl *R);
  llvm::DenseMap<const CXXMethodDecl *, const clang::LambdaExpr *> lambdas;
  llvm::DenseMap<const CXXRecordDecl *, int> lambdaNo;
  llvm::DenseMap<const clang::Decl *, int> anonNo;

  [[noreturn]] void fail(SourceLocation L, const std::string &why);
  std::string context;    // what is being translated, for messages
};

/// The body of one function.
class Body {
public:
  Unit &u;
  ASTContext &C;
  ir::Fn &f;
  const FunctionDecl *F = nullptr;
  bool value = false;       // a function without memory
  bool ctor = false;
  Pure pure;

  Body(Unit &u, ir::Fn &f) : u(u), C(u.C), f(f) {}

  // ---- text
  std::vector<std::string> lines;
  int ind = 1;
  void line(const std::string &s);
  std::vector<std::string> capture(const std::function<void()> &g);
  int ids = 0;
  std::string fresh(const char *prefix) { return prefix + std::to_string(++ids); }

  // ---- memory for locals
  uint64_t cur = 0, top = 0;
  std::string slot(uint64_t size, uint64_t align);
  static std::string plus(const std::string &a, uint64_t k) { return k ? a + " + " + std::to_string(k) : a; }

  // ---- order of evaluation
  struct Region { std::vector<std::string> pre; size_t base = 0; Region *outer = nullptr; Fx fx; };
  struct Full { Region top; bool scope = false; uint64_t mark = 0; std::vector<std::string> after; Full *outer = nullptr; Region *save = nullptr; std::vector<Val *> pendSave; };
  Region *region = nullptr;
  Full *full = nullptr;
  std::vector<Val *> pend;
  struct Pend {
    Body &b; size_t n;
    Pend(Body &b, Val &v) : b(b), n(b.pend.size()) { b.pend.push_back(&v); }
    ~Pend() { b.pend.resize(n); }
  };
  static bool clash(const Fx &a, const Fx &b);
  static bool clashReg(const Fx &a, const Fx &b);
  void hoist(const std::string &line, const Fx &fx);
  void spill(size_t i);
  void spill(Val &v);
  void settle(Val &v);           // makes its text cheap and safe to repeat
  Val inner(const std::function<Val()> &g);
  std::vector<std::string> innerStmts(const std::function<void()> &g, Fx &fx);
  static std::string block(const std::vector<std::string> &pre, const std::string &v);
  static std::string nest(const std::string &head, const std::vector<std::string> &body, const std::string &tail);
  void begin(Full &x);
  void end(Full &x);             // prints what stands before the value, in braces if needed
  void cleanup(const std::string &call);

  // ---- values
  Val atom(const std::string &s, const std::string &ty) { Val v; v.s = s; v.ty = ty; return v; }
  Val number(const llvm::APSInt &v, QualType T);
  Val number(uint64_t v) { Val r = atom(std::to_string(v), "u64"); r.lit = true; r.n = v; return r; }
  std::string typed(const Val &v);
  Val add(Val a, Val b);
  Val add(Val a, uint64_t k) { return k ? add(std::move(a), number(k)) : a; }
  Val bin(const char *op, int prec, Val a, Val b, const std::string &ty);
  Val conv(Val v, const std::string &to, const std::string &from);
  Val rv(const Expr *E);
  Val plainValue(const Expr *E);
  Val truth(const Expr *E);
  Val rvCast(const clang::CastExpr *E);
  Val rvUnary(const clang::UnaryOperator *E);
  Val rvBinary(const clang::BinaryOperator *E);
  LV lv(const Expr *E);
  LV lvCast(const clang::CastExpr *E);
  Val addr(const Expr *E);       // address of a glvalue, or of a copy if it has none
  Val load(const LV &l, QualType T);
  void store(const LV &l, Val v, QualType T);
  Val loadAt(Val a, QualType T);
  void agg(const Expr *E, const std::string &dest);
  void init(const Expr *E, QualType T, Val dest);   // initializes the memory at `dest`
  void copy(const std::string &dest, Val src, QualType T);
  void zeroAt(const std::string &dest, QualType T);
  std::string tmp(const Expr *E, bool extended = false);   // a temporary object in memory
  void effect(const Expr *E);
  LV incdec(const clang::UnaryOperator *E);
  LV assign(const clang::BinaryOperator *E);
  LV compound(const clang::CompoundAssignOperator *E);
  Val arith(clang::BinaryOperatorKind op, Val a, Val b, QualType T, SourceLocation L);
  Val call(const clang::CallExpr *E, const std::string &dest);
  Val invoke(GlobalDecl GD, Val *self, std::vector<std::pair<const Expr *, QualType>> args, const std::string &dest, QualType ret, bool virt, bool variadic, SourceLocation L, unsigned fixed);
  Val valueCall(const FunctionDecl *FD, const Expr *self, bool arrow, llvm::ArrayRef<const Expr *> args);
  Val builtin(const clang::CallExpr *E, unsigned id);
  Val construct(const clang::CXXConstructExpr *E);          // of a class that has a value
  void constructAt(const clang::CXXConstructExpr *E, const std::string &dest);
  Val newExpr(const clang::CXXNewExpr *E);
  void deleteExpr(const clang::CXXDeleteExpr *E);
  void throwExpr(const clang::CXXThrowExpr *E);
  void lambda(const clang::LambdaExpr *E, const std::string &dest);
  void initList(const clang::InitListExpr *E, const std::string &dest);
  Val dynamicCast(const clang::CXXDynamicCastExpr *E, Val p);
  Val baseCast(Val p, const clang::CastExpr *E, bool ptr, bool down);
  std::string destroy(QualType T, const std::string &addr);
  Val runtime(const std::string &name, std::vector<Val> args, const std::string &ty, bool rd, bool wr);
  static std::string mark(char k, const std::string &payload, const std::vector<std::string> &args = {});
  /// An operation of the memory, such as `mem.u32(a)`. The linker writes it, because only it knows which operands change memory.
  static std::string memory(const std::string &op, const std::vector<std::string> &args) { return mark('M', op, args); }
  /// `c ? x : throw e`: throws first if it has to. Gives back the other side, or null if none throws.
  const Expr *throwSide(const clang::AbstractConditionalOperator *E);
  Val conditional(const clang::AbstractConditionalOperator *E);
  QualType typeOf(const Expr *E) { return E->getType(); }
  Val sizeOf(QualType T);
  Val fieldOffset(const FieldDecl *FD);
  const VarDecl *constVar(const Expr *E, clang::APValue &v);
  void reads() { f.mem |= ir::MEM_READ; }
  void writes() { f.mem |= ir::MEM_READ | ir::MEM_WRITE; }
  llvm::DenseMap<const clang::OpaqueValueExpr *, LV> opaque;
  llvm::DenseMap<const clang::OpaqueValueExpr *, Val> opaqueVal;
  std::vector<std::string> loopIndex;

  // ---- variables
  struct Local { std::string name; enum { Reg, Addr, Ref } k = Reg; };
  llvm::DenseMap<const clang::ValueDecl *, Local> locals;
  llvm::DenseSet<const clang::ValueDecl *> taken, assigned, hoisted;
  std::set<std::string> used;
  llvm::DenseMap<const clang::ValueDecl *, FieldDecl *> captures;
  FieldDecl *thisCapture = nullptr;
  llvm::DenseMap<const VarDecl *, std::string> nrvoFlags;
  std::string local(const std::string &n);
  void declare(const VarDecl *V);
  /// A variable with a destructor that several parts of a scope use: whether it is there, and how it goes.
  struct Flagged { int part; std::string on, destroy; };
  std::vector<Flagged> share(const std::vector<std::vector<const Stmt *>> &parts);
  /// For variables whose destructor is not a `defer` of its own: what to do when they are there.
  llvm::DenseMap<const VarDecl *, std::string> flagOf;
  void group(const clang::CompoundStmt *S);
  int cleanups = 0;

  // ---- statements
  struct Level { const Stmt *brk = nullptr, *cont = nullptr; const Stmt *labels = nullptr; std::function<void()> update; std::set<int> pending; std::map<const clang::LabelDecl *, int> targets; std::string pc; std::vector<Flagged> flags; };
  struct Jump { const void *target; int kind; int code; };   // kind 0: break, 1: continue, 2: goto
  std::vector<Level> levels;
  std::vector<Jump> jumps;
  bool usesJump = false;
  llvm::DenseSet<const Stmt *> tails;
  void stmt(const Stmt *S);
  void scoped(const Stmt *S);
  void compound(const clang::CompoundStmt *S);
  void ifStmt(const clang::IfStmt *S, const std::string &prefix);
  void whileStmt(const clang::WhileStmt *S);
  void doStmt(const clang::DoStmt *S);
  void forStmt(const clang::ForStmt *S);
  void rangeFor(const clang::CXXForRangeStmt *S);
  void loopBody(const Stmt *S, const Stmt *body, const std::function<void()> &update);
  void switchStmt(const clang::SwitchStmt *S);
  void returnStmt(const clang::ReturnStmt *S);
  void tryStmt(const clang::CXXTryStmt *S);
  void once(Level l, const std::function<bool()> &code);
  void jump(const void *target, int kind);
  void after();
  void leave(size_t level, int kind);
  std::set<int> pendingOf;       // jumps through the loop that was just written
  llvm::DenseMap<const Stmt *, const Stmt *> breakOf;
  void targets(const Stmt *S, const Stmt *brk, const Stmt *cont);
  std::set<const clang::LabelDecl *> lone;   // labels of a `return` that is not in a block
  void tailBreaks(const Stmt *S, const Stmt *T, llvm::DenseSet<const Stmt *> &r);
  int breaksTo(const Stmt *in, const Stmt *t);
  std::string cond(const Expr *E, bool loop, bool number = false);
  bool completes(const Stmt *S);
  bool ends(const Stmt *S);
  bool jumpsTo(const Stmt *in, const Stmt *t, bool cont);
  static bool isTrue(const Expr *E, ASTContext &C);
  std::string head(const Stmt *S);

  // ---- comments
  clang::FileID commentFile;
  unsigned cpos = 0;
  bool haveComments = false;
  void comments(SourceLocation upTo);
  void trailing(SourceLocation after, size_t before);

  // ---- whole functions
  void run(GlobalDecl GD);
  void params();
  void constructorInits(const CXXConstructorDecl *D);
  void destructorParts(const CXXDestructorDecl *D);
  void invoker(const CXXMethodDecl *M);
  void finish();
  void setVptrs(const CXXRecordDecl *RD);
  void globalInit(const VarDecl *V);
  std::string thisPtr() { return "this"; }
};
