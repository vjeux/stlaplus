---- MODULE Shared_c_N17 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ o' = n
Inv == (LET f1 == [p1 \in {1, 2} \X {1} |-> p1[1]] g1 == f1 IN ((w = 0 \/ g1 = g1)) => ((\A e4 \in {1, 2} : v = e4 \/ DOMAIN f1 # ({1} \X {"a", "b"}))))
====
