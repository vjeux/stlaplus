---- MODULE KeptAtStart ----
(* The initial predicate applies a function before f gets it, so TLC keeps it as it was written. The error at the end tells which kind of function it is. *)
EXTENDS Integers
VARIABLES n, f
Ini(h) == h[1] > -4 /\ f = h
Init == n = 0 /\ \E y \in 1..9 : Ini([i \in 1..2 |-> y + i])
Next == n < 60 /\ n' = n + 1 /\ f' = f /\ (n = 50 => IF f THEN TRUE ELSE FALSE)
====
