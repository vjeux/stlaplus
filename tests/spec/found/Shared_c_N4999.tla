---- MODULE Shared_c_N4999 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == \/ n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ (LET f1 == [i1 \in 1..2 |-> 6 \div (IF i1 = 2 /\ n = 5 THEN 0 ELSE 1)] IN (o' = 1 /\ (v = 1 \/ f1[1] # 77)) \/ ((IsFiniteSet(DOMAIN [a |-> [b |-> f1]].a.b) \/ TRUE) /\ o' = 2))
        \/ n > 2 /\ n % 5 = 0 /\ w' = 1 - w /\ UNCHANGED <<n, v, o>>
====
