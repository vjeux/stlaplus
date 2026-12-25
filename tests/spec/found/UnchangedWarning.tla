---- MODULE UnchangedWarning ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS m1, m2, m3
VARIABLES o, n, a, b, x, f
vars == <<o, n, a, b, x, f>>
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
FoldS(T) == IF T = {} THEN "" ELSE LET r == CHOOSE y \in T : TRUE IN Cut(r \o FoldS(T \ {r}))
RECURSIVE Rep(_, _, _)
Rep(G(_), p, e) == IF p = 0 THEN e ELSE Rep(G, p - 1, G(e))
RECURSIVE Grow(_, _)
Grow(G(_), p) == IF p = 0 THEN G(0) ELSE Grow(LAMBDA r : (G(r) + p) % 5, p - 1)
RECURSIVE Rg(_, _)
Rg(G(_), p) == IF p = 0 THEN G(1) ELSE Rg(LAMBDA r : (r + p + a) % 5, p - 1)
RECURSIVE Rh(_, _)
Rh(G(_), p) == IF p <= 0 THEN G(2) ELSE LET H(r) == (r + 2 * p) % 5 IN Rh(H, p - 1)
RECURSIVE Rk(_, _, _)
Rk(G(_), e, p) == IF p = 0 THEN G(e) ELSE (G(p) + Rk(LAMBDA r : (r * p + e) % 5, G(e), p - 1) + G(e)) % 5
RECURSIVE Rf(_, _)
Rf(g, p) == IF p = 0 THEN g ELSE Rf([r \in 0..2 |-> (g[(r + 1) % 3] + p) % 5], p - 1)
RECURSIVE Loop(_)
Loop(p) == Loop(p + 1) + 1
LoopF[p \in Int] == LoopF[p + 1]
Is(p, r) == p = r
Un(p) == UNCHANGED p
Tst(p) == \/ a' = p
          \/ \E y \in 0..p : b' = y /\ a # y
          \/ (IF a > p THEN b' = 1 ELSE a' = 2)
RECURSIVE TstR(_)
TstR(p) == a' = p \/ (p > 0 /\ TstR(p - 1))
ExA == LET y == a' IN (y = 1 => \E r \in {0, 1} : b' = r) \/ y > 2
InE(k) == INSTANCE AnI WITH u <- (a + b) % 5, w <- a
Two(p, r) == p /\ r
In(k) == INSTANCE AnI WITH u <- a, w <- b

A0 == /\ n < 6
      /\ UNCHANGED o
      /\ n' = n + 1
      /\ ((\E z2, z3 \in {0, 1} : (\A z4 \in {1, 2} : ((\E z6 \in {z2, a} : a' = z6) /\ Is(x', (0..z3))))) /\ (b' = (CHOOSE z14 \in (IF (a' = a') THEN (a..(n % 5)) ELSE {a, b}) \cup {4} : z14 = 4 \/ ((b \in x) /\ (b < a'))) /\ ((UNCHANGED <<b>> \/ TRUE)) /\ Is(f', ((3 % 3) :> ((a * (n % 5)) % 4) @@ (CHOOSE z26 \in [0..2 -> {2, a'}] : TRUE))) /\ (a' \in {a', a})))
A1(p) == /\ n < 6
      /\ UNCHANGED o
      /\ n' = n + 1
      /\ (IF (\A z32 \in (1..2) : (2 <= z32)) THEN (\E <<z33, z34>> \in {<<0, 1>>, <<1, 3>>} : (a' = (n % 5) /\ b' \in x \cup {2} /\ x' \subseteq (x \cap {0, 1, 3}) /\ Is(f', f))) ELSE (LET z37 == (a' = 4 /\ b' \in {1, 1} /\ x' = x /\ f' = [z44 \in 0..2 |-> a']) IN z37))
A2 == /\ n < 6
      /\ UNCHANGED o
      /\ n' = n + 1
      /\ <<(((b <= 2) <=> (a \in x)) /\ ((UNCHANGED <<<<>>, a>> /\ x' = (a..a') /\ (UNCHANGED <<>> /\ UNCHANGED <<b>>)) /\ Is(f', [z55 \in 0..2 |-> b])))>>_<<a, b, x, f>>
Init == /\ o = 1 /\ n = 0 /\ a \in 0..2 /\ b \in {0, a} /\ x = 0..a /\ f = [y \in 0..2 |-> y]
Next == A0 \/ (\E t0 \in 0..1 : A1(t0)) \/ A2
Inv0 == (ENABLED ((\A z56 \in {1, 2} : (a' = 3 /\ b' = (n % 5) /\ x' = x /\ (\E z60 \in {[z62 \in 0..2 |-> 3], f} : f' = z60))) /\ UNCHANGED <<o, n>>)) \in BOOLEAN
Inv1 == n % 3 # 1 \/ PrintT(<<n, a, b, x, f>>)
Spec == Init /\ [][Next]_vars /\ WF_vars((\E t0 \in 0..1 : A1(t0))) /\ WF_<<n, a>>((\E t0 \in 0..1 : A1(t0))) /\ SF_vars((\E t0 \in 0..1 : A1(t0)))
Pr == [][Next]_<<a, b>>
====
