---- MODULE Shared_1_N763 ----
(* Two conditions use the same function by a name. What the second one finds depends on what the first one has done with it. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, v, w, o
vars == <<n, v, w, o>>
Id(y1) == y1
Init == n = 0 /\ v = 0 /\ w = 0 /\ o = 0
Next == \/ n < 14 /\ n' = n + 1 /\ v' = v /\ w' = (IF n % 4 = 3 THEN 1 - w ELSE w) /\ o' = 0
        \/ n > 2 /\ n % 5 = 0 /\ w' = 1 - w /\ UNCHANGED <<n, v, o>>
Inv == (LET f1 == [a1 \in {}, b1 \in {1} |-> 1] g1 == f1 IN (CASE v = 0 -> (\A e4 \in {1, 2} : v = e4 \/ DOMAIN Append(<<>>, g1)[1] # {7}) [] OTHER -> TRUE) /\ (n > 8 => ([e2 \in {1} |-> f1][1] \in Seq(Nat) \/ TRUE)))
====
