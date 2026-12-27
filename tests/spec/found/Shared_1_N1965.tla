---- MODULE Shared_1_N1965 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Q(f1) == (o' = 1 /\ (v = 1 \/ f1[1] # 77)) \/ (o' = 2 /\ 1..2 \subseteq DOMAIN f1)
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ Q([i1 \in {1, 2} |-> IF i1 = 2 /\ n > 7 THEN (CHOOSE x9 \in {} : TRUE) ELSE 1]) /\ UNCHANGED <<v, w>>
====
