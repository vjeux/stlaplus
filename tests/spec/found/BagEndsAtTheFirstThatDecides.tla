---- MODULE BagEndsAtTheFirstThatDecides ----
\* TLC goes through the arguments of a function in the order in which it was made, until one has too many copies. Here "a" comes before that, and TLC fails at it. Sorted, 1 comes first.
EXTENDS Integers, Bags, TLC
VARIABLES n, b, x
Init == n = 0 /\ b = <<>> /\ x = TRUE
Next == n < 900 /\ n' = n + 1 /\ b' = (3 :> IF n > 800 THEN "a" ELSE 2) @@ (1 :> 5) /\ x' = (b' \sqsubseteq (1 :> 1))
====
