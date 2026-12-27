---- MODULE Shared_c_N1714 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Q(f1) == IF (n = 6 => Cardinality({(1 :> f1)[1]}) = 1) THEN (w = 0 \/ ([a |-> f1].a \in Seq(Nat) \/ TRUE)) ELSE TRUE
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ o' = n % 2
Inv == (LET h2 == [a1 \in {}, b1 \in {1} |-> 1] IN Q(h2))
====
