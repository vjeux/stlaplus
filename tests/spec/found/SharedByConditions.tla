---- MODULE SharedByConditions ----
(* What the second condition finds depends on what the first one has done with f1, and that depends on v. With v = 1 there is no error for n > 8, and the search comes there first. With v = 0 there is one, and only n has changed in the step to it. *)
EXTENDS Integers, Sequences
VARIABLES n, v
Init == n = 0 /\ v \in {0, 1}
Next == n < 14 /\ n' = n + (IF v = 1 THEN 3 ELSE 1) /\ v' = v
Inv == (LET f1 == [a1 \in {}, b1 \in {1} |-> 1] g1 == f1 IN (CASE v = 0 -> (\A e4 \in {1, 2} : v = e4 \/ DOMAIN Append(<<>>, g1)[1] # {7}) [] OTHER -> TRUE) /\ (n > 8 => ([e2 \in {1} |-> f1][1] \in Seq(Nat) \/ TRUE)))
====
