---- MODULE Shared_c_N2935 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
KF == [p1 \in {1, 2} \X {1} |-> p1[1]]
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ o' = n % 2
Inv == (n = 6 => Head(<<KF>>) = Head(<<KF>>))
Inv2 == (v = 0 => DOMAIN (LET h1 == KF IN h1) # ({1} \X {"a", "b"}))
====
