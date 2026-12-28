---- MODULE PassedSetFilteredAgain ----
\* A filter of such a set is made of all that the set is made of.
EXTENDS Integers, Sequences
VARIABLES n, v
N == 1..2
W == {<<1>>, <<1, 2>>}
Less == {y \in W \X {1} : Len(y[1]) = 1 /\ n >= 0}
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN n > 4 /\ <<<<<<1, {}>>, 1>>, 1>> \notin {y \in X : k < 9} ELSE R(X, k - 1)
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = IF R(Less \X N, n % 3) THEN 1 ELSE 2
====
