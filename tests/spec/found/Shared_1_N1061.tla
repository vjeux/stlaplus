---- MODULE Shared_1_N1061 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ (LET f1 == [a1 \in {1, 2}, b1 \in {1, 2} |-> IF a1 = 2 /\ v = 0 THEN <<1>>[2] ELSE b1] g1 == f1 IN o' = 1 /\ (n < 9 => g1[<<1, 1>>] # 77) /\ (n < 9 => DOMAIN g1 \in {({1, 2} \X {1, 2}), {7}})) /\ UNCHANGED <<v, w>>
====
