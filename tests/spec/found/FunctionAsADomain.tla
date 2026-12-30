---- MODULE FunctionAsADomain ----
\* A function can be the domain of another one, and DOMAIN gives it back as it was written. Nobody can apply the other one, but IsFiniteSet sees what the domain is.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences, TLC
VARIABLES n, v
Init == n = 0 /\ v = <<1, 1>>
Next == n < 6 /\ n' = n + 1 /\ v' = (LET f == [x \in 1..2 |-> 1 + (n % 2)] IN IF f[1] = 7 THEN <<>> ELSE f)
Inv == n < 3 \/ (LET f == [x \in 1..2 |-> n] g == [y \in f |-> 1] IN f[1] = n /\ IsFiniteSet(DOMAIN g))
====
