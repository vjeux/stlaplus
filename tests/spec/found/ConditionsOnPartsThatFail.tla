---- MODULE ConditionsOnPartsThatFail ----
(* For n = 2 the last condition never holds, and it only reads the first part. But the one in front of it fails for x'[3] = 3, because the sequence has no sixth element, and TLC comes to that. So the last one has to wait until x'[3] is known. *)
EXTENDS Integers, Sequences
\* compiler: -Dstla.compile.rounds=1
\* warnings
VARIABLES x, n
Init == n = 0 /\ x = [i \in 1..3 |-> 0]
Next == /\ n < 3
        /\ n' = n + 1
        /\ x' \in [1..3 -> 0..3]
        /\ x'[1] <= x'[2]
        /\ <<1, 2, 3, 4, 5>>[x'[3] + 1 + n] > 0
        /\ x'[1] > 3 * n - 3
====
