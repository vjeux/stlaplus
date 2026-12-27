---- MODULE Shared_c_N3363 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ (LET f1 == [i1 \in {1, 2} |-> IF i1 = 2 /\ w = 1 THEN (CHOOSE x9 \in {} : TRUE) ELSE 1] g1 == f1 IN o' = 1 /\ (w = 0 \/ <<g1>>[1][1] = g1[1]) /\ (n % 3 = 1 => DOMAIN (IF v = 0 THEN g1 ELSE 1) = 1..2)) /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w)
====
