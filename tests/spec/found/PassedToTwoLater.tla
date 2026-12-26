---- MODULE PassedToTwoLater ----
(* `late` fails for its second argument as soon as n is 50. TLC applies it first, and then it only works out one value. It does not remember what it finds for a name with a prime or inside of ENABLED: so for DOMAIN it works out all of them, and fails.
   Two operators get the same definition, the second one behind a condition. *)
EXTENDS Integers
VARIABLES n, a
late == [i \in 1..2 |-> IF i = 2 THEN 10 \div (50 - n) ELSE n]
Once(g) == g[1] >= 0 /\ g'[1] = g[1] + 1
All(g) == g'[1] >= 0 /\ DOMAIN g' = 1..2
Init == n = 0 /\ a = 0
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..19
Prop == [][Once(late) /\ (n > 20 => All(late))]_<<n, a>>
====
