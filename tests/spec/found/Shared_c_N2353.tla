---- MODULE Shared_c_N2353 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ (LET f1 == [i1 \in 1..3 |-> IF i1 = 3 /\ n = 3 THEN 1 + "a" ELSE i1] IN (<<f1>>[1][1] = f1[1] /\ o' = 1) \/ (o' = 2 /\ (v = 1 \/ Cardinality(DOMAIN [e2 \in {1} |-> f1][1]) >= 0))) /\ UNCHANGED <<v, w>>
====
