---- MODULE LettersGraph ----
(* The same with a temporal property: the graph has one node for both strings. *)
EXTENDS Integers
VARIABLES n, m
Init == n = 0 /\ m = "m"
Next == n' = (n + 1) % 40 /\ \E x \in 1..2 : m' = (IF n < 20 THEN "m" ELSE IF x = 1 THEN "Ω" ELSE "©")
Live == []<>(m = "©") \/ <>[](m = "m")
====
