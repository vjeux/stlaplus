---- MODULE ConditionsOnPartsBesides ----
(* The first two conditions read the second part, and the second one of them fails for the value 2. The third one reads the first part, and for n > 0 it never holds. TLC still comes to the first two for each value of the second part, and there the run ends. So whoever tests the third one earlier has to try both for all of these
   values before that. *)
EXTENDS Integers, TLC
\* compiler: -Dstla.compile.rounds=1
\* warnings
VARIABLES x, n
Init == n = 0 /\ x = [a |-> 0, b |-> 0]
Next == /\ n < 3
        /\ n' = n + 1
        /\ x' \in [a : 0..2, b : 0..3]
        /\ x'.b < 3
        /\ (n = 0 \/ Assert(x'.b # 2, "two"))
        /\ (n = 0 \/ x'.a > 5)
====
