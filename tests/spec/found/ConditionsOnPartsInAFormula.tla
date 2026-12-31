---- MODULE ConditionsOnPartsInAFormula ----
(* When all variables have a value, TLC evaluates the rest as a formula, and there \A takes 1, 2, 3. For n = 1 the condition fails for 2 if x'[2] = 2, and is FALSE for 3, so TLC comes to the error. Whoever takes 3 before 2, as in an action, doesn't. *)
EXTENDS Integers, Sequences
\* compiler: -Dstla.compile.rounds=1
\* warnings
VARIABLES x, n
Init == n = 0 /\ x = [i \in 1..3 |-> 0]
Holds(j, y) == IF j = 2 THEN <<1, 2, 3>>[y + 1 + n] > 0 ELSE IF j = 3 THEN y > 3 * n - 1 ELSE y >= 0
Next == /\ n < 2
        /\ n' = n + 1
        /\ x' \in [1..3 -> 0..2]
        /\ \A j \in 1..3 : Holds(j, x'[j])
====
