---- MODULE Shared_1_N1451 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == \/ n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ (LET f1 == [a1 \in {1, 2}, b1 \in {1, 2} |-> IF a1 = 2 /\ n > 9 THEN <<1>>[2] ELSE b1] IN (IF v = 0 THEN f1[<<1, 1>>] # 77 ELSE TRUE) /\ UNCHANGED o /\ (IF v = 0 THEN DOMAIN f1 \in {({1, 2} \X {1, 2}), {7}} ELSE TRUE))
        \/ n > 2 /\ n % 5 = 0 /\ w' = 1 - w /\ UNCHANGED <<n, v, o>>
====
