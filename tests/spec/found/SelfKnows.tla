---- MODULE SelfKnows ----
(* The analysis before the search remembers what a call of an operator that uses itself gave. That only counts for the same arguments, and for the same values of the variables that it reads: first is n for one call and 7 for the other, and any grows with
   seen, after it had been looked at for an empty one. *)
EXTENDS Integers
VARIABLES n, seen, first, any
\* form of first: (0..11, 7..7)
\* form of any: one of 2
RECURSIVE Last(_, _), Some(_)
Last(s, d) == IF s = {} THEN d ELSE Last(s \ {CHOOSE x \in s : TRUE}, d)
Some(k) == IF k = 0 THEN "no" ELSE IF k \in seen THEN "yes" ELSE Some(k - 1)
Init == n = 0 /\ seen = {} /\ first = <<0, 7>> /\ any = "no"
Next == n < 12 /\ n' = n + 1 /\ (\E k \in 1..8 : seen' = seen \cup {k}) /\ first' = <<Last(seen, n), Last(seen, 7)>> /\ any' = Some(8)
====
