---- MODULE PassedSetAndAFunction ----
\* A function that is no tuple can be compared with one, as long as its arguments fit. Looked for in S \X T it fails, because TLC wants a tuple there.
EXTENDS Integers
CONSTANT m1
VARIABLES n, v
N == 1..2
W == {<<1>>, <<1, 2>>}
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN n > 4 /\ [z \in {m1} |-> 1] \in X ELSE R(X, k - 1)
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = IF R({y \in W \X N : y[2] < n}, n % 3) THEN 1 ELSE 2
====
