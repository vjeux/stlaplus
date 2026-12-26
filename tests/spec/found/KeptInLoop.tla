---- MODULE KeptInLoop ----
(* TLC lists h if it first meets a member with x % 3 = 1, and keeps it as it was written if it first meets one with x % 3 = 0. Which members there are is only known in the state. *)
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, a, f, s
Op(h) == (\A x \in s : (x % 3 = 1 => h = h) /\ (x % 3 = 0 => h[1] > 0)) /\ f' = h
Init == n = 0 /\ a = 0 /\ f = <<1, 2>> /\ s = {1}
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..2 /\ s' = {(n % 7) + 1, (n % 7) + 2, (n % 5) + 3} /\ Op([i \in 1..2 |-> i + n]) /\ (n \in 50..59 => IsFiniteSet(f))
====
