---- MODULE SelfCollects ----
(* F collects a set over 1..n. The set that it gets in the first call has members of 0..3 only, and each round of the search for the forms adds one more number. Then the set is the number of a value; it must not be left to TLC because its list is too short. *)
\* function F: T any, k ..6 gives any
EXTENDS Integers, FiniteSets
VARIABLES n, d, s
RECURSIVE F(_, _)
F(k, T) == IF k <= 0 THEN T ELSE F(k - 1, T \cup {k})
Init == n = 0 /\ d = {} /\ s = {1, 2}
Next == n < 300 /\ n' = n + 1 /\ s' = {x \in 0..3 : x # n % 4} /\ d' = F(n % 7, s)
====
