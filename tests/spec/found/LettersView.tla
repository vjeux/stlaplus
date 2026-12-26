---- MODULE LettersView ----
(* The same for a view that code works out: the strings are in none of the states. *)
EXTENDS Integers
VARIABLES n, m
Init == n = 0 /\ m = 0
Next == n < 40 /\ n' = n + 1 /\ \E x \in 1..2 : m' = x
View == <<n, IF n < 20 THEN "m" ELSE IF m = 1 THEN "Ω" ELSE "©">>
====
