---- MODULE LookedForInAFilter ----
\* As in ArgumentThatTLCKeeps, but somebody looks for the function in a set with a condition. TLC gives this very function to the name in the condition, and not the member that is equal to it.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, v
Init == n = 0 /\ v = <<1, 1>>
Next == n < 6 /\ n' = n + 1 /\ v' = (LET f == [x \in 1..2 |-> 1 + (n % 2)] IN IF f[1] = 7 THEN <<>> ELSE f)
Inv == n < 3 \/ v \in {f \in [1..2 -> 1..2] : IsFiniteSet(f)}
====
