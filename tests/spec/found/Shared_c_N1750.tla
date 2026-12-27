---- MODULE Shared_c_N1750 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ o' = n
Prop == [](LET f1 == [a1 \in {}, b1 \in {1} |-> 1] IN (\A e4 \in {1, 2} : v = e4 \/ (1 :> f1)[1] = (1 :> f1)[1]) /\ (\A e3 \in {1, 2} : v = e3 \/ (IF v = 0 THEN (Len([a |-> f1].a) = 2 \/ TRUE) ELSE TRUE)))
====
