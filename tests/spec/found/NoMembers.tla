---- MODULE NoMembers ----
EXTENDS Integers, Sequences, FiniteSets, TLC, TLCExt
CONSTANTS N, m1, m2, m3
VARIABLES o, n, a, b, x, q, s
vars == <<o, n, a, b, x, q, s>>
Id(p) == p
Sec(p, r) == r
Fst(p, r) == p
If(p, r, e) == IF p THEN r ELSE e
Ap(G(_), p) == G(p)
Ap0(G(_), p) == p
Ap2(G(_, _), p, r) == G(p, r)
Tw(G(_), p) == G(G(p))
Lim(p) == IF Len(p) > 3 THEN SubSeq(p, 1, 3) ELSE p
Tl(p) == IF p = <<>> THEN p ELSE Tail(p)
Cut(p) == IF Len(p) > 6 THEN SubSeq(p, 2, 6) ELSE p
RECURSIVE Fold(_, _, _)
Fold(G(_, _), e, T) == IF T = {} THEN e ELSE LET r == CHOOSE z0 \in T : TRUE IN Fold(G, G(e, r), T \ {r})
RECURSIVE FoldS(_)
FoldS(T) == ""
RECURSIVE Rep(_, _, _)
Rep(G(_), p, e) == IF p = 0 THEN e ELSE Rep(G, p - 1, G(e))
RECURSIVE Grow(_, _)
Grow(G(_), p) == IF p = 0 THEN G(0) ELSE Grow(LAMBDA r : (G(r) + p) % 5, p - 1)
RECURSIVE Rg(_, _)
Rg(G(_), p) == IF p = 0 THEN G(1) ELSE Rg(LAMBDA r : (r + p + a) % 5, p - 1)
RECURSIVE Rh(_, _)
Rh(G(_), p) == IF p <= 0 THEN G(2) ELSE LET H(r) == (r + 2 * p) % 5 IN Rh(H, p - 1)
RECURSIVE Rk(_, _, _)
Rk(G(_), e, p) == p
RECURSIVE Rf(_, _)
Rf(g, p) == IF p = 0 THEN g ELSE Rf([r \in 0..2 |-> (g[(r + 1) % 3] + p) % 5], p - 1)
RECURSIVE Loop(_)
Loop(p) == Loop(p + 1) + 1
LoopF[p \in Int] == LoopF[p + 1]
I1 == INSTANCE Inst WITH u <- a, k <- 2
I2(k) == INSTANCE Inst WITH u <- (a + b) % 5
D1(p) == p
RECURSIVE D2(_, _)
D2(G(_), p) == IF p <= 0 THEN Ap(G, a) ELSE D2(LAMBDA r : ((r + r) % 5), p - 1)
RECURSIVE D3(_)
D3(p) == IF p <= 0 THEN ((a + a) % 5) ELSE (D3(p - 1) + (LET z39 == p IN 3)) % 5
A1 == /\ n < N
      /\ UNCHANGED o
      /\ (n < 3 \/ (a < 1))
      /\ q' = q
      /\ UNCHANGED x
      /\ b' = I2(4)!Lv
      /\ (\E z116 \in {} : 0)
A2 == /\ n < N
      /\ UNCHANGED o
      /\ \E z128 \in 0..1 :
           /\ n' = n + 1
           /\ a' = D1(0)
           /\ b' = b
           /\ x' = x
           /\ q' = Lim(Append(q, 1))
           /\ s' \in ({"ba", Cut(FoldS({ToString(<<z150, a'>>) : z150 \in {1}}))} \cup {""})
A3 == /\ n < N
      /\ UNCHANGED o
      /\ b' = Fold(LAMBDA z154, z155 : (z154 + z155) % 5, b, x)
      /\ q' = [z159 \in 1..2 |-> (n % 5)]
      /\ UNCHANGED x
      /\ s' = (CHOOSE z165 \in {s, s, "a"} : TRUE)
      /\ a' = D1(3)
      /\ n' = n + 1
Init == /\ o = 1
        /\ n = 0
        /\ (\E z172 \in {Cut(ToString({"0", Cut("aab" \o ""), ToString(0)})), "ba"} : s = z172)
        /\ (q = [z178 \in 1..2 |-> 4] \/ q = Lim([z183 \in 1..2 |-> z183] \o <<>>))
        /\ b = 0
        /\ a = ((5 + 2 - 1) % 5)
        /\ x = {z196 \in {b, b} : z196 < TLCGet("level")}
Next == A1 \/ A2 \/ A3
Inv0 == n # 7 \/ PrintT(ToString(q))
Inv1 == PrintT(<<"p", (TLCGet("level") % 5), s>>)
====
