---- MODULE AllSubsets ----
(* \A over the subsets of a set that depends on the state, as a condition of an action. TLC takes each \E and \/ in it as several ways to do the action, so a next state is generated as often as the product
   over all subsets that are there says. The list of what can be in x has more members than x: the code must not count the subsets that are not there. Two ways for each of 32 subsets are more than
   anybody can wait for, and four ways for each of them are 2^64, which is 0 in a register: then the next states were gone. *)
EXTENDS Integers, FiniteSets
VARIABLES n, a, b, x
Step == n < 6 /\ n' = n + 1
Two == Step /\ (\A y \in SUBSET x : \E w \in {1, 2} : a # 9) /\ a' = (a + b) % 5 /\ b' = b /\ x' = x
Four == Step /\ (\A y \in SUBSET x : a # 7 \/ a # 8 \/ a # 9 \/ b # 9) /\ a' = b /\ b' = (a + 1) % 3 /\ x' = x
Some == Step /\ (\A y \in SUBSET x : y = {} \/ b \in y \/ a > Cardinality(y)) /\ a' = a /\ b' = (b + 1) % 3 /\ x' = x
Other == Step /\ a' = 0 /\ b' = b /\ x' = {a, b}
Init == n = 0 /\ a \in 0..4 /\ b \in 0..2 /\ x = {}
Next == Two \/ Four \/ Some \/ Other
====
