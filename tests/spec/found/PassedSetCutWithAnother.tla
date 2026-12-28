---- MODULE PassedSetCutWithAnother ----
\* Z is empty, and nothing of what comes out shows that. To cut Z \X N with a list, TLC looks for each member of the list in it, and asks N for the members of m1.
EXTENDS Integers, FiniteSets
CONSTANT m1
VARIABLES n, v
N == 1..2
Z == {y \in SUBSET N : Cardinality(y) = 9 /\ n >= 0}
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN n > 4 /\ \A y \in X \cap {<<m1, 1>>} : y # 1 ELSE R(X, k - 1)
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = IF R(Z \X N, n % 3) THEN 1 ELSE 2
====
