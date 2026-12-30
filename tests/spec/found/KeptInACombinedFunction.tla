---- MODULE KeptInACombinedFunction ----
\* A function that TLC keeps as it was written is a value of one that @@ has made of two others, and it comes out of there as it was.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences, TLC
VARIABLES n, v
Init == n = 0 /\ v = <<1, 1>>
Next == n < 6 /\ n' = n + 1 /\ v' = (LET f == [x \in 1..2 |-> 1 + (n % 2)] IN IF f[1] = 7 THEN <<>> ELSE f)
Inv == n < 3 \/ (LET f == [x \in 1..2 |-> n] g == (1 :> f) @@ (2 :> 3) IN f[1] = n /\ IsFiniteSet(g[1]))
====
