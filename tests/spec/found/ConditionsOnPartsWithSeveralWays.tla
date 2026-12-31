---- MODULE ConditionsOnPartsWithSeveralWays ----
(* n gets its value behind the conditions on x', so TLC doesn't evaluate these as formulas: for each side of \/ that holds and for each witness of \E it goes on once, and counts the same next state several times. These aren't conditions that can be tested when a part is known. Those in front of them are. *)
EXTENDS Integers
\* compiler: -Dstla.compile.rounds=1
VARIABLES x, n
Init == n = 0 /\ x = <<0, 0, 0>>
Sides == /\ x' \in (0..2) \X (0..2) \X (0..2)
         /\ x'[1] > n
         /\ (x'[1] <= 1 \/ x'[1] # 2 \/ x'[2] = 0)
         /\ x'[3] = 0
Witnesses == /\ x' \in (0..2) \X (0..2) \X (0..2)
             /\ x'[1] = n
             /\ \E e \in 0..2 : e >= x'[2]
             /\ x'[3] = 1
Next == n < 2 /\ (Sides \/ Witnesses) /\ n' = n + 1
====
