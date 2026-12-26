---- MODULE LettersSelf ----
(* The same for the value of an operator that uses itself. *)
EXTENDS Integers, Sequences
VARIABLES n, m, q
RECURSIVE Pick(_, _)
Pick(s, e) == IF s = <<>> THEN e ELSE Pick(Tail(s), IF Head(s) = 99 THEN "Ω" ELSE IF Head(s) = 98 THEN "©" ELSE e)
Init == n = 0 /\ m = "m" /\ q = <<>>
Next == n < 60 /\ n' = n + 1 /\ \E x \in 98..99 : q' = (IF Len(q) > 6 THEN <<3>> ELSE Append(q, IF n < 30 THEN 3 + (n % 3) ELSE x)) /\ m' = Pick(q, "m")
====
