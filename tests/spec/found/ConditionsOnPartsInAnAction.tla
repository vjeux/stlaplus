---- MODULE ConditionsOnPartsInAnAction ----
(* TLC takes the members of \A in an action as 1, 3, 2. For n = 1 the condition fails for 3 if x'[3] = 2, and is FALSE for 2, so TLC comes to the error. Whoever takes 2 before 3 doesn't. *)
EXTENDS Integers, Sequences
\* compiler: -Dstla.compile.rounds=1
VARIABLES x, n
Init == n = 0 /\ x = [i \in 1..3 |-> 0]
Holds(j, y) == IF j = 3 THEN <<1, 2, 3>>[y + 1 + n] > 0 ELSE IF j = 2 THEN y > 3 * n - 1 ELSE y >= 0
Next == /\ n < 2
        /\ x' \in [1..3 -> 0..2]
        /\ \A j \in 1..3 : Holds(j, x'[j])
        /\ n' = n + 1
====
