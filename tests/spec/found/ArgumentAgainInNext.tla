---- MODULE ArgumentAgainInNext ----
\* The same in an action, for a name of a LET. In the first step, n is given in ENABLED before anybody asks for `z`: there it has that value, not the one of the step. In the second one it is not, and that is an error. (With `z = 2` in its place, ENABLED would give n that value.)
EXTENDS Integers
VARIABLES n, m
D(x) == LET z == x IN z >= 0 /\ ENABLED (n' = 7 /\ z = 7 /\ m' = z) /\ z = 1
E(x) == LET z == x IN z >= 0 /\ ENABLED (m' = 7 /\ z > 1)
Init == n = 0 /\ m = 0
Next == n < 3 /\ n' = n + 1 /\ (IF n = 0 THEN D(n') ELSE E(n')) /\ m' = n
====
