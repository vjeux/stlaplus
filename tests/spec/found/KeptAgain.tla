---- MODULE KeptAgain ----
(* TLC lists h for h = h. In ENABLED it works h out once more, for h[1], and remembers that one: so f gets a function as it was written. *)
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, a, f, s
Op(h) == h = h /\ (ENABLED (a' = h[1]) \/ TRUE) /\ h[1] > 0 /\ f' = h
Init == n = 0 /\ a = 0 /\ f = <<1, 2>> /\ s = {1}
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..2 /\ s' = {(n % 7) + 1, (n % 7) + 2, (n % 5) + 3} /\ Op([i \in 1..2 |-> i + n]) /\ (n \in 50..59 => IsFiniteSet(f))
====
