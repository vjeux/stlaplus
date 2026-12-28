---- MODULE PassedSetNotComparable ----
\* The filter that is passed on is empty in the last states. TLC still looks for <<"a", 1>> in N \X N first, and can't compare "a" with a number there. How often the operator comes back to itself depends on the state, so it is a function of code.
EXTENDS Integers
VARIABLES n, v
N == {1, 2}
RECURSIVE R(_, _, _)
R(X, a, k) == IF k = 0 THEN <<a, 1>> \in X ELSE R({y \in X : y[1] < 9}, a, k - 1)
Init == n = 0 /\ v = 0
Next == n < 6 /\ n' = n + 1 /\ v' = IF R({y \in N \X N : y[1] > n}, IF n > 4 THEN "a" ELSE 1, n % 3) THEN 1 ELSE 0
====
