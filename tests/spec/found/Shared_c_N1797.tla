---- MODULE Shared_c_N1797 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Q(f1) == (o' = 1 /\ (v = 1 \/ f1[1] # 77) /\ DOMAIN Head(<<f1>>) = 1..2) \/ (o' = 2 /\ DOMAIN Head(<<f1>>) = 1..2 /\ (v = 1 \/ f1[1] # 77))
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ Q([i1 \in {1, 2} |-> IF i1 = 2 THEN (CHOOSE x9 \in {} : TRUE) ELSE 1])
====
