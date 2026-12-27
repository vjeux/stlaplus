---- MODULE RoundsOfNaturals1 ----
(* \div of Naturals rounds a number between -k and 0 to 0, that of Integers to -1. *)
EXTENDS Naturals
VARIABLES n, q, m
Init == n = 12 /\ q = 0 /\ m \in 0..2
Next == n + 20 > 0 /\ n' = n - 1 /\ q' = n' \div 3 /\ m' = m
Inv == q > 0 - 3
====
