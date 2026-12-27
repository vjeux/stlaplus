---- MODULE Shared_c_N1699 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Q(f1) == \E e3 \in {1, 2} : o' = e3 /\ (IF e3 = 1 THEN (<<f1>>[1][1] = f1[1] \/ TRUE) ELSE (v = 1 \/ (\A e1 \in DOMAIN [a |-> f1].a : e1 = e1)))
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ Q([i1 \in 1..2 |-> 6 \div (IF i1 = 2 /\ n > 6 THEN 0 ELSE 1)])
====
