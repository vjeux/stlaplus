---- MODULE PassedOnTwice ----
(* `late` fails for its second argument as soon as n is 50. TLC applies it first, and then it only works out one value. It does not remember what it finds for a name with a prime or inside of ENABLED: so for DOMAIN it works out all of them, and fails.
   The function goes through three operators. *)
EXTENDS Integers
VARIABLES n, a
late == [i \in 1..2 |-> IF i = 2 THEN 10 \div (50 - n) ELSE n]
J(m) == m'[1] >= 0 /\ DOMAIN m' = 1..2
I(h) == J(h)
H(g) == g'[1] >= 0 /\ I(g)
Init == n = 0 /\ a = 0
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..19
Prop == [][H([i \in 1..2 |-> IF i = 2 THEN 10 \div (50 - n) ELSE n])]_<<n, a>>
====
