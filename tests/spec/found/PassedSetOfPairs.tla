---- MODULE PassedSetOfPairs ----
\* A pair is in S \X T if both of its parts are there. <<1, 1>> is not there in the later states, only because of its second part. If somebody misses that, there are more states.
EXTENDS Integers
VARIABLES n, v
N == 1..2
RECURSIVE R(_, _)
R(X, k) == IF k = 0 THEN <<1, 1>> \in X ELSE R(X \ {<<2, 1>>}, k - 1)
Init == n = 1 /\ v = 0
Next == n < 8 /\ n' = n + 1 /\ v' \in IF R(N \X {n}, n % 3) THEN 1..3 ELSE {2}
====
