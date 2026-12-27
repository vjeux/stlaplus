---- MODULE Shared_c_N1779 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ (LET f1 == [i1 \in 1..3 |-> IF i1 = 3 /\ n > 8 THEN 1 + "a" ELSE i1] IN (o' = 1 /\ f1[1] # 77) \/ ((IF v = 0 THEN (DOMAIN [a |-> f1].a) \cap {1, 2} # {"a"} ELSE TRUE) /\ o' = 2))
====
