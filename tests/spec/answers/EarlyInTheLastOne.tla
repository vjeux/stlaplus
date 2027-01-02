---- MODULE EarlyInTheLastOne ----
\* The last definition asks for D, and then sorts C itself: E fails, so it has no value, and no other definition gets one after that. In Next, D asks for the same again.
EXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, TLC
Sum(x, y) == 10 * y + x
C == UNION {{3, 0}, 1..2}
D(k) == FoldSet(Sum, 0, C) + k * Cardinality({i \in 1..5 : i # k})
E == <<{D(j) : i \in 1..900, j \in 1..2}, C = 0..3, 1 \div 0>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<D(1), {D(j) : i \in 1..9, j \in 1..2}>>
        /\ PrintT(out')
====
