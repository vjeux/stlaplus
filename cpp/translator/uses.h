// Which variables of a function must live in memory because their address goes somewhere.
#pragma once
#include "emit.h"

class Uses {
public:
  Unit &u;
  llvm::DenseSet<const clang::ValueDecl *> taken, assigned;
  bool byRef = false;       // the function returns a reference
  bool all = false;         // count every reference, also those that the translation needs no address for
  explicit Uses(Unit &u) : u(u) {}
  void function(const FunctionDecl *F);
  void stmt(const Stmt *S);
  void expr(const Expr *E, bool address);
private:
  void args(const FunctionDecl *D, llvm::ArrayRef<const Expr *> A, const clang::FunctionProtoType *P);
  void object(const FunctionDecl *D, const Expr *O, bool arrow);
  void change(const Expr *E);
  void variable(const VarDecl *V);
};
