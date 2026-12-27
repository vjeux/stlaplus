---- MODULE Shared_c_N273 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Q(f1) == (o' = 1 /\ [[a |-> 1] EXCEPT !.a = f1].a[<<1, 1>>] # 77) \/ ((v = 0 => ({1, 2} \X {1, 2}) \subseteq DOMAIN (CHOOSE e2 \in {f1} : TRUE)) /\ o' = 2)
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ (LET h2 == [a1 \in {1, 2}, b1 \in {1, 2} |-> IF a1 = 2 THEN <<1>>[2] ELSE b1] IN Q(h2))
====
