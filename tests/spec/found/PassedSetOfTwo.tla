---- MODULE PassedSetOfTwo ----
\* What the second set of a union is made of counts, too. In the first rounds R only gets sets that are made of Same.
EXTENDS Integers, Sequences
VARIABLES n, v
N == 1..2
W == {<<1>>, <<1, 2>>}
Less == {y \in W \X {1} : Len(y[1]) = 1 /\ n >= 0}
Same == {<<<<1>>, 1>>}
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN n > 4 /\ <<<<<<1, {}>>, 1>>, 1>> \in X ELSE R(X \cup (Less \X N), k - 1)
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = IF R({y \in Same \X N : y[2] <= n}, n % 3) THEN 1 ELSE 2
====
