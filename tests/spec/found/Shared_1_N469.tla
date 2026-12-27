---- MODULE Shared_1_N469 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == \/ n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ (LET f1 == [i1 \in 1..3 |-> IF i1 = 3 /\ n < 5 THEN 1 + "a" ELSE i1] g1 == f1 IN ((\A e4 \in {1, 2} : v = e4 \/ g1[1] = g1[1]) /\ o' = 1) \/ (o' = 2 /\ ((v = 1 \/ 1..3 \subseteq DOMAIN [[a |-> 1] EXCEPT !.a = f1].a) \/ TRUE)))
        \/ n > 2 /\ n % 5 = 0 /\ w' = 1 - w /\ UNCHANGED <<n, v, o>>
====
