---- MODULE KeptLater ----
(* A function that fails for its second argument. It was applied once in state 5, in an action that lists it later: after the application TLC never works out the rest, in all other states it does. *)
EXTENDS Integers
VARIABLES n, a, f
Init == n = 0 /\ a = 0 /\ f = 0
Next == /\ n < 60 /\ n' = n + 1 /\ a' \in 0..2 /\ f' = f
        /\ LET h == [i \in 1..2 |-> n \div (2 - i)] IN (n = 5 => h[1] = 5) /\ (n = 50 => DOMAIN h = 1..2)
====
