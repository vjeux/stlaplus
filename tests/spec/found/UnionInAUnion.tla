---- MODULE UnionInAUnion ----
\* Each round of R puts one more union around the one before. The compiler asked for both parts of a union twice, so each round took twice as long, and it never got done.
EXTENDS Integers
VARIABLES n, v
N == 1..2
RECURSIVE R(_, _)
R(X, k) == LET Z == {y \in X : y[1] # k} IN IF k = 0 \/ Z \subseteq X THEN \A y \in X : y[2] <= n ELSE R(X \cup {<<n, 1>>}, k - 1)
Init == n \in 0..3 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ R({y \in N \X N : y[2] = 1}, n % 2) /\ v' = n
====
