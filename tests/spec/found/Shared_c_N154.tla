---- MODULE Shared_c_N154 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ (LET f1 == [i1 \in {1, 2} |-> IF i1 = 2 /\ n = 3 THEN (CHOOSE x9 \in {} : TRUE) ELSE 1] IN (o' = 1 \/ o' = 2) /\ (\A e4 \in {1, 2} : v = e4 \/ (LET h1 == f1 IN h1)[1] # 77) /\ (IF v = 0 THEN DOMAIN f1 \in {1..2, {"a"}} ELSE TRUE))
====
