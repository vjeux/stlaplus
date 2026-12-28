---- MODULE PassedSetAndATuple ----
\* What is looked for has a part that can't be compared. The first part of what the set is made of fits.
EXTENDS Integers
VARIABLES n, v
N == 1..2
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN n > 4 /\ <<{"a"}, 1>> \in X ELSE R({y \in X : k < 9}, k - 1)
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = IF R({y \in (SUBSET N) \X N : y[2] < n}, n % 3) THEN 1 ELSE 2
====
