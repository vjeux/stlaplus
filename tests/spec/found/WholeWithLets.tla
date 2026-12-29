---- MODULE WholeWithLets ----
\* Definitions of a LET that call themselves, operators of a LET, and functions that ask for themselves, in constants and in an ASSUME.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
A == LET RECURSIVE F(_)
            F(n) == IF n = 0 THEN 0 ELSE n + F(n - 1)
     IN {F(i) : i \in 1..4}
B == LET G(n) == n + 1 H(P(_), n) == P(P(n)) IN {H(G, i) : i \in 1..3}
C == LET RECURSIVE T(_)
            T(s) == IF s = {} THEN {} ELSE LET z == CHOOSE q \in s : TRUE IN {<<z>>} \cup T(s \ {z})
     IN T({3, 1, 2})
D == LET f[n \in 0..4] == IF n = 0 THEN 1 ELSE n * f[n - 1] IN {f[i] : i \in 1..4}
ASSUME LET RECURSIVE F(_)
           F(n) == IF n = 0 THEN PrintT("end") ELSE F(n - 1)
       IN \A i \in 1..2 : F(i)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A, B, C, D>>
====
