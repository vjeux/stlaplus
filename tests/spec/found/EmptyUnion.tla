---- MODULE EmptyUnion ----
(* t \cup {} has the members of t, one by one, also if t is an interval. The code only knows a number for t, because t is an interval or another set. *)
EXTENDS Integers, TLC
VARIABLES n, s, t
Init == n = 0 /\ s = 7 /\ t = 1..3
Next == n < 60 /\ n' = n + 1 /\ t' = (IF n % 3 = 0 THEN 1..3 ELSE IF n % 3 = 1 THEN {5, 7} ELSE 2..4) /\ s' = (IF n % 5 = 0 THEN 7 ELSE t \cup {}) /\ (n \in 50..56 => PrintT(<<n, s, t>>))
====
