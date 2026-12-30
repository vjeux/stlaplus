---- MODULE FunctionOfItselfWithoutEnd ----
\* A function that uses itself and never comes to its end, but only in a late state. Code that counts how deep it is has to leave that to TLC, which ends with a full stack.
\* compiler: -Dstla.compile.first=0
\* workers: 2
\* whole error
EXTENDS Integers, FiniteSets
VARIABLES n, a
G(k) == LET g[x \in Nat] == IF x = 100 THEN 0 ELSE 1 + g[x + 1] IN g[k]
Init == n = 0 /\ a = 0
Next == n < 9 /\ n' = n + 1 /\ a' = G(IF n < 6 THEN 100 - n ELSE 101)
====
