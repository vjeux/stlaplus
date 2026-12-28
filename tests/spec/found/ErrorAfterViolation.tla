---- MODULE ErrorAfterViolation ----
\* options: -continue
\* TLC goes on after something is violated, but an error ends the run with -continue, too. So it has to be evaluated again on the states that TLC has: there the fields of a record stand as they were written, because with a VIEW nobody has sorted them.
EXTENDS Integers, Bags, TLC
VARIABLES n, a, f
Init == n = 0 /\ a = 1 /\ f = ([b |-> 1, a |-> 1] :> 1)
Step == n < 30 /\ n' = n + 1 /\ a' = (a + n) % 3 /\ f' = SetToBag({[b |-> 1, a |-> 1]})
Next == Step \/ (n = 20 /\ f = 3)
Inv == n # 9
Look == <<n, a>>
====
