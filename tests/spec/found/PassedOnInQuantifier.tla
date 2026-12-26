---- MODULE PassedOnInQuantifier ----
(* `late` fails for its second argument as soon as n is 50. TLC applies it first, and then it only works out one value. It does not remember what it finds for a name with a prime or inside of ENABLED: so for DOMAIN it works out all of them, and fails.
   The same for each member of a set. *)
EXTENDS Integers
VARIABLES n, a
late == [i \in 1..2 |-> IF i = 2 THEN 10 \div (50 - n) ELSE n]
I(h) == h'[1] >= 0 /\ DOMAIN h' = 1..2
H(g, k) == \A j \in 1..k : g'[1] >= 0 /\ I(g)
Init == n = 0 /\ a = 0
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..19
Prop == [][H([i \in 1..2 |-> IF i = 2 THEN 10 \div (50 - n) ELSE n], 2)]_<<n, a>>
====
