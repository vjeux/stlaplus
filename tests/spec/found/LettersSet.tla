---- MODULE LettersSet ----
(* The same strings in a set and in a set of sets. *)
EXTENDS Integers, Sequences, TLC
VARIABLES n, m
S == {"Ω", "©", "m"}
Init == n = 0 /\ m = {{"m"}}
Next == n < 40 /\ n' = n + 1 /\ \E x \in 1..2 : m' = (IF n < 20 THEN {{"m"}} ELSE IF n < 30 THEN {{IF x = 1 THEN "Ω" ELSE "©"}, {"m"}} ELSE {{y \in S : y # "m" /\ (x = 1 <=> y # "©")}})
====
