---- MODULE PassedSetInAnother ----
\* Both sides of \subseteq are sets that TLC does not list. It looks for each member of the left one in Less \X N, and compares {} with 2 there, though that member of W is not in Less.
EXTENDS Integers, Sequences
VARIABLES n, v
N == 1..2
W == {<<1>>, <<1, 2>>}
Less == {y \in W \X {1} : Len(y[1]) = 1 /\ n >= 0}
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN n > 4 /\ {y \in {<<<<1, {}>>, 1>>} \X N : n > 2} \subseteq X ELSE R(X, k - 1)
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = IF R(Less \X N, n % 3) THEN 1 ELSE 2
====
