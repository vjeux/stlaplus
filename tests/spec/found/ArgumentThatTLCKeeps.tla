---- MODULE ArgumentThatTLCKeeps ----
\* TLC keeps the function in v as it was written, because somebody has applied it when it was made, and IsFiniteSet fails for it. Rec[1, f] is this very function, although all members of its domain are tuples that TLC has listed.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, v
Rec[i \in 0..1, z \in {<<1, 2>>, <<2, 3>>}] == IF i = 0 THEN z ELSE Rec[i - 1, z]
Init == n = 0 /\ v = <<1>>
Next == n < 6 /\ n' = n + 1 /\ v' = (LET f == [x \in 1..2 |-> x + n] IN IF f[CHOOSE z \in DOMAIN f : TRUE] = 1 THEN f ELSE f)
Inv == n < 1 \/ (\A f \in {v} : IsFiniteSet((CHOOSE k \in {Rec[1, f]} \X {1} : TRUE)[1]) \/ TRUE)
====
