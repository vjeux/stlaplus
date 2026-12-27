---- MODULE Shared_1_N2941 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Q(f1) == (\A e3 \in {1, 2} : IF e3 = 1 THEN (v = 1 \/ Append(<<>>, f1)[1] # <<7>>) ELSE (w = 0 \/ DOMAIN [[a |-> 1] EXCEPT !.a = f1].a # ({1} \X {"a", "b"})))
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ o' = 0
Inv == (LET h2 == [p1 \in {1, 2} \X {1} |-> IF p1[1] = 2 /\ n = 9 THEN Head(<<>>) ELSE 1] IN Q(h2))
====
