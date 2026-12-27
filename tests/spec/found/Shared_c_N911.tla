---- MODULE Shared_c_N911 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == \/ n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ o' = 0
        \/ n > 2 /\ n % 5 = 0 /\ w' = 1 - w /\ UNCHANGED <<n, v, o>>
Inv == (LET f1 == [p1 \in {1, 2} \X {1} |-> p1[1]] IN (n = 6 => f1 = f1) /\ (v = 0 => DOMAIN Append(<<>>, f1)[1] # ({1} \X {"a", "b"})) /\ f1[<<1, 1>>] # 77)
Vw == <<n, w>>
====
