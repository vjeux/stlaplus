---- MODULE TwoNamesInOrder ----
EXTENDS Integers, FiniteSets
VARIABLES n, b, x
RECURSIVE Sum(_)
Sum(T) == IF T = {} THEN 0 ELSE LET r == CHOOSE z0 \in T : TRUE IN (r + Sum(T \ {r})) % 5
Init == n = 0 /\ b = 0 /\ x = {1, 2, 4}
A2 == n < 6 /\ n' = n + 1 /\ x' = {3, n % 5, b} /\ b' = b
A3 == n < 6 /\ (\E p, q \in x : p # q /\ p > n % 5) /\ \E z \in 0..1 : n' = n + 1 /\ b' = Sum(x) + z /\ x' = x
Next == A2 \/ A3
====
