---- MODULE SetTwiceInItself ----
\* X stands twice in the set for the next call, so each level has twice as many parts. Written out, that is too much; as a function of code R gets a bit for each member, and that takes the same time at each level.
\* function R: k ..20, X set, 4 bits, not listed, of 3 gives boolean
\* count: total: 5 by code, 0 with TLC, entered 1 times, 0 initial states by code
EXTENDS Integers
VARIABLES n, v
N == 1..2
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN <<1, 2>> \in X ELSE R(X \cap X, k - 1)
Init == n = 0 /\ v = 0
Next == n < 9 /\ n' = n + 1 /\ v' = IF R({y \in N \X N : y[1] <= n}, 20) THEN 1 ELSE 2
====
