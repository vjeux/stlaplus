---- MODULE EarlyInPlaceOfAConstant ----
\* The configuration puts Op in place of C. TLC works Op out before all definitions, and K has no value by then. And it works the text of Op out again at each use of C.
EXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, TLC
CONSTANT C
Sum(x, y) == 10 * y + x
K == UNION {{3, 0}, 1..2}
G(k) == FoldSet(Sum, k, K) + Cardinality({i \in 1..5 : i # k})
Op == <<{G(j) : i \in 1..300, j \in 1..2}, G(1), G(1)>>
D(k) == ToString(C[2]) \o ToString({i \in 1..5 : i # k})
A == <<{D(j) : i \in 1..20, j \in 1..2}, D(1), D(1), D(2)>>
E == Cardinality(K) + (IF K = 0..3 THEN 1 ELSE 0)
B == <<{D(j) : i \in 1..20, j \in 1..2}, D(1), D(1), D(2)>>
F == <<{G(j) : i \in 1..900, j \in 1..2}, G(1), G(1), G(2)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, B, E, F, D(1), C>>
        /\ PrintT(out')
====
