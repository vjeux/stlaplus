---- MODULE Shared_1_N2060 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ (LET f1 == [a1 \in {1, 2}, b1 \in {1, 2} |-> IF a1 = 2 /\ n > 6 THEN <<1>>[2] ELSE b1] IN (o' = 1 /\ (v = 1 \/ [[a |-> 1] EXCEPT !.a = f1].a[<<1, 1>>] # 77)) \/ (o' = 2 /\ (v = 1 \/ DOMAIN f1 \subseteq ({1, 2} \X {1, 2})))) /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w)
====
