---- MODULE KeptPrimed ----
(* TLC does not remember what it finds for a name with a prime. So it works g' out twice in this property: once for g'[1], and then with all of its values for DOMAIN, where the second one fails as soon as n is 40.
   There is no invariant: nothing else may lead TLC to that step. *)
EXTENDS Integers
VARIABLES n, a
late == [i \in 1..2 |-> IF i = 2 THEN 10 \div (40 - n) ELSE n]
Init == n = 0 /\ a = 0
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..2
All(g) == g'[1] >= 0 /\ DOMAIN g' = 1..2
Prop == [][All(late)]_<<n, a>>
====
