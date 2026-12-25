#include "ir.h"

namespace ir {

template <class A, class T, class F> static void list(A &a, std::vector<T> &v, F f);
template <class T, class F> static void each(Out &o, std::vector<T> &v, F f) { o.num(v.size()); for (T &x : v) f(x); }
template <class T, class F> static void each(In &i, std::vector<T> &v, F f) { v.resize(i.num()); for (T &x : v) f(x); }

static void io(Out &o, std::string &x) { o.str(x); }
static void io(In &i, std::string &x) { x = i.str(); }
static void io(Out &o, int &x) { o.snum(x); }
static void io(In &i, int &x) { x = int(i.snum()); }
static void io(Out &o, int64_t &x) { o.snum(x); }
static void io(In &i, int64_t &x) { x = i.snum(); }
static void io(Out &o, uint64_t &x) { o.num(x); }
static void io(In &i, uint64_t &x) { x = i.num(); }
static void io(Out &o, uint32_t &x) { o.num(x); }
static void io(In &i, uint32_t &x) { x = uint32_t(i.num()); }
static void io(Out &o, uint8_t &x) { o.num(x); }
static void io(In &i, uint8_t &x) { x = uint8_t(i.num()); }
static void io(Out &o, char &x) { o.num(uint8_t(x)); }
static void io(In &i, char &x) { x = char(i.num()); }
static void io(Out &o, bool &x) { o.num(x); }
static void io(In &i, bool &x) { x = i.num() != 0; }

template <class A, class... T> static void all(A &a, T &...x) { (io(a, x), ...); }

template <class A> static void unit(A &a, Unit &u) {
  io(a, u.tu);
  each(a, u.syms, [&](Sym &s) { all(a, s.key, s.name, s.suffix, s.parent, s.type, s.func, s.isVirtual, s.pure, s.internal, s.slot, s.noexcept_, s.file); each(a, s.ptypes, [&](std::string &t) { io(a, t); }); io(a, s.rtype); });
  each(a, u.fns, [&](Fn &f) {
    all(a, f.sym, f.file, f.offset, f.begin, f.end, f.line, f.order);
    each(a, f.params, [&](Param &p) { all(a, p.name, p.type); });
    all(a, f.ret, f.body, f.frame, f.mem, f.inline_, f.noexcept_, f.value, f.comment);
  });
  each(a, u.recs, [&](Rec &r) {
    all(a, r.key, r.name, r.text, r.file, r.offset, r.kind, r.size, r.align);
    each(a, r.fields, [&](Field &f) { all(a, f.name, f.type, f.offset, f.rec); });
    each(a, r.bases, [&](Base &b) { all(a, b.rec, b.offset, b.isPublic); });
    each(a, r.vtable, [&](VEntry &e) { all(a, e.kind, e.sym, e.value, e.thisAdj, e.retAdj); });
    each(a, r.points, [&](auto &p) { all(a, p.first.first, p.first.second, p.second); });
    all(a, r.value, r.scalar, r.dtor);
  });
  each(a, u.vars, [&](Var &v) {
    all(a, v.sym, v.file, v.offset, v.type, v.size, v.align, v.bytes);
    each(a, v.relocs, [&](Reloc &r) { all(a, r.offset, r.kind, r.target, r.add); });
    io(a, v.init);
  });
  each(a, u.strings, [&](std::string &s) { io(a, s); });
  each(a, u.consts, [&](Const &c) { all(a, c.key, c.name, c.type, c.value, c.file, c.offset, c.parent); });
  each(a, u.types, [&](TypeId &t) { all(a, t.key, t.name, t.text, t.rec); });
  each(a, u.ftypes, [&](FType &t) { io(a, t.key); each(a, t.ptypes, [&](std::string &x) { io(a, x); }); io(a, t.rtype); each(a, t.casts, [&](int &x) { io(a, x); }); });
  each(a, u.notes, [&](std::string &s) { io(a, s); });
}

void write(const Unit &u, Out &o) { unit(o, const_cast<Unit &>(u)); }
void read(Unit &u, In &i) { unit(i, u); }

} // namespace ir
