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
  bool quiet = false;                          // `wr` only stands for calls of functions that change nothing, see Unit::quiet
  llvm::SmallVector<const void *, 2> r, w;     // variables that are not in memory
  void write() { wr = true; quiet = false; }
  bool changes() const { return wr && !quiet; }
  /// Whether something is changed. An expression that only reads can go when nobody wants its value.
  bool acts() const { return changes() || !w.empty(); }
  void touch() { rd = true; write(); }
  Fx &operator|=(const Fx &o) {
    quiet = (wr || o.wr) && (!wr || quiet) && (!o.wr || o.quiet);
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
  bool raw = false;       // a floating point number without a type of its own
  bool late = false;      // a variable that is read when the call or sum it stands in is done, see Body::operand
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

/// In which order the object and the arguments of a call are evaluated. C++ leaves most of it open, and it shows when two of
/// them change something. The originals are compiled with GCC, so this is what GCC does.
enum class Order {
  Method,      // `x.f(a, b)`, `T(a, b)`, `f(a, b)`: the object, then the arguments from right to left
  Right,       // `x + y`: from right to left
  Left,        // `x[y]`, `x << y`, `T{a, b}`: from left to right, as C++17 says
  Assign       // `x = y`, `x += y`: the right side first, as C++17 says
};
Order orderOf(const clang::CallExpr *E);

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
  clang::ItaniumMangleContext *TC = nullptr;   // for the names of types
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
  ClassRepr repr(const clang::RecordDecl *RD);
  /// Whether copying, assigning and destroying an object is nothing but copying its bytes. In GCC's library `std::pair` assigns its parts one
  /// after the other, so C++ does not count it, nor a class with a pair in it, as one that can be copied as bytes; Z3's vectors ask for that.
  bool plain(const clang::CXXRecordDecl *RD);
  bool plainAssign(const clang::CXXMethodDecl *M);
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
  std::string typeText(QualType T);
  std::string typeKey(QualType T);
  bool named(QualType T);
  std::map<std::string, std::string> places;
  std::string where(SourceLocation L, uint32_t *offset);
  std::string mangled(GlobalDecl GD);
  bool alike(const clang::Decl *D);
  std::map<const clang::Decl *, bool> likes;

  // Functions without memory.
  llvm::DenseMap<const FunctionDecl *, Pure> pures;
  llvm::DenseSet<const FunctionDecl *> asking;
  Pure pure(const FunctionDecl *F);
  llvm::DenseMap<const FunctionDecl *, bool> quiets;
  /// Whether a function changes nothing: no memory, no variable but its own.
  bool quiet(const FunctionDecl *F);
  int dispatcher(const clang::CXXMethodDecl *M);
  bool reads(const Stmt *S);
  bool canHold(const CXXRecordDecl *R, QualType T);
  bool sameClass(const clang::RecordDecl *R, const llvm::DenseSet<const FieldDecl *> &fields);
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

  // With `--audit` each assignment leaves an invisible mark in the text, and audit.cpp looks for the ones without.
  bool audit = false;
  llvm::DenseMap<const Stmt *, int> marks;
  int markOf(const Stmt *S) { return marks.try_emplace(S, marks.size() + 1).first->second; }
  llvm::DenseMap<const Stmt *, int> written;       // how many lines came out of a statement
  llvm::DenseSet<const VarDecl *> declared;
  llvm::DenseSet<const Stmt *> seen;               // expressions that the translation came to
  void see(const Stmt *S) { if (audit) seen.insert(S); }
  /// Notes that an expression without any effect is left out, because nobody looks at its value.
  void drop(const Stmt *S);
  /// TRANSLATOR_LOSE=call:3 forgets the third call that somebody looks at, and so on for the other kinds, as if the tree had
  /// been read wrongly. This is there to show that the counts find such a loss.
  std::string loses;
  int loseAt = 0;
  const Stmt *forgotten = nullptr;
  bool lose(const Stmt *S, const char *kind);
  std::map<std::string, long> tally;
  void check(const FunctionDecl *F, const std::string &body);
  void check(const VarDecl *V, const std::string &body);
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
  std::string fresh(const char *prefix) { std::string s; do s = prefix + std::to_string(++ids); while (u.outer.count(s)); return s; }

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
  /// Variables that are not in memory and that a handler around this place can see. A call that may throw counts as if it reads them all: a
  /// change that comes before it in C++ has to be there when it throws, and one that comes after it must not.
  llvm::SmallVector<const void *, 8> seen;
  void calls(Fx &fx) { fx.touch(); fx.r.append(seen.begin(), seen.end()); }
  void spill(size_t i);
  void spill(Val &v);
  void settle(Val &v);           // makes its text cheap and safe to repeat
  void apart(Val &a, Val &b);    // `a` is evaluated before `b`: neither may change a variable that the other reads
  /// Operands that are evaluated in another order than the text has them.
  struct Operands {
    Body &b;
    size_t base;
    std::vector<Val> v;          // in the order of the text
    std::vector<size_t> turn;    // in the order of their evaluation
    Operands(Body &b, size_t n) : b(b), base(b.pend.size()), v(n) {}
    ~Operands() { close(); }
    void put(size_t i, Val x);
    void done();                 // everything is evaluated
    void close() { b.pend.resize(std::min(base, b.pend.size())); }
    /// What writes memory comes before everything that is not evaluated yet, except the operand `but`.
    void write(size_t but);
  };
  /// Calls `f` for the object, which is -1, and for each argument in the order of their evaluation.
  static void inOrder(Order o, int n, const std::function<void(int)> &f);
  /// A call that is assigned as it is, `*p = f(x)`: GCC evaluates `x`, then the place on the left, then it calls `f`. This evaluates the place.
  std::function<void()> between;
  const clang::CallExpr *callOf(const Expr *E);
  const Expr *valueOf(const Expr *E, bool act);      // the value behind casts, `std::move` and commas, or null
  const Expr *chosen(const Expr *E);                 // the side of a `?:` whose condition is known, or null: GCC forgets the other one before it looks at the order
  static bool isChoice(const Expr *E);               // `c ? x : y`, also behind a comma: GCC evaluates the right side of an assignment to it first
  static const Expr *folded(const Expr *E);          // the argument of `std::move` and the like, which are no calls for GCC when it optimizes
  bool padded(QualType T);                           // whether something else may lie in the last bytes of an object
  bool lateList = false;                             // the list that is evaluated next is assigned: its variables are read when all of it is evaluated
  void placed(LV &l, const Expr *E);                 // the place on the left of an assignment, when it is evaluated before the right side
  Val inner(const std::function<Val()> &g);
  std::vector<std::string> innerStmts(const std::function<void()> &g, Fx &fx);
  static std::string block(const std::vector<std::string> &pre, const std::string &v);
  static std::string nest(const std::string &head, const std::vector<std::string> &body, const std::string &tail);
  void begin(Full &x);
  void end(Full &x);             // prints what stands before the value, in braces if needed
  void cleanup(const std::string &call);
  void guard(size_t from, const std::string &undo);
  /// The parts of an object that is being built, one after the other. When building one fails, those before it are destroyed.
  struct Parts {
    Body &b;
    std::vector<std::pair<size_t, std::string>> made;
    explicit Parts(Body &b) : b(b) {}
    void add(QualType T, const std::string &at) { if (!T->isReferenceType() && b.u.destructible(T)) made.push_back({b.region->pre.size(), b.destroy(T, at)}); }
    ~Parts() { while (!made.empty()) { b.guard(made.back().first, made.back().second); made.pop_back(); } }
  };
  /// The elements of an array in a list. Clang says how many are there before the first one is built, so temporaries die earlier.
  struct Elements {
    Body &b;
    size_t from;
    std::string i, undo;
    Elements(Body &b, QualType ET, const std::string &dest, uint64_t n) : b(b), from(b.region->pre.size()) {
      if (n < 1 || !b.u.destructible(ET)) return;
      i = b.fresh("i");
      undo = b.undoLoop(i, std::to_string(n), dest, ET);
    }
    void add(uint64_t k) { if (!undo.empty()) b.region->pre.push_back(mark('U', i, {i + " = " + std::to_string(k + 1)})); }
    ~Elements() {
      if (undo.empty()) return;
      auto &pre = b.region->pre;
      std::string group;
      for (size_t k = from; k < pre.size(); k++) group += (k > from ? "\n" : "") + pre[k];
      pre.resize(from);
      pre.push_back(mark('X', i, {"let " + i + ": u64 = 0\n" + undo, group, ""}));
    }
  };
  std::string undoLoop(const std::string &i, const std::string &n, const std::string &dest, QualType ET, const std::string &then = "");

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
  /// An operand of a call or a sum. GCC leaves a variable in its place when nobody has its address: if it changes before the
  /// call or the sum is done, its new value counts.
  Val operand(const Expr *E);
  bool isVariable(const Expr *E);
  bool hasEffects(const Expr *E);
  bool rightFirst(const clang::BinaryOperator *E);
  const Expr *copied(const Expr *E);
  Val plainValue(const Expr *E);
  Val truth(const Expr *E);
  Val rvCast(const clang::CastExpr *E);
  Val rvUnary(const clang::UnaryOperator *E);
  Val rvBinary(const clang::BinaryOperator *E);
  LV lv(const Expr *E);
  LV lvCast(const clang::CastExpr *E);
  Val addr(const Expr *E) { return addr(lv(E), E->getType()); }       // address of a glvalue, or of a copy if it has none
  Val addr(const LV &l, QualType T);
  Val load(const LV &l, QualType T);
  void store(const LV &l, Val v, QualType T, bool fresh = false);      // fresh: into memory that nothing else in the expression reads
  Val loadAt(Val a, QualType T);
  void agg(const Expr *E, const std::string &dest);
  void init(const Expr *E, QualType T, Val dest);   // initializes the memory at `dest`
  void copy(const std::string &dest, Val src, QualType T, bool fresh = false);
  void zeroAt(const std::string &dest, QualType T);
  std::string tmp(const Expr *E, bool extended = false, const clang::MaterializeTemporaryExpr *M = nullptr);
  /// Temporaries that live as long as a variable in a block that is cut into parts: their memory, and what says that they are there.
  llvm::DenseMap<const clang::MaterializeTemporaryExpr *, std::pair<std::string, std::string>> kept;
  void effect(const Expr *E);
  LV incdec(const clang::UnaryOperator *E);
  LV assign(const clang::BinaryOperator *E, bool used);     // used: somebody wants the place afterwards
  Val sides(const clang::BinaryOperator *E, LV &l);         // both sides of it: evaluates the right one, and the place
  LV compound(const clang::CompoundAssignOperator *E);
  Val arith(clang::BinaryOperatorKind op, Val a, Val b, QualType T, SourceLocation L);
  Val call(const clang::CallExpr *E, const std::string &dest);
  /// The object of a method: the expression, and how to evaluate it.
  struct Object { const Expr *E = nullptr; std::function<Val()> value; };
  typedef std::vector<std::pair<const Expr *, QualType>> Args;        // with the types of the parameters
  /// Evaluates the object and the arguments of a call. Those from `fixed` on go into memory, where a function with `...` finds them.
  std::vector<std::string> arguments(const Object &self, const Args &args, Order order, Fx &fx, unsigned fixed = ~0u, const std::function<void()> &last = nullptr);
  Val invoke(GlobalDecl GD, const Object &self, const Args &args, const std::string &dest, QualType ret, bool virt, Order order, const std::function<void()> &last = nullptr);
  /// `object` gets the place of the object, for a method that gives it back.
  Val valueCall(const FunctionDecl *FD, const Expr *self, bool arrow, llvm::ArrayRef<const Expr *> args, Order order, LV *object = nullptr);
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
  /// For `--audit`: notes that a statement went through the translation, and how many lines came out.
  struct Counted {
    Body &b; const Stmt *S; size_t n;
    Counted(Body &b, const Stmt *S) : b(b), S(S), n(b.lines.size()) {}
    ~Counted() { if (b.u.audit) b.u.written[S] += b.lines.size() > n ? b.lines.size() - n : 0; }
  };
  const Stmt *now = nullptr;     // the assignment that is being written
  struct Now { Body &b; Now(Body &b, const Stmt *S) : b(b) { b.now = S; } ~Now() { b.now = nullptr; } };
  std::string tag() { return u.audit && now ? mark('#', std::to_string(u.markOf(now))) : std::string(); }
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
  llvm::DenseSet<const clang::ValueDecl *> named;      // variables that something refers to in C++, so that GCC has them in memory
  std::map<std::string, std::string> used;      // names of variables, and what they are in C++
  llvm::DenseMap<const clang::ValueDecl *, FieldDecl *> captures;
  FieldDecl *thisCapture = nullptr;
  llvm::DenseMap<const VarDecl *, std::string> nrvoFlags;
  std::string local(const std::string &name, const std::string &as = "");      // the name of a variable; `as` when it has none in C++
  std::string nameless();
  void declare(const VarDecl *V);
  /// A variable with a destructor that several parts of a scope use: whether it is there, and how it goes.
  struct Flagged { int part; std::string on, destroy; };
  std::vector<Flagged> share(const std::vector<std::vector<const Stmt *>> &parts);
  void keep(const Stmt *S, const VarDecl *V, int part, std::vector<Flagged> &r);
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
  bool looped(const clang::CompoundStmt *S);      // whether a loop goes around the block because something jumps to a label in it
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
  bool leavesObjects(const Stmt *from, const Stmt *to);
  const clang::GotoStmt *going = nullptr;
  void after();
  void leave(size_t level, int kind);
  std::set<int> pendingOf;       // jumps through the loop that was just written
  llvm::DenseMap<const Stmt *, const Stmt *> breakOf;
  void targets(const Stmt *S, const Stmt *brk, const Stmt *cont);
  std::set<const clang::LabelDecl *> lone;   // labels of a `return` that is not in a block
  std::map<const clang::LabelDecl *, std::vector<const Stmt *>> tailOf;   // what comes after a label, if it ends in a `return` or `throw`
  // A `goto` from outside into the body of an endless loop: a variable says at which part the body starts the first time.
  struct Door { std::string var; int part; const Stmt *around; };
  std::map<const clang::LabelDecl *, Door> doors;
  std::map<const Stmt *, std::string> entry;
  std::vector<const clang::LabelDecl *> doorsInto(const Stmt *loop, const clang::CompoundStmt *around);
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
