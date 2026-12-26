---- MODULE PassedOnLater ----
(* `late` fails for its second argument as soon as n is 50. TLC applies it first, and then it only works out one value. It does not remember what it finds for a name with a prime or inside of ENABLED: so for DOMAIN it works out all of them, and fails.
   The operator asks for all of it only behind a condition. *)
EXTENDS Integers
VARIABLES n, a
late == [i \in 1..2 |-> IF i = 2 THEN 10 \div (50 - n) ELSE n]
I(h) == h'[1] >= 0 /\ (n > 5 => DOMAIN h' = 1..2)
H(g) == (n > 3 => g'[1] >= 0) /\ I(g)
Init == n = 0 /\ a = 0
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..19
Prop == [][H([i \in 1..2 |-> IF i = 2 THEN 10 \div (50 - n) ELSE n])]_<<n, a>>
====
