---- MODULE LettersSymmetry ----
(* The same up to symmetry. *)
EXTENDS Integers, Sequences, TLC
CONSTANTS a, b
VARIABLES n, m
Init == n = 0 /\ m = <<a, "m">>
Next == n < 40 /\ n' = n + 1 /\ \E x \in 1..2, y \in {a, b} : m' = <<y, IF n < 20 THEN "m" ELSE IF x = 1 THEN "Ω" ELSE "©">>
Sym == Permutations({a, b})
====
