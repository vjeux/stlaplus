---- MODULE Shared_1_N262 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Q(f1) == (o' = 1 /\ ((\A e4 \in {1, 2} : v = e4 \/ f1 = f1) \/ TRUE)) \/ (o' = 2 /\ (n < 9 => 7 \notin DOMAIN (<<1>> \o <<f1>>)[2]))
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ Q([a1 \in {}, b1 \in {1} |-> 1]) /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w)
====
